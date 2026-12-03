package com.medicare.service;

import com.medicare.entity.Doctor;
import com.medicare.entity.Patient;
import com.medicare.entity.User;
import com.medicare.exception.BusinessException;
import com.medicare.repository.DoctorRepository;
import com.medicare.repository.PatientRepository;
import com.medicare.repository.UserRepository;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

/** Helper to find out who is logged in (user, doctor profile or patient profile). */
@Service
public class CurrentUserService {
    private final UserRepository users;
    private final DoctorRepository doctors;
    private final PatientRepository patients;

    public CurrentUserService(UserRepository users, DoctorRepository doctors, PatientRepository patients) {
        this.users = users;
        this.doctors = doctors;
        this.patients = patients;
    }

    public User getUserOrNull() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) return null;
        return users.findByEmailIgnoreCase(auth.getName()).orElse(null);
    }

    public User getUser() {
        User u = getUserOrNull();
        if (u == null) throw new BusinessException("You must be signed in.");
        return u;
    }

    public Doctor getDoctor() {
        return doctors.findByUser(getUser()).orElseThrow(() -> new BusinessException("No doctor profile is linked to this account."));
    }

    public Patient getPatient() {
        return patients.findByUser(getUser()).orElseThrow(() -> new BusinessException("No patient profile is linked to this account."));
    }

    public String actorName() {
        User u = getUserOrNull();
        return u == null ? "system" : u.getFullName() + " (" + u.getRole() + ")";
    }
}
