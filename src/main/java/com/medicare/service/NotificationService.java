package com.medicare.service;

import com.medicare.entity.*;
import com.medicare.enums.*;
import com.medicare.repository.*;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

/**
 * In-app notifications. Every notification is stored in MySQL for ONE recipient user.
 * To notify a whole role (e.g. all receptionists) one row is created per active user of that role,
 * so each person has their own read/unread state.
 */
@Service
public class NotificationService {
    private final NotificationRepository repo;
    private final UserRepository users;
    private final MedicineRepository medicines;
    private final MedicineBatchRepository batches;

    public NotificationService(NotificationRepository repo, UserRepository users,
                               MedicineRepository medicines, MedicineBatchRepository batches) {
        this.repo = repo;
        this.users = users;
        this.medicines = medicines;
        this.batches = batches;
    }

    @Transactional
    public void notifyUser(User user, String title, String message, NotificationType type, String link) {
        if (user == null) return;
        Notification n = new Notification();
        n.setRecipient(user);
        n.setTitle(title);
        n.setMessage(message.length() > 490 ? message.substring(0, 490) : message);
        n.setType(type);
        n.setLink(link);
        repo.save(n);
    }

    @Transactional
    public void notifyPatient(Patient patient, String title, String message, NotificationType type, String link) {
        if (patient != null) notifyUser(patient.getUser(), title, message, type, link);
    }

    @Transactional
    public void notifyDoctor(Doctor doctor, String title, String message, NotificationType type, String link) {
        if (doctor != null) notifyUser(doctor.getUser(), title, message, type, link);
    }

    @Transactional
    public void notifyRole(Role role, String title, String message, NotificationType type, String link) {
        for (User u : users.findByRoleAndStatus(role, AccountStatus.ACTIVE)) {
            notifyUser(u, title, message, type, link);
        }
    }

    // ---------- reading / marking ----------
    @Transactional
    public void markRead(Long id, User user) {
        repo.findById(id).ifPresent(n -> {
            if (n.getRecipient().getId().equals(user.getId())) n.setRead(true);
        });
    }

    @Transactional
    public int markAllRead(User user) { return repo.markAllRead(user.getId()); }

    // ---------- inventory alerts for pharmacy administration ----------
    /** Creates low-stock / expiry alerts for admins (skips alerts they already have unread). */
    @Transactional
    public void checkInventoryAlerts() {
        List<User> admins = users.findByRoleAndStatus(Role.ADMIN, AccountStatus.ACTIVE);
        for (Medicine m : medicines.findByActiveTrueOrderByNameAsc()) {
            if (m.isLowStock()) {
                String msg = m.getName() + " is low on stock (" + m.getAvailableStock() + " " + m.getUnit() + " left, reorder level " + m.getReorderLevel() + ").";
                for (User a : admins) {
                    if (!repo.existsByRecipientIdAndMessageAndReadFalse(a.getId(), msg))
                        notifyUser(a, "Low stock alert", msg, NotificationType.INVENTORY, "/pharmacy/medicines/" + m.getId());
                }
            }
        }
        LocalDate limit = LocalDate.now().plusDays(30);
        for (MedicineBatch b : batches.findByQuantityGreaterThanAndExpiryDateLessThanEqualOrderByExpiryDateAsc(0, limit)) {
            String msg = b.getMedicine().getName() + " batch " + b.getBatchNumber() +
                    (b.isExpired() ? " has expired on " : " expires on ") + b.getExpiryDate() + " (" + b.getQuantity() + " units).";
            for (User a : admins) {
                if (!repo.existsByRecipientIdAndMessageAndReadFalse(a.getId(), msg))
                    notifyUser(a, b.isExpired() ? "Expired batch" : "Near-expiry alert", msg, NotificationType.INVENTORY,
                            "/pharmacy/medicines/" + b.getMedicine().getId());
            }
        }
    }

    @Transactional(readOnly = true)
    public org.springframework.data.domain.Page<Notification> page(User user, boolean unreadOnly, org.springframework.data.domain.Pageable pageable) {
        return unreadOnly ? repo.findByRecipientIdAndReadFalseOrderByCreatedAtDesc(user.getId(), pageable)
                          : repo.findByRecipientIdOrderByCreatedAtDesc(user.getId(), pageable);
    }

}
