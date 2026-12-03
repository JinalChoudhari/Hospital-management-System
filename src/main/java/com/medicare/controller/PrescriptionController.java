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
@RequestMapping("/prescriptions")
public class PrescriptionController {
    private final ConsultationService consultations;
    private final SettingService settings;

    public PrescriptionController(ConsultationService consultations, SettingService settings) {
        this.consultations = consultations;
        this.settings = settings;
    }

    /** Print-friendly prescription (doctor, admin, or the patient who owns it). */
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','DOCTOR','PATIENT')")
    public String view(@PathVariable Long id, Model model) {
        model.addAttribute("prescription", consultations.getPrescription(id));
        model.addAttribute("hospitalAddress", settings.hospitalAddress());
        model.addAttribute("hospitalPhone", settings.hospitalPhone());
        return "prescriptions/view";
    }
}
