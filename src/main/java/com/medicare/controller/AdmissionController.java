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
@RequestMapping("/admissions")
@PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST','DOCTOR')")
public class AdmissionController {
    private final AdmissionService admissions;
    private final PatientService patients;
    private final DoctorService doctors;
    private final CurrentUserService currentUser;
    private final SettingService settings;

    public AdmissionController(AdmissionService admissions, PatientService patients, DoctorService doctors,
                               CurrentUserService currentUser, SettingService settings) {
        this.admissions = admissions;
        this.patients = patients;
        this.doctors = doctors;
        this.currentUser = currentUser;
        this.settings = settings;
    }

    @GetMapping
    public String list(@RequestParam(required = false) AdmissionStatus status, @RequestParam(defaultValue = "0") int page, Model model) {
        if (currentUser.getUser().getRole() == Role.DOCTOR) {
            model.addAttribute("doctorOnly", true);
            model.addAttribute("rows", admissions.activeForDoctor(currentUser.getDoctor().getId()));
        } else {
            Page<Admission> p = admissions.list(status, PageRequest.of(Math.max(page, 0), 10));
            model.addAttribute("page", p);
            model.addAttribute("rows", p.getContent());
        }
        model.addAttribute("status", status);
        model.addAttribute("statuses", AdmissionStatus.values());
        return "admissions/list";
    }

    @GetMapping("/new")
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST')")
    public String newForm(@RequestParam(required = false) Long bedId, @RequestParam(required = false) Long patientId, Model model) {
        AdmissionForm f = new AdmissionForm();
        f.setBedId(bedId);
        f.setPatientId(patientId);
        if (patientId != null) model.addAttribute("selectedPatient", patients.get(patientId));
        formData(model, f);
        return "admissions/form";
    }

    @PostMapping("/new")
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST')")
    public String create(@Valid @ModelAttribute("form") AdmissionForm form, BindingResult br, Model model, RedirectAttributes ra) {
        if (br.hasErrors()) {
            if (form.getPatientId() != null) model.addAttribute("selectedPatient", patients.get(form.getPatientId()));
            formData(model, form);
            return "admissions/form";
        }
        Admission a = admissions.admit(form);
        ra.addFlashAttribute("success", "Patient admitted. Admission ID " + a.getAdmissionCode() + ".");
        return "redirect:/admissions/" + a.getId();
    }

    /** Visual room-and-bed layout. */
    @GetMapping("/beds")
    public String beds(@RequestParam(required = false) RoomType type, @RequestParam(required = false) String ward,
                       @RequestParam(required = false) BedStatus status, Model model) {
        List<Room> rooms = admissions.rooms().stream()
                .filter(r -> type == null || r.getType() == type)
                .filter(r -> ward == null || ward.isBlank() || ward.equalsIgnoreCase(r.getWard()))
                .collect(Collectors.toList());
        model.addAttribute("rooms", rooms);
        model.addAttribute("allRooms", admissions.rooms());
        model.addAttribute("wards", admissions.rooms().stream().map(Room::getWard).filter(Objects::nonNull).distinct().sorted().collect(Collectors.toList()));
        model.addAttribute("occupancy", admissions.activeByBed());
        model.addAttribute("type", type);
        model.addAttribute("ward", ward);
        model.addAttribute("status", status);
        model.addAttribute("roomTypes", RoomType.values());
        model.addAttribute("bedStatuses", BedStatus.values());
        return "admissions/beds";
    }

    @PostMapping("/rooms")
    @PreAuthorize("hasRole('ADMIN')")
    public String addRoom(@RequestParam String roomNumber, @RequestParam(required = false) String ward, @RequestParam RoomType type,
                          @RequestParam BigDecimal dailyRate, @RequestParam(defaultValue = "1") int bedCount, RedirectAttributes ra) {
        admissions.addRoom(roomNumber, ward, type, dailyRate, bedCount);
        ra.addFlashAttribute("success", "Room " + roomNumber + " added.");
        return "redirect:/admissions/beds";
    }

    @PostMapping("/beds")
    @PreAuthorize("hasRole('ADMIN')")
    public String addBed(@RequestParam Long roomId, @RequestParam String bedNumber, RedirectAttributes ra) {
        admissions.addBed(roomId, bedNumber);
        ra.addFlashAttribute("success", "Bed added.");
        return "redirect:/admissions/beds";
    }

    @PostMapping("/beds/{id}/status")
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST')")
    public String bedStatus(@PathVariable Long id, @RequestParam BedStatus status, RedirectAttributes ra) {
        admissions.setBedStatus(id, status);
        ra.addFlashAttribute("success", "Bed status updated.");
        return "redirect:/admissions/beds";
    }

    @GetMapping("/{id}")
    public String view(@PathVariable Long id, Model model) {
        model.addAttribute("admission", admissions.getAuthorized(id));
        model.addAttribute("hospitalAddress", settings.hospitalAddress());
        model.addAttribute("hospitalPhone", settings.hospitalPhone());
        return "admissions/view";
    }

    @PostMapping("/{id}/progress")
    @PreAuthorize("hasAnyRole('ADMIN','DOCTOR')")
    public String progress(@PathVariable Long id, @RequestParam String treatmentStatus, @RequestParam(required = false) String nursingAssignment, RedirectAttributes ra) {
        admissions.updateProgress(id, treatmentStatus, nursingAssignment);
        ra.addFlashAttribute("success", "Admission updated.");
        return "redirect:/admissions/" + id;
    }

    @PostMapping("/{id}/discharge")
    @PreAuthorize("hasAnyRole('ADMIN','DOCTOR')")
    public String discharge(@PathVariable Long id, @RequestParam String dischargeSummary, RedirectAttributes ra) {
        admissions.discharge(id, dischargeSummary);
        ra.addFlashAttribute("success", "Patient discharged and bed released.");
        return "redirect:/admissions/" + id;
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasRole('ADMIN')")
    public String cancel(@PathVariable Long id, RedirectAttributes ra) {
        admissions.cancel(id);
        ra.addFlashAttribute("success", "Admission cancelled and bed released.");
        return "redirect:/admissions";
    }

    private void formData(Model model, AdmissionForm f) {
        model.addAttribute("form", f);
        model.addAttribute("beds", admissions.availableBeds());
        model.addAttribute("doctorList", doctors.search("", null, PageRequest.of(0, 100, Sort.by("id"))).getContent().stream().filter(Doctor::isActive).collect(Collectors.toList()));
    }
}
