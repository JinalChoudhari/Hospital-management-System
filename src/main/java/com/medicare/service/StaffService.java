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
public class StaffService {
    private final UserRepository users;
    private final StaffRepository staff;
    private final DepartmentRepository departments;
    private final DoctorRepository doctors;
    private final PatientRepository patients;
    private final PasswordEncoder encoder;
    private final AuditService audit;
    private final CurrentUserService currentUser;

    public StaffService(UserRepository users, StaffRepository staff, DepartmentRepository departments,
                        DoctorRepository doctors, PatientRepository patients, PasswordEncoder encoder,
                        AuditService audit, CurrentUserService currentUser) {
        this.users = users;
        this.staff = staff;
        this.departments = departments;
        this.doctors = doctors;
        this.patients = patients;
        this.encoder = encoder;
        this.audit = audit;
        this.currentUser = currentUser;
    }

    @Transactional(readOnly = true)
    public Page<User> search(String q, Role role, Pageable pageable) {
        return users.search(q == null ? "" : q.trim(), role, pageable);
    }

    @Transactional(readOnly = true)
    public Optional<Staff> staffFor(User u) { return staff.findByUser(u); }

    @Transactional(readOnly = true)
    public User getUser(Long id) { return users.findById(id).orElseThrow(() -> new ResourceNotFoundException("User not found")); }

    @Transactional
    public void create(StaffForm f) {
        if (f.getRole() != Role.ADMIN && f.getRole() != Role.RECEPTIONIST)
            throw new BusinessException("Doctors are added from the Doctors module; patients from Patient registration.");
        if (!PasswordRules.isValid(f.getPassword())) throw new BusinessException(PasswordRules.MESSAGE);
        if (users.existsByEmailIgnoreCase(f.getEmail().trim())) throw new BusinessException("That email is already used by another account.");
        User u = new User();
        u.setEmail(f.getEmail().trim().toLowerCase());
        u.setFullName(f.getFullName().trim());
        u.setPassword(encoder.encode(f.getPassword()));
        u.setRole(f.getRole());
        users.save(u);
        Staff s = new Staff();
        s.setUser(u);
        applyProfile(s, f);
        staff.save(s);
        audit.log("STAFF_CREATED", "User", u.getId(), u.getEmail() + " as " + u.getRole());
    }

    @Transactional
    public void update(Long userId, StaffForm f) {
        User u = getUser(userId);
        if (u.getRole() != Role.ADMIN && u.getRole() != Role.RECEPTIONIST) throw new BusinessException("Only admin and receptionist accounts are edited here.");
        if (f.getRole() != Role.ADMIN && f.getRole() != Role.RECEPTIONIST) throw new BusinessException("Role must be Admin or Receptionist.");
        if (u.getId().equals(currentUser.getUser().getId()) && f.getRole() != u.getRole())
            throw new BusinessException("You cannot change your own role.");
        u.setFullName(f.getFullName().trim());
        u.setRole(f.getRole());
        if (f.getPassword() != null && !f.getPassword().isBlank()) {
            if (!PasswordRules.isValid(f.getPassword())) throw new BusinessException(PasswordRules.MESSAGE);
            u.setPassword(encoder.encode(f.getPassword()));
        }
        Staff s = staff.findByUser(u).orElseGet(() -> {
            Staff n = new Staff();
            n.setUser(u);
            return n;
        });
        applyProfile(s, f);
        staff.save(s);
        audit.log("STAFF_UPDATED", "User", u.getId(), u.getEmail());
    }

    @Transactional
    public void toggleStatus(Long userId) {
        User u = getUser(userId);
        if (u.getId().equals(currentUser.getUser().getId())) throw new BusinessException("You cannot deactivate your own account.");
        boolean nowActive = u.getStatus() != AccountStatus.ACTIVE;
        u.setStatus(nowActive ? AccountStatus.ACTIVE : AccountStatus.INACTIVE);
        if (u.getRole() == Role.DOCTOR) doctors.findByUser(u).ifPresent(d -> d.setActive(nowActive));
        if (u.getRole() == Role.PATIENT) patients.findByUser(u).ifPresent(p -> p.setActive(nowActive));
        audit.log(nowActive ? "USER_ACTIVATED" : "USER_DEACTIVATED", "User", u.getId(), u.getEmail());
    }

    public StaffForm toForm(User u) {
        StaffForm f = new StaffForm();
        f.setId(u.getId());
        f.setFullName(u.getFullName());
        f.setEmail(u.getEmail());
        f.setRole(u.getRole());
        staff.findByUser(u).ifPresent(s -> {
            f.setDepartmentId(s.getDepartment() == null ? null : s.getDepartment().getId());
            f.setDesignation(s.getDesignation());
            f.setPhone(s.getPhone());
            f.setAddress(s.getAddress());
        });
        return f;
    }

    private void applyProfile(Staff s, StaffForm f) {
        s.setDepartment(f.getDepartmentId() == null ? null : departments.findById(f.getDepartmentId()).orElse(null));
        s.setDesignation(f.getDesignation());
        s.setPhone(f.getPhone());
        s.setAddress(f.getAddress());
    }
}
