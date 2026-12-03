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
@RequestMapping("/lab")
@PreAuthorize("hasAnyRole('ADMIN','DOCTOR','PATIENT')")
public class LabController {
    private final LabService lab;
    private final CurrentUserService currentUser;
    private final SettingService settings;

    public LabController(LabService lab, CurrentUserService currentUser, SettingService settings) {
        this.lab = lab;
        this.currentUser = currentUser;
        this.settings = settings;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','DOCTOR')")
    public String queue(@RequestParam(required = false) LabStatus status, Model model) {
        boolean doctor = currentUser.getUser().getRole() == Role.DOCTOR;
        model.addAttribute("requests", doctor ? lab.listForDoctor(currentUser.getDoctor().getId(), status) : lab.listAll(status));
        model.addAttribute("status", status);
        model.addAttribute("statuses", LabStatus.values());
        return "lab/queue";
    }

    @GetMapping("/tests")
    @PreAuthorize("hasRole('ADMIN')")
    public String catalogue(@RequestParam(required = false) Long edit, Model model) {
        model.addAttribute("tests", lab.catalogue());
        LabTestForm f = new LabTestForm();
        if (edit != null) {
            LabTest t = lab.getTest(edit);
            f.setId(t.getId());
            f.setName(t.getName());
            f.setCategory(t.getCategory());
            f.setPrice(t.getPrice());
            f.setActive(t.isActive());
        }
        model.addAttribute("form", f);
        return "lab/tests";
    }

    @PostMapping("/tests")
    @PreAuthorize("hasRole('ADMIN')")
    public String saveTest(@Valid @ModelAttribute("form") LabTestForm form, BindingResult br, Model model, RedirectAttributes ra) {
        if (br.hasErrors()) {
            model.addAttribute("tests", lab.catalogue());
            return "lab/tests";
        }
        lab.saveTest(form.getId(), form);
        ra.addFlashAttribute("success", "Test saved.");
        return "redirect:/lab/tests";
    }

    @GetMapping("/{id}")
    public String report(@PathVariable Long id, Model model) {
        model.addAttribute("req", lab.getAuthorized(id));
        model.addAttribute("hospitalAddress", settings.hospitalAddress());
        model.addAttribute("hospitalPhone", settings.hospitalPhone());
        return "lab/report";
    }

    @GetMapping("/{id}/process")
    @PreAuthorize("hasRole('ADMIN')")
    public String processForm(@PathVariable Long id, Model model) {
        model.addAttribute("req", lab.get(id));
        model.addAttribute("form", new LabResultForm());
        return "lab/process";
    }

    @PostMapping("/{id}/start")
    @PreAuthorize("hasRole('ADMIN')")
    public String start(@PathVariable Long id, RedirectAttributes ra) {
        lab.start(id);
        ra.addFlashAttribute("success", "Test marked as in progress.");
        return "redirect:/lab";
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasRole('ADMIN')")
    public String cancel(@PathVariable Long id, RedirectAttributes ra) {
        lab.cancel(id);
        ra.addFlashAttribute("success", "Request cancelled.");
        return "redirect:/lab";
    }

    @PostMapping("/{id}/result")
    @PreAuthorize("hasRole('ADMIN')")
    public String saveResult(@PathVariable Long id, @Valid @ModelAttribute("form") LabResultForm form, BindingResult br, Model model, RedirectAttributes ra) {
        if (br.hasErrors()) {
            model.addAttribute("req", lab.get(id));
            return "lab/process";
        }
        lab.saveResult(id, form);
        ra.addFlashAttribute("success", "Result saved and the request is completed.");
        return "redirect:/lab";
    }

    @PostMapping("/{id}/review")
    @PreAuthorize("hasRole('DOCTOR')")
    public String review(@PathVariable Long id, RedirectAttributes ra) {
        lab.review(id);
        ra.addFlashAttribute("success", "Result reviewed. The report is now visible to the patient.");
        return "redirect:/lab/" + id;
    }

    @GetMapping("/{id}/attachment")
    public ResponseEntity<Resource> attachment(@PathVariable Long id) {
        LabRequest r = lab.getAuthorized(id);
        if (r.getResult() == null || r.getResult().getAttachmentPath() == null) throw new ResourceNotFoundException("No attachment");
        Resource res = new FileSystemResource(lab.resolveAttachment(r.getResult()));
        if (!res.exists()) throw new ResourceNotFoundException("File missing");
        String name = r.getResult().getAttachmentName() == null ? "report" : r.getResult().getAttachmentName().replaceAll("[\"\\r\\n]", "_");
        String lower = name.toLowerCase();
        MediaType type = lower.endsWith(".pdf") ? MediaType.APPLICATION_PDF : lower.endsWith(".png") ? MediaType.IMAGE_PNG : MediaType.IMAGE_JPEG;
        return ResponseEntity.ok().contentType(type)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + name + "\"").body(res);
    }
}
