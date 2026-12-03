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

@Service
public class PatientService {
    private final PatientRepository patients;
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final NotificationService notifications;
    private final AuditService audit;
    private final CurrentUserService currentUser;
    private final AppointmentRepository appointments;
    private final AdmissionRepository admissions;

    public PatientService(PatientRepository patients, UserRepository users, PasswordEncoder encoder,
                          NotificationService notifications, AuditService audit, CurrentUserService currentUser,
                          AppointmentRepository appointments, AdmissionRepository admissions) {
        this.patients = patients;
        this.users = users;
        this.encoder = encoder;
        this.notifications = notifications;
        this.audit = audit;
        this.currentUser = currentUser;
        this.appointments = appointments;
        this.admissions = admissions;
    }

    @Transactional(readOnly = true)
    public Page<Patient> search(String q, Boolean active, Pageable pageable) {
        String query = q == null ? "" : q.trim();
        User u = currentUser.getUser();
        if (u.getRole() == Role.DOCTOR) {
            return patients.searchForDoctor(query, currentUser.getDoctor().getId(), pageable);
        }
        return patients.search(query, active, pageable);
    }

    @Transactional(readOnly = true)
    public List<Patient> quickSearch(String q) {
        return patients.quickSearch(q == null ? "" : q.trim(), PageRequest.of(0, 8));
    }

    @Transactional(readOnly = true)
    public Patient get(Long id) {
        return patients.findById(id).orElseThrow(() -> new ResourceNotFoundException("Patient not found"));
    }

    /** Role based record access: patients see themselves, doctors see their own patients. */
    @Transactional(readOnly = true)
    public Patient getAuthorized(Long id) {
        Patient p = get(id);
        User u = currentUser.getUser();
        switch (u.getRole()) {
            case ADMIN, RECEPTIONIST -> { }
            case DOCTOR -> {
                Doctor d = currentUser.getDoctor();
                boolean assigned = appointments.existsByDoctorIdAndPatientId(d.getId(), p.getId())
                        || admissions.findByDoctorIdAndStatus(d.getId(), AdmissionStatus.ACTIVE).stream()
                                .anyMatch(a -> a.getPatient().getId().equals(p.getId()));
                if (!assigned) throw new AccessDeniedException("This patient is not assigned to you.");
            }
            case PATIENT -> {
                if (p.getUser() == null || !p.getUser().getId().equals(u.getId()))
                    throw new AccessDeniedException("You can only view your own records.");
            }
        }
        return p;
    }

    @Transactional
    public Patient register(PatientForm f) {
        if (f.isCreateAccount()) validateAccount(f);
        Patient p = new Patient();
        apply(p, f);
        if (f.isCreateAccount()) {
            User user = new User();
            user.setEmail(f.getEmail().trim().toLowerCase());
            user.setFullName(f.getFullName());
            user.setPassword(encoder.encode(f.getPassword()));
            user.setRole(Role.PATIENT);
            users.save(user);
            p.setUser(user);
        }
        patients.save(p);
        p.setPatientCode(String.format("PAT%06d", p.getId()));
        notifications.notifyRole(Role.ADMIN, "New patient registered", p.getFullName() + " (" + p.getPatientCode() + ") was registered.",
                NotificationType.PATIENT, "/patients/" + p.getId());
        notifications.notifyRole(Role.RECEPTIONIST, "New patient registered", p.getFullName() + " (" + p.getPatientCode() + ") was registered.",
                NotificationType.PATIENT, "/patients/" + p.getId());
        if (p.getUser() != null)
            notifications.notifyUser(p.getUser(), "Welcome to " + "MediCare", "Your patient ID is " + p.getPatientCode() + ". You can now book appointments online.",
                    NotificationType.PATIENT, "/portal/book");
        audit.log("PATIENT_REGISTERED", "Patient", p.getId(), p.getPatientCode());
        return p;
    }

    @Transactional
    public Patient update(Long id, PatientForm f) {
        Patient p = get(id);
        apply(p, f);
        if (p.getUser() != null) {
            p.getUser().setFullName(f.getFullName());
            p.setEmail(p.getUser().getEmail());
        }
        audit.log("PATIENT_UPDATED", "Patient", p.getId(), p.getPatientCode());
        return p;
    }

    @Transactional
    public void toggleActive(Long id) {
        Patient p = get(id);
        p.setActive(!p.isActive());
        if (p.getUser() != null) p.getUser().setStatus(p.isActive() ? AccountStatus.ACTIVE : AccountStatus.INACTIVE);
        audit.log(p.isActive() ? "PATIENT_ACTIVATED" : "PATIENT_DEACTIVATED", "Patient", p.getId(), p.getPatientCode());
    }

    public PatientForm toForm(Patient p) {
        PatientForm f = new PatientForm();
        f.setId(p.getId());
        f.setFullName(p.getFullName());
        f.setDateOfBirth(p.getDateOfBirth());
        f.setGender(p.getGender());
        f.setPhone(p.getPhone());
        f.setEmail(p.getEmail());
        f.setAddress(p.getAddress());
        f.setBloodGroup(p.getBloodGroup());
        f.setEmergencyContactName(p.getEmergencyContactName());
        f.setEmergencyContactPhone(p.getEmergencyContactPhone());
        f.setMedicalBackground(p.getMedicalBackground());
        f.setAllergies(p.getAllergies());
        return f;
    }

    private void apply(Patient p, PatientForm f) {
        p.setFullName(f.getFullName().trim());
        p.setDateOfBirth(f.getDateOfBirth());
        p.setGender(f.getGender());
        p.setPhone(f.getPhone().trim());
        p.setEmail(f.getEmail() == null || f.getEmail().isBlank() ? null : f.getEmail().trim().toLowerCase());
        p.setAddress(f.getAddress());
        p.setBloodGroup(f.getBloodGroup());
        p.setEmergencyContactName(f.getEmergencyContactName());
        p.setEmergencyContactPhone(f.getEmergencyContactPhone());
        p.setMedicalBackground(f.getMedicalBackground());
        p.setAllergies(f.getAllergies());
    }

    private void validateAccount(PatientForm f) {
        if (f.getEmail() == null || f.getEmail().isBlank()) throw new BusinessException("An email address is required to create a portal login.");
        if (!PasswordRules.isValid(f.getPassword())) throw new BusinessException(PasswordRules.MESSAGE);
        if (users.existsByEmailIgnoreCase(f.getEmail().trim())) throw new BusinessException("That email is already used by another account.");
    }
}
