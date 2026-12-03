package com.medicare.controller;

import com.medicare.dto.*;
import com.medicare.entity.*;
import com.medicare.enums.*;
import com.medicare.service.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.data.domain.*;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import java.util.stream.*;

@Controller
@RequestMapping("/appointments")
public class AppointmentController {
    private final AppointmentService appointments;
    private final DepartmentService departments;
    private final DoctorService doctors;
    private final PatientService patients;
    private final CurrentUserService currentUser;

    public AppointmentController(AppointmentService appointments, DepartmentService departments, DoctorService doctors,
                                 PatientService patients, CurrentUserService currentUser) {
        this.appointments = appointments;
        this.departments = departments;
        this.doctors = doctors;
        this.patients = patients;
        this.currentUser = currentUser;
    }

    /** Calendar-first appointment page (day / week / month). */
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST','DOCTOR')")
    public String calendar(Model model) {
        model.addAttribute("summary", appointments.summary());
        model.addAttribute("departments", departments.active());
        model.addAttribute("doctorList", doctors.search("", null, PageRequest.of(0, 100, Sort.by("id"))).getContent());
        return "appointments/calendar";
    }

    @GetMapping("/list")
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST','DOCTOR')")
    public String list(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                       @RequestParam(required = false) Long doctorId, @RequestParam(required = false) Long departmentId,
                       @RequestParam(required = false) AppointmentStatus status, Model model) {
        LocalDate f = from == null ? LocalDate.now() : from;
        LocalDate t = to == null ? f.plusDays(30) : to;
        List<Appointment> rows = appointments.calendar(f, t, doctorId, departmentId).stream()
                .filter(a -> status == null || a.getStatus() == status).collect(Collectors.toList());
        model.addAttribute("rows", rows);
        model.addAttribute("from", f);
        model.addAttribute("to", t);
        model.addAttribute("doctorId", doctorId);
        model.addAttribute("departmentId", departmentId);
        model.addAttribute("status", status);
        model.addAttribute("statuses", AppointmentStatus.values());
        model.addAttribute("departments", departments.active());
        model.addAttribute("doctorList", doctors.search("", null, PageRequest.of(0, 100, Sort.by("id"))).getContent());
        return "appointments/list";
    }

    @GetMapping("/new")
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST')")
    public String newForm(@RequestParam(required = false) Long patientId, Model model) {
        AppointmentForm f = new AppointmentForm();
        if (patientId != null) {
            f.setPatientId(patientId);
            model.addAttribute("selectedPatient", patients.get(patientId));
        }
        bookingData(model, f, "/appointments/new", false);
        return "appointments/book";
    }

    @PostMapping("/new")
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST')")
    public String create(@Valid @ModelAttribute("form") AppointmentForm form, BindingResult br, Model model, RedirectAttributes ra) {
        if (br.hasErrors()) {
            if (form.getPatientId() != null) model.addAttribute("selectedPatient", patients.get(form.getPatientId()));
            bookingData(model, form, "/appointments/new", false);
            return "appointments/book";
        }
        Appointment a = appointments.book(form);
        ra.addFlashAttribute("success", "Appointment " + a.getAppointmentCode() + " booked for " + AppointmentService.when(a) + ".");
        return "redirect:/appointments?open=" + a.getId() + "&date=" + a.getAppointmentDate();
    }

    @PostMapping("/{id}/confirm")
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST','DOCTOR')")
    public String confirm(@PathVariable Long id, HttpServletRequest req, RedirectAttributes ra) {
        appointments.confirm(id);
        ra.addFlashAttribute("success", "Appointment confirmed.");
        return back(req);
    }

    @PostMapping("/{id}/cancel")
    public String cancel(@PathVariable Long id, HttpServletRequest req, RedirectAttributes ra) {
        appointments.cancel(id);
        ra.addFlashAttribute("success", "Appointment cancelled.");
        return back(req);
    }

    @PostMapping("/{id}/complete")
    @PreAuthorize("hasAnyRole('ADMIN','DOCTOR')")
    public String complete(@PathVariable Long id, HttpServletRequest req, RedirectAttributes ra) {
        appointments.complete(id);
        ra.addFlashAttribute("success", "Appointment marked as completed.");
        return back(req);
    }

    @PostMapping("/{id}/checkin")
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST')")
    public String checkIn(@PathVariable Long id, HttpServletRequest req, RedirectAttributes ra) {
        appointments.checkIn(id);
        ra.addFlashAttribute("success", "Patient checked in.");
        return back(req);
    }

    @GetMapping("/{id}/reschedule")
    public String rescheduleForm(@PathVariable Long id, Model model) {
        Appointment a = appointments.getAuthorized(id);
        model.addAttribute("appointment", a);
        return "appointments/reschedule";
    }

    @PostMapping("/{id}/reschedule")
    public String reschedule(@PathVariable Long id, @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                             @RequestParam String time, RedirectAttributes ra) {
        appointments.reschedule(id, date, time);
        ra.addFlashAttribute("success", "Appointment rescheduled.");
        return currentUser.getUser().getRole() == Role.PATIENT ? "redirect:/portal/appointments" : "redirect:/appointments?open=" + id + "&date=" + date;
    }

    // ------------------------------------------------------------------
    private void bookingData(Model model, AppointmentForm f, String action, boolean patientLocked) {
        model.addAttribute("form", f);
        model.addAttribute("departments", departments.active());
        model.addAttribute("action", action);
        model.addAttribute("patientLocked", patientLocked);
        model.addAttribute("today", LocalDate.now());
    }

    static String back(HttpServletRequest req) { return back(req, "/appointments"); }

    /** Redirect to the page the user came from (same host only), otherwise to the fallback. */
    static String back(HttpServletRequest req, String fallback) {
        String referer = req.getHeader("Referer");
        if (referer != null && referer.contains("://" + req.getServerName())) return "redirect:" + referer;
        return "redirect:" + fallback;
    }
}
