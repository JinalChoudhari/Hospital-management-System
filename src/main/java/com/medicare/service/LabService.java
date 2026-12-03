package com.medicare.service;

import com.medicare.dto.*;
import com.medicare.entity.*;
import com.medicare.enums.*;
import com.medicare.exception.*;
import com.medicare.repository.*;
import org.springframework.data.domain.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.*;

@Service
public class LabService {
    private static final Set<String> ALLOWED = Set.of("pdf", "png", "jpg", "jpeg");

    private final LabRequestRepository requests;
    private final LabResultRepository results;
    private final LabTestRepository tests;
    private final BillingService billing;
    private final NotificationService notifications;
    private final AuditService audit;
    private final CurrentUserService currentUser;
    private final org.springframework.core.env.Environment env;

    public LabService(LabRequestRepository requests, LabResultRepository results, LabTestRepository tests,
                      BillingService billing, NotificationService notifications, AuditService audit,
                      CurrentUserService currentUser, org.springframework.core.env.Environment env) {
        this.requests = requests;
        this.results = results;
        this.tests = tests;
        this.billing = billing;
        this.notifications = notifications;
        this.audit = audit;
        this.currentUser = currentUser;
        this.env = env;
    }

    @Transactional(readOnly = true)
    public LabRequest get(Long id) {
        return requests.findById(id).orElseThrow(() -> new ResourceNotFoundException("Lab request not found"));
    }

    /** Lab request visible to the current user. Patients only see reviewed reports of their own. */
    @Transactional(readOnly = true)
    public LabRequest getAuthorized(Long id) {
        LabRequest r = get(id);
        User u = currentUser.getUser();
        if (u.getRole() == Role.PATIENT) {
            boolean own = r.getPatient().getUser() != null && r.getPatient().getUser().getId().equals(u.getId());
            if (!own || r.getResult() == null || !r.getResult().isReviewed()) throw new AccessDeniedException("Report not available");
        }
        if (u.getRole() == Role.RECEPTIONIST) throw new AccessDeniedException("Not allowed");
        if (u.getRole() == Role.DOCTOR && !r.getDoctor().getUser().getId().equals(u.getId()))
            throw new AccessDeniedException("This request belongs to another doctor.");
        return r;
    }

    @Transactional
    public LabRequest createRequest(Patient patient, Consultation consultation, Doctor doctor, LabTest test, Priority priority, String notes) {
        LabRequest r = new LabRequest();
        r.setPatient(patient);
        r.setConsultation(consultation);
        r.setDoctor(doctor);
        r.setTest(test);
        r.setPriority(priority == null ? Priority.ROUTINE : priority);
        r.setNotes(notes);
        requests.save(r);
        billing.addCharge(patient, "Lab test: " + test.getName(), ChargeType.LABORATORY, 1, test.getPrice());
        notifications.notifyRole(Role.ADMIN, "New lab request", test.getName() + " requested for " + patient.getFullName() + " (" + r.getPriority() + ").",
                NotificationType.LAB, "/lab");
        audit.log("LAB_REQUESTED", "LabRequest", r.getId(), test.getName() + " for " + patient.getPatientCode());
        return r;
    }

    @Transactional
    public void start(Long id) {
        LabRequest r = get(id);
        if (r.getStatus() != LabStatus.REQUESTED) throw new BusinessException("Only requested tests can be started.");
        r.setStatus(LabStatus.IN_PROGRESS);
        audit.log("LAB_IN_PROGRESS", "LabRequest", r.getId(), r.getTest().getName());
    }

    @Transactional
    public void cancel(Long id) {
        LabRequest r = get(id);
        if (r.getStatus() == LabStatus.COMPLETED) throw new BusinessException("Completed requests cannot be cancelled.");
        r.setStatus(LabStatus.CANCELLED);
        audit.log("LAB_CANCELLED", "LabRequest", r.getId(), r.getTest().getName());
    }

    @Transactional
    public void saveResult(Long id, LabResultForm f) {
        LabRequest r = get(id);
        if (r.getStatus() == LabStatus.CANCELLED) throw new BusinessException("This request was cancelled.");
        boolean hasFile = f.getFile() != null && !f.getFile().isEmpty();
        boolean hasText = f.getResultText() != null && !f.getResultText().isBlank();
        if (!hasFile && !hasText) throw new BusinessException("Enter the result text or attach a file.");
        LabResult res = results.findByRequestId(id).orElseGet(() -> {
            LabResult n = new LabResult();
            n.setRequest(r);
            return n;
        });
        if (res.isReviewed()) throw new BusinessException("This result has already been reviewed by the doctor.");
        res.setResultText(f.getResultText());
        res.setCompletedAt(LocalDateTime.now());
        res.setEnteredBy(currentUser.actorName());
        if (hasFile) storeFile(res, f.getFile());
        results.save(res);
        r.setResult(res);
        r.setStatus(LabStatus.COMPLETED);
        notifications.notifyDoctor(r.getDoctor(), "Lab result ready for review", r.getTest().getName() + " for " + r.getPatient().getFullName() + " is completed.",
                NotificationType.LAB, "/lab/" + r.getId());
        audit.log("LAB_COMPLETED", "LabRequest", r.getId(), r.getTest().getName());
    }

    @Transactional
    public void review(Long id) {
        LabRequest r = get(id);
        Doctor d = currentUser.getDoctor();
        if (!r.getDoctor().getId().equals(d.getId())) throw new AccessDeniedException("Only the requesting doctor can review this result.");
        if (r.getStatus() != LabStatus.COMPLETED || r.getResult() == null) throw new BusinessException("The result is not ready yet.");
        r.getResult().setReviewedBy(d);
        r.getResult().setReviewedAt(LocalDateTime.now());
        notifications.notifyPatient(r.getPatient(), "Lab report available", "Your " + r.getTest().getName() + " report is ready.",
                NotificationType.LAB, "/lab/" + r.getId());
        audit.log("LAB_REVIEWED", "LabRequest", r.getId(), r.getTest().getName());
    }

    // ---------------- file handling
    private void storeFile(LabResult res, org.springframework.web.multipart.MultipartFile file) {
        String original = org.springframework.util.StringUtils.cleanPath(Objects.requireNonNullElse(file.getOriginalFilename(), "report"));
        String ext = original.contains(".") ? original.substring(original.lastIndexOf('.') + 1).toLowerCase() : "";
        if (!ALLOWED.contains(ext)) throw new BusinessException("Only PDF, PNG or JPG files can be attached.");
        try {
            java.nio.file.Path dir = java.nio.file.Paths.get(env.getProperty("medicare.upload-dir", "uploads"), "lab-results").toAbsolutePath();
            java.nio.file.Files.createDirectories(dir);
            String stored = UUID.randomUUID() + "." + ext;
            file.transferTo(dir.resolve(stored).toFile());
            res.setAttachmentName(original);
            res.setAttachmentPath(stored);
        } catch (java.io.IOException e) {
            throw new BusinessException("Could not save the uploaded file.");
        }
    }

    public java.nio.file.Path resolveAttachment(LabResult res) {
        return java.nio.file.Paths.get(env.getProperty("medicare.upload-dir", "uploads"), "lab-results").toAbsolutePath().resolve(res.getAttachmentPath());
    }

    // ---------------- catalogue
    @Transactional(readOnly = true)
    public List<LabTest> catalogue() { return tests.findAllByOrderByCategoryAscNameAsc(); }

    @Transactional(readOnly = true)
    public List<LabTest> activeTests() { return tests.findByActiveTrueOrderByCategoryAscNameAsc(); }

    @Transactional(readOnly = true)
    public LabTest getTest(Long id) { return tests.findById(id).orElseThrow(() -> new ResourceNotFoundException("Test not found")); }

    @Transactional
    public void saveTest(Long id, LabTestForm f) {
        LabTest t = id == null ? new LabTest() : getTest(id);
        if (id == null && tests.existsByNameIgnoreCase(f.getName().trim())) throw new BusinessException("A test with this name already exists.");
        t.setName(f.getName().trim());
        t.setCategory(f.getCategory());
        t.setPrice(f.getPrice());
        t.setActive(f.isActive());
        tests.save(t);
        audit.log("LAB_TEST_SAVED", "LabTest", t.getId(), t.getName());
    }

    @Transactional(readOnly = true)
    public List<LabRequest> listAll(LabStatus status) {
        List<LabRequest> all = requests.findAll(org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Direction.DESC, "requestedAt"));
        return status == null ? all : all.stream().filter(r -> r.getStatus() == status).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<LabRequest> listForDoctor(Long doctorId, LabStatus status) {
        List<LabRequest> mine = requests.findByDoctorIdOrderByRequestedAtDesc(doctorId);
        return status == null ? mine : mine.stream().filter(r -> r.getStatus() == status).collect(Collectors.toList());
    }

}
