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
public class DepartmentService {
    private final DepartmentRepository departments;
    private final DoctorRepository doctors;
    private final AuditService audit;

    public DepartmentService(DepartmentRepository departments, DoctorRepository doctors, AuditService audit) {
        this.departments = departments;
        this.doctors = doctors;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public List<Department> all() { return departments.findAllByOrderByNameAsc(); }

    @Transactional(readOnly = true)
    public List<Department> active() { return departments.findByActiveTrueOrderByNameAsc(); }

    @Transactional(readOnly = true)
    public long doctorCount(Long id) { return doctors.countByDepartmentId(id); }

    @Transactional(readOnly = true)
    public Department get(Long id) {
        return departments.findById(id).orElseThrow(() -> new ResourceNotFoundException("Department not found"));
    }

    @Transactional
    public Department save(Long id, DepartmentForm f) {
        Department d = id == null ? new Department() : get(id);
        departments.findByNameIgnoreCase(f.getName().trim()).ifPresent(existing -> {
            if (!existing.getId().equals(id)) throw new BusinessException("A department with this name already exists.");
        });
        d.setName(f.getName().trim());
        d.setDescription(f.getDescription());
        d.setPhone(f.getPhone());
        d.setLocation(f.getLocation());
        d.setActive(f.isActive());
        departments.save(d);
        audit.log(id == null ? "DEPARTMENT_CREATED" : "DEPARTMENT_UPDATED", "Department", d.getId(), d.getName());
        return d;
    }

    @Transactional
    public void toggleActive(Long id) {
        Department d = get(id);
        d.setActive(!d.isActive());
        audit.log(d.isActive() ? "DEPARTMENT_ACTIVATED" : "DEPARTMENT_DEACTIVATED", "Department", d.getId(), d.getName());
    }

    public DepartmentForm toForm(Department d) {
        DepartmentForm f = new DepartmentForm();
        f.setId(d.getId());
        f.setName(d.getName());
        f.setDescription(d.getDescription());
        f.setPhone(d.getPhone());
        f.setLocation(d.getLocation());
        f.setActive(d.isActive());
        return f;
    }
}
