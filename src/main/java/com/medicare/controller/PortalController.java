package com.medicare.controller;

import com.medicare.dto.*;
import com.medicare.entity.*;
import com.medicare.enums.*;
import com.medicare.exception.*;
import com.medicare.service.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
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
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import java.util.stream.*;

@Controller
@RequestMapping("/portal")
@PreAuthorize("hasRole('PATIENT')")
public class PortalController {
    private final PortalService portal;
    private final AppointmentService appointments;
    private final DepartmentService departments;

    public PortalController(PortalService portal, AppointmentService appointments, DepartmentService departments) {
        this.portal = portal;
        this.appointments = appointments;
        this.departments = departments;
    }

    @GetMapping("/book")
    public String bookForm(Model model) {
        bookingData(model, new AppointmentForm());
        return "appointments/book";
    }

    @PostMapping("/book")
    public String book(@ModelAttribute("form") AppointmentForm form, BindingResult br, Model model, RedirectAttributes ra) {
        // the patient is always the signed-in user, so patientId is filled in on the server
        if (form.getDepartmentId() == null || form.getDoctorId() == null || form.getDate() == null || form.getTime() == null || form.getTime().isBlank()) {
            model.addAttribute("error", "Please choose a department, doctor, date and time slot.");
            bookingData(model, form);
            return "appointments/book";
        }
        Appointment a = appointments.book(form);
        ra.addFlashAttribute("success", "Appointment requested for " + AppointmentService.when(a) + ". You will be notified once it is confirmed.");
        return "redirect:/portal/appointments";
    }

    @GetMapping("/appointments")
    public String appointments(Model model) {
        model.addAttribute("appointments", portal.appointments());
        model.addAttribute("today", LocalDate.now());
        return "portal/appointments";
    }

    @GetMapping("/records")
    public String records(Model model) {
        model.addAttribute("consultations", portal.consultations());
        model.addAttribute("admissions", portal.admissions());
        return "portal/records";
    }

    @GetMapping("/prescriptions")
    public String prescriptions(Model model) {
        model.addAttribute("prescriptions", portal.prescriptions());
        return "portal/prescriptions";
    }

    @GetMapping("/lab")
    public String lab(Model model) {
        model.addAttribute("reports", portal.labReports());
        model.addAttribute("pending", portal.pendingLabs());
        return "portal/lab";
    }

    @GetMapping("/bills")
    public String bills(Model model) {
        model.addAttribute("invoices", portal.invoices());
        return "portal/bills";
    }

    private void bookingData(Model model, AppointmentForm f) {
        model.addAttribute("form", f);
        model.addAttribute("departments", departments.active());
        model.addAttribute("action", "/portal/book");
        model.addAttribute("patientLocked", true);
        model.addAttribute("today", LocalDate.now());
    }
}
