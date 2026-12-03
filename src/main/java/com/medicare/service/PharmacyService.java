package com.medicare.service;

import com.medicare.dto.*;
import com.medicare.entity.*;
import com.medicare.enums.*;
import com.medicare.exception.*;
import com.medicare.repository.*;
import org.springframework.data.domain.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.*;

@Service
public class PharmacyService {
    private final MedicineRepository medicines;
    private final MedicineBatchRepository batches;
    private final StockMovementRepository movements;
    private final PrescriptionRepository prescriptions;
    private final BillingService billing;
    private final NotificationService notifications;
    private final AuditService audit;
    private final CurrentUserService currentUser;

    public PharmacyService(MedicineRepository medicines, MedicineBatchRepository batches, StockMovementRepository movements,
                           PrescriptionRepository prescriptions, BillingService billing, NotificationService notifications,
                           AuditService audit, CurrentUserService currentUser) {
        this.medicines = medicines;
        this.batches = batches;
        this.movements = movements;
        this.prescriptions = prescriptions;
        this.billing = billing;
        this.notifications = notifications;
        this.audit = audit;
        this.currentUser = currentUser;
    }

    @Transactional(readOnly = true)
    public Page<Medicine> search(String q, Pageable pageable) { return medicines.search(q == null ? "" : q.trim(), pageable); }

    @Transactional(readOnly = true)
    public Medicine get(Long id) { return medicines.findById(id).orElseThrow(() -> new ResourceNotFoundException("Medicine not found")); }

    @Transactional(readOnly = true)
    public List<Medicine> activeMedicines() { return medicines.findByActiveTrueOrderByNameAsc(); }

    @Transactional(readOnly = true)
    public List<StockMovement> movementsFor(Long medicineId) { return movements.findTop50ByMedicineIdOrderByCreatedAtDesc(medicineId); }

    @Transactional(readOnly = true)
    public List<StockMovement> recentMovements() { return movements.findTop30ByOrderByCreatedAtDesc(); }

    @Transactional
    public Medicine save(Long id, MedicineForm f) {
        Medicine m = id == null ? new Medicine() : get(id);
        medicines.findByNameIgnoreCase(f.getName().trim()).ifPresent(e -> {
            if (!e.getId().equals(id)) throw new BusinessException("A medicine with this name already exists.");
        });
        m.setName(f.getName().trim());
        m.setCategory(f.getCategory());
        m.setUnit(f.getUnit());
        m.setUnitPrice(f.getUnitPrice());
        m.setReorderLevel(f.getReorderLevel());
        m.setActive(f.isActive());
        medicines.save(m);
        audit.log(id == null ? "MEDICINE_CREATED" : "MEDICINE_UPDATED", "Medicine", m.getId(), m.getName());
        return m;
    }

    public MedicineForm toForm(Medicine m) {
        MedicineForm f = new MedicineForm();
        f.setId(m.getId());
        f.setName(m.getName());
        f.setCategory(m.getCategory());
        f.setUnit(m.getUnit());
        f.setUnitPrice(m.getUnitPrice());
        f.setReorderLevel(m.getReorderLevel());
        f.setActive(m.isActive());
        return f;
    }

    @Transactional
    public void addBatch(BatchForm f) {
        Medicine m = get(f.getMedicineId());
        if (f.getExpiryDate().isBefore(LocalDate.now())) throw new BusinessException("Cannot receive a batch that is already expired.");
        MedicineBatch b = new MedicineBatch();
        b.setMedicine(m);
        b.setBatchNumber(f.getBatchNumber().trim());
        b.setExpiryDate(f.getExpiryDate());
        b.setReceivedDate(f.getReceivedDate() == null ? LocalDate.now() : f.getReceivedDate());
        b.setQuantity(f.getQuantity());
        b.setInitialQuantity(f.getQuantity());
        batches.save(b);
        m.getBatches().add(b);
        record(m, b, StockMovementType.RECEIVED, f.getQuantity(), "Batch " + b.getBatchNumber() + " received");
        notifications.checkInventoryAlerts();
        audit.log("STOCK_RECEIVED", "Medicine", m.getId(), m.getName() + " +" + f.getQuantity());
    }

    @Transactional
    public void adjust(Long batchId, int delta, String reason) {
        MedicineBatch b = batches.findById(batchId).orElseThrow(() -> new ResourceNotFoundException("Batch not found"));
        if (delta == 0) throw new BusinessException("Adjustment cannot be zero.");
        if (b.getQuantity() + delta < 0) throw new BusinessException("Adjustment would make the batch quantity negative.");
        b.setQuantity(b.getQuantity() + delta);
        record(b.getMedicine(), b, StockMovementType.ADJUSTMENT, delta, reason == null || reason.isBlank() ? "Manual adjustment" : reason);
        notifications.checkInventoryAlerts();
        audit.log("STOCK_ADJUSTED", "Medicine", b.getMedicine().getId(), b.getMedicine().getName() + " " + delta);
    }

    /** Prescriptions that still have catalogue medicines waiting to be dispensed. */
    @Transactional(readOnly = true)
    public List<Prescription> pendingPrescriptions() {
        return prescriptions.findAllByOrderByCreatedAtDesc(PageRequest.of(0, 100)).stream()
                .filter(this::hasPending).collect(Collectors.toList());
    }

    public boolean hasPending(Prescription p) {
        return p.getItems().stream().anyMatch(i -> !i.isDispensed() && i.getMedicine() != null);
    }

    /** Dispenses all pending catalogue items. Everything succeeds or nothing changes (transaction). */
    @Transactional
    public void dispense(Long prescriptionId) {
        Prescription p = prescriptions.findById(prescriptionId).orElseThrow(() -> new ResourceNotFoundException("Prescription not found"));
        int dispensedCount = 0;
        for (PrescriptionItem item : p.getItems()) {
            if (item.isDispensed() || item.getMedicine() == null) continue;
            Medicine m = item.getMedicine();
            int needed = item.getQuantity();
            List<MedicineBatch> usable = batches.findDispensable(m.getId(), LocalDate.now());
            int available = usable.stream().mapToInt(MedicineBatch::getQuantity).sum();
            if (available < needed)
                throw new BusinessException("Not enough non-expired stock of " + m.getName() + " (needed " + needed + ", available " + available + ").");
            int remaining = needed;
            for (MedicineBatch b : usable) {
                if (remaining == 0) break;
                int take = Math.min(remaining, b.getQuantity());
                b.setQuantity(b.getQuantity() - take);
                record(m, b, StockMovementType.DISPENSED, -take, "Prescription #" + p.getId() + " for " + p.getPatient().getPatientCode());
                remaining -= take;
            }
            item.setDispensed(true);
            billing.addCharge(p.getPatient(), "Medicine: " + m.getName() + " x" + needed, ChargeType.PHARMACY, needed, m.getUnitPrice());
            dispensedCount++;
        }
        if (dispensedCount == 0) throw new BusinessException("Nothing to dispense on this prescription.");
        notifications.notifyPatient(p.getPatient(), "Medicines dispensed", dispensedCount + " medicine(s) from your prescription were dispensed.",
                NotificationType.PRESCRIPTION, "/prescriptions/" + p.getId());
        notifications.checkInventoryAlerts();
        audit.log("MEDICINES_DISPENSED", "Prescription", p.getId(), dispensedCount + " item(s)");
    }

    private void record(Medicine m, MedicineBatch b, StockMovementType type, int qty, String ref) {
        StockMovement s = new StockMovement();
        s.setMedicine(m);
        s.setBatch(b);
        s.setType(type);
        s.setQuantity(qty);
        s.setReference(ref);
        s.setCreatedBy(currentUser.actorName());
        movements.save(s);
    }
}
