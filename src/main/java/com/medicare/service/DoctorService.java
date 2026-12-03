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
public class DoctorService {
    private final DoctorRepository doctors;
    private final DepartmentRepository departments;
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final AuditService audit;

    public DoctorService(DoctorRepository doctors, DepartmentRepository departments, UserRepository users,
                         PasswordEncoder encoder, AuditService audit) {
        this.doctors = doctors;
        this.departments = departments;
        this.users = users;
        this.encoder = encoder;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public Page<Doctor> search(String q, Long deptId, Pageable pageable) {
        return doctors.search(q == null ? "" : q.trim(), deptId, pageable);
    }

    @Transactional(readOnly = true)
    public Doctor get(Long id) {
        return doctors.findById(id).orElseThrow(() -> new ResourceNotFoundException("Doctor not found"));
    }

    @Transactional
    public Doctor create(DoctorForm f) {
        if (!PasswordRules.isValid(f.getPassword())) throw new BusinessException(PasswordRules.MESSAGE);
        if (users.existsByEmailIgnoreCase(f.getEmail().trim())) throw new BusinessException("That email is already used by another account.");
        User u = new User();
        u.setEmail(f.getEmail().trim().toLowerCase());
        u.setFullName(f.getFullName().trim());
        u.setPassword(encoder.encode(f.getPassword()));
        u.setRole(Role.DOCTOR);
        users.save(u);
        Doctor d = new Doctor();
        d.setUser(u);
        apply(d, f);
        doctors.save(d);
        d.setDoctorCode(String.format("DOC%04d", d.getId()));
        audit.log("DOCTOR_CREATED", "Doctor", d.getId(), d.getName());
        return d;
    }

    @Transactional
    public Doctor update(Long id, DoctorForm f) {
        Doctor d = get(id);
        apply(d, f);
        d.getUser().setFullName(f.getFullName().trim());
        if (f.getPassword() != null && !f.getPassword().isBlank()) {
            if (!PasswordRules.isValid(f.getPassword())) throw new BusinessException(PasswordRules.MESSAGE);
            d.getUser().setPassword(encoder.encode(f.getPassword()));
        }
        d.getUser().setStatus(f.isActive() ? AccountStatus.ACTIVE : AccountStatus.INACTIVE);
        audit.log("DOCTOR_UPDATED", "Doctor", d.getId(), d.getName());
        return d;
    }

    @Transactional
    public void toggleActive(Long id) {
        Doctor d = get(id);
        d.setActive(!d.isActive());
        d.getUser().setStatus(d.isActive() ? AccountStatus.ACTIVE : AccountStatus.INACTIVE);
        audit.log(d.isActive() ? "DOCTOR_ACTIVATED" : "DOCTOR_DEACTIVATED", "Doctor", d.getId(), d.getName());
    }

    @Transactional
    public void setAvailability(Long id, DoctorAvailability availability) {
        Doctor d = get(id);
        d.setAvailability(availability);
    }

    public DoctorForm toForm(Doctor d) {
        DoctorForm f = new DoctorForm();
        f.setId(d.getId());
        f.setFullName(d.getName());
        f.setEmail(d.getUser().getEmail());
        f.setPhone(d.getPhone());
        f.setQualification(d.getQualification());
        f.setSpecialization(d.getSpecialization());
        f.setDepartmentId(d.getDepartment().getId());
        f.setConsultationFee(d.getConsultationFee());
        f.setAvailableDays(new ArrayList<>(d.getDayList()));
        f.setStartTime(d.getStartTime());
        f.setEndTime(d.getEndTime());
        f.setSlotMinutes(d.getSlotMinutes());
        f.setAvailability(d.getAvailability());
        f.setActive(d.isActive());
        return f;
    }

    private void apply(Doctor d, DoctorForm f) {
        if (f.getEndTime() == null || f.getStartTime() == null || !f.getEndTime().isAfter(f.getStartTime()))
            throw new BusinessException("Working hours: end time must be after start time.");
        d.setDepartment(departments.findById(f.getDepartmentId()).orElseThrow(() -> new BusinessException("Department not found")));
        d.setPhone(f.getPhone());
        d.setQualification(f.getQualification());
        d.setSpecialization(f.getSpecialization());
        d.setConsultationFee(f.getConsultationFee());
        d.setAvailableDays(String.join(",", f.getAvailableDays() == null ? List.of() : f.getAvailableDays()));
        d.setStartTime(f.getStartTime());
        d.setEndTime(f.getEndTime());
        d.setSlotMinutes(f.getSlotMinutes());
        d.setAvailability(f.getAvailability() == null ? DoctorAvailability.AVAILABLE : f.getAvailability());
        d.setActive(f.isActive());
    }

    /** Doctors manage their own working days, hours and availability status. */
    @Transactional
    public void updateSchedule(Doctor d, List<String> days, LocalTime start, LocalTime end, int slotMinutes, DoctorAvailability availability) {
        if (start == null || end == null || !end.isAfter(start)) throw new BusinessException("End time must be after start time.");
        if (slotMinutes < 10 || slotMinutes > 120) throw new BusinessException("Slot length must be between 10 and 120 minutes.");
        d.setAvailableDays(String.join(",", days == null ? List.of() : days));
        d.setStartTime(start);
        d.setEndTime(end);
        d.setSlotMinutes(slotMinutes);
        d.setAvailability(availability == null ? DoctorAvailability.AVAILABLE : availability);
        audit.log("DOCTOR_SCHEDULE_UPDATED", "Doctor", d.getId(), d.getName());
    }

}
