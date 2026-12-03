package com.medicare.service;

import com.medicare.dto.*;
import com.medicare.entity.*;
import com.medicare.enums.*;
import com.medicare.exception.*;
import com.medicare.repository.*;
import org.springframework.data.domain.*;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.*;

@Service
public class ProfileService {
    private final UserRepository users;
    private final PatientRepository patients;
    private final DoctorRepository doctors;
    private final StaffRepository staff;
    private final PasswordEncoder encoder;
    private final CurrentUserService currentUser;
    private final AuditService audit;

    public ProfileService(UserRepository users, PatientRepository patients, DoctorRepository doctors, StaffRepository staff,
                          PasswordEncoder encoder, CurrentUserService currentUser, AuditService audit) {
        this.users = users;
        this.patients = patients;
        this.doctors = doctors;
        this.staff = staff;
        this.encoder = encoder;
        this.currentUser = currentUser;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public ProfileForm current() {
        User u = currentUser.getUser();
        ProfileForm f = new ProfileForm();
        f.setFullName(u.getFullName());
        switch (u.getRole()) {
            case PATIENT -> patients.findByUser(u).ifPresent(p -> f.setPhone(p.getPhone()));
            case DOCTOR -> doctors.findByUser(u).ifPresent(d -> f.setPhone(d.getPhone()));
            default -> staff.findByUser(u).ifPresent(s -> f.setPhone(s.getPhone()));
        }
        return f;
    }

    @Transactional
    public void update(ProfileForm f) {
        User u = users.findById(currentUser.getUser().getId()).orElseThrow();
        u.setFullName(f.getFullName().trim());
        switch (u.getRole()) {
            case PATIENT -> patients.findByUser(u).ifPresent(p -> { p.setFullName(f.getFullName().trim()); if (f.getPhone() != null && !f.getPhone().isBlank()) p.setPhone(f.getPhone()); });
            case DOCTOR -> doctors.findByUser(u).ifPresent(d -> d.setPhone(f.getPhone()));
            default -> {
                Staff s = staff.findByUser(u).orElseGet(() -> { Staff n = new Staff(); n.setUser(u); return n; });
                s.setPhone(f.getPhone());
                staff.save(s);
            }
        }
        audit.log("PROFILE_UPDATED", "User", u.getId(), u.getEmail());
    }

    @Transactional
    public void changePassword(PasswordForm f) {
        User u = users.findById(currentUser.getUser().getId()).orElseThrow();
        if (!encoder.matches(f.getCurrentPassword(), u.getPassword())) throw new BusinessException("Current password is incorrect.");
        if (!f.getNewPassword().equals(f.getConfirmPassword())) throw new BusinessException("New password and confirmation do not match.");
        u.setPassword(encoder.encode(f.getNewPassword()));
        audit.log("PASSWORD_CHANGED", "User", u.getId(), u.getEmail());
    }
}
