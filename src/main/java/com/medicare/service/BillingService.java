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
import java.util.*;
import java.util.stream.*;

/** Invoices, line items and payments. All totals are calculated on the server. */
@Service
public class BillingService {
    private final InvoiceRepository invoices;
    private final PatientRepository patients;
    private final PaymentRepository payments;
    private final SettingService settings;
    private final NotificationService notifications;
    private final AuditService audit;
    private final CurrentUserService currentUser;

    public BillingService(InvoiceRepository invoices, PatientRepository patients, PaymentRepository payments,
                          SettingService settings, NotificationService notifications, AuditService audit,
                          CurrentUserService currentUser) {
        this.invoices = invoices;
        this.patients = patients;
        this.payments = payments;
        this.settings = settings;
        this.notifications = notifications;
        this.audit = audit;
        this.currentUser = currentUser;
    }

    @Transactional(readOnly = true)
    public Page<Invoice> search(String q, PaymentStatus status, Pageable pageable) {
        return invoices.search(q == null ? "" : q.trim(), status, pageable);
    }

    @Transactional(readOnly = true)
    public Invoice get(Long id) {
        return invoices.findById(id).orElseThrow(() -> new ResourceNotFoundException("Invoice not found"));
    }

    /** Patients may only open their own invoices. */
    @Transactional(readOnly = true)
    public Invoice getAuthorized(Long id) {
        Invoice inv = get(id);
        User u = currentUser.getUser();
        if (u.getRole() == Role.PATIENT && (inv.getPatient().getUser() == null || !inv.getPatient().getUser().getId().equals(u.getId())))
            throw new AccessDeniedException("Not your invoice");
        if (u.getRole() == Role.DOCTOR) throw new AccessDeniedException("Doctors cannot open invoices");
        return inv;
    }

    /** Adds a charge to the patient's open (unpaid) invoice, or starts a new invoice. */
    @Transactional
    public Invoice addCharge(Patient patient, String description, ChargeType type, int qty, BigDecimal unitPrice) {
        Invoice inv = invoices.findFirstByPatientIdAndStatusOrderByCreatedAtDesc(patient.getId(), PaymentStatus.PENDING)
                .orElse(null);
        boolean created = false;
        if (inv == null) {
            inv = newInvoice(patient, null);
            created = true;
        }
        appendItem(inv, description, type, qty, unitPrice);
        inv.recalculate(settings.taxPercent());
        invoices.save(inv);
        if (created) {
            notifications.notifyPatient(patient, "New bill generated", "Invoice " + inv.getInvoiceNumber() + " has been created for you.",
                    NotificationType.BILLING, "/billing/" + inv.getId());
            notifications.notifyRole(Role.RECEPTIONIST, "Payment pending",
                    "Invoice " + inv.getInvoiceNumber() + " for " + patient.getFullName() + " is pending payment.",
                    NotificationType.BILLING, "/billing/" + inv.getId());
        }
        return inv;
    }

    @Transactional
    public Invoice create(InvoiceForm f) {
        Patient patient = patients.findById(f.getPatientId()).orElseThrow(() -> new ResourceNotFoundException("Patient not found"));
        Invoice inv = newInvoice(patient, f.getNotes());
        InvoiceItemForm i = f.getItem();
        appendItem(inv, i.getDescription(), i.getType(), i.getQuantity(), i.getUnitPrice());
        inv.setDiscount(f.getDiscount() == null ? BigDecimal.ZERO : f.getDiscount());
        inv.recalculate(settings.taxPercent());
        invoices.save(inv);
        notifications.notifyPatient(patient, "New bill generated", "Invoice " + inv.getInvoiceNumber() + " has been created for you.",
                NotificationType.BILLING, "/billing/" + inv.getId());
        audit.log("INVOICE_CREATED", "Invoice", inv.getId(), inv.getInvoiceNumber() + " for " + patient.getPatientCode());
        return inv;
    }

    @Transactional
    public void addItem(Long invoiceId, InvoiceItemForm f) {
        Invoice inv = invoices.findByIdForUpdate(invoiceId).orElseThrow(() -> new ResourceNotFoundException("Invoice not found"));
        if (inv.getStatus() == PaymentStatus.VOID || inv.getStatus() == PaymentStatus.PAID)
            throw new BusinessException("Items can only be added to unpaid invoices.");
        appendItem(inv, f.getDescription(), f.getType(), f.getQuantity(), f.getUnitPrice());
        inv.recalculate(settings.taxPercent());
        audit.log("INVOICE_ITEM_ADDED", "Invoice", inv.getId(), f.getDescription());
    }

    @Transactional
    public void setDiscount(Long invoiceId, BigDecimal discount) {
        Invoice inv = invoices.findByIdForUpdate(invoiceId).orElseThrow(() -> new ResourceNotFoundException("Invoice not found"));
        if (inv.getStatus() == PaymentStatus.VOID) throw new BusinessException("This invoice is void.");
        if (discount == null || discount.signum() < 0) throw new BusinessException("Discount cannot be negative.");
        inv.setDiscount(discount);
        inv.recalculate(settings.taxPercent());
        if (inv.getPaidAmount().compareTo(inv.getTotal()) > 0)
            throw new BusinessException("Discount would make the total lower than what is already paid.");
        audit.log("INVOICE_DISCOUNT", "Invoice", inv.getId(), "Discount set to " + discount);
    }

    @Transactional
    public Payment recordPayment(Long invoiceId, PaymentForm f) {
        Invoice inv = invoices.findByIdForUpdate(invoiceId).orElseThrow(() -> new ResourceNotFoundException("Invoice not found"));
        if (inv.getStatus() == PaymentStatus.VOID) throw new BusinessException("This invoice is void.");
        if (f.getAmount().signum() <= 0) throw new BusinessException("Payment must be a positive amount.");
        if (f.getAmount().compareTo(inv.getBalance()) > 0)
            throw new BusinessException("Payment cannot exceed the outstanding balance of " + inv.getBalance() + ".");
        Payment p = new Payment();
        p.setInvoice(inv);
        p.setAmount(f.getAmount());
        p.setMethod(f.getMethod());
        p.setReference(f.getReference());
        p.setRecordedBy(currentUser.actorName());
        payments.save(p);
        inv.getPayments().add(p);
        inv.setPaidAmount(inv.getPaidAmount().add(f.getAmount()));
        inv.refreshStatus();
        notifications.notifyPatient(inv.getPatient(), "Payment received",
                "Payment of ₹" + f.getAmount() + " recorded for invoice " + inv.getInvoiceNumber() + ". Balance: ₹" + inv.getBalance() + ".",
                NotificationType.PAYMENT, "/billing/" + inv.getId());
        notifications.notifyRole(Role.ADMIN, "Payment recorded",
                "₹" + f.getAmount() + " received for " + inv.getInvoiceNumber() + " (" + inv.getPatient().getFullName() + ").",
                NotificationType.PAYMENT, "/billing/" + inv.getId());
        audit.log("PAYMENT_RECORDED", "Invoice", inv.getId(), "Amount " + f.getAmount() + " via " + f.getMethod());
        return p;
    }

    @Transactional
    public void voidInvoice(Long id) {
        Invoice inv = invoices.findByIdForUpdate(id).orElseThrow(() -> new ResourceNotFoundException("Invoice not found"));
        if (inv.getPaidAmount().signum() > 0) throw new BusinessException("An invoice with payments cannot be voided.");
        inv.setStatus(PaymentStatus.VOID);
        audit.log("INVOICE_VOIDED", "Invoice", inv.getId(), inv.getInvoiceNumber());
    }

    private Invoice newInvoice(Patient patient, String notes) {
        Invoice inv = new Invoice();
        inv.setPatient(patient);
        inv.setNotes(notes);
        invoices.save(inv);
        inv.setInvoiceNumber(String.format("INV%06d", inv.getId()));
        return inv;
    }

    private void appendItem(Invoice inv, String description, ChargeType type, int qty, BigDecimal unitPrice) {
        InvoiceItem item = new InvoiceItem();
        item.setInvoice(inv);
        item.setDescription(description);
        item.setType(type == null ? ChargeType.OTHER : type);
        item.setQuantity(Math.max(1, qty));
        item.setUnitPrice(unitPrice);
        item.calculate();
        inv.getItems().add(item);
    }

    @Transactional(readOnly = true)
    public Payment getPaymentAuthorized(Long paymentId) {
        Payment p = payments.findById(paymentId).orElseThrow(() -> new ResourceNotFoundException("Payment not found"));
        getAuthorized(p.getInvoice().getId());
        return p;
    }

}
