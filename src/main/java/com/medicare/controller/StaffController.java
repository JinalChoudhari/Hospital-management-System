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
@RequestMapping("/staff")
@PreAuthorize("hasRole('ADMIN')")
public class StaffController {
    private final StaffService staff;
    private final DepartmentService departments;

    public StaffController(StaffService staff, DepartmentService departments) {
        this.staff = staff;
        this.departments = departments;
    }

    @GetMapping
    public String list(@RequestParam(defaultValue = "") String q, @RequestParam(required = false) Role role,
                       @RequestParam(defaultValue = "0") int page, Model model) {
        Page<User> p = staff.search(q, role, PageRequest.of(Math.max(page, 0), 10, Sort.by("fullName")));
        Map<Long, Staff> details = new HashMap<>();
        p.forEach(u -> staff.staffFor(u).ifPresent(s -> details.put(u.getId(), s)));
        model.addAttribute("page", p);
        model.addAttribute("details", details);
        model.addAttribute("q", q);
        model.addAttribute("role", role);
        model.addAttribute("roles", Role.values());
        return "staff/list";
    }

    @GetMapping("/new")
    public String newForm(Model model) {
        model.addAttribute("form", new StaffForm());
        model.addAttribute("departments", departments.active());
        return "staff/form";
    }

    @PostMapping("/new")
    public String create(@Valid @ModelAttribute("form") StaffForm form, BindingResult br, Model model, RedirectAttributes ra) {
        if (br.hasErrors()) { model.addAttribute("departments", departments.active()); return "staff/form"; }
        staff.create(form);
        ra.addFlashAttribute("success", "Staff account created.");
        return "redirect:/staff";
    }

    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable Long id, Model model) {
        User u = staff.getUser(id);
        model.addAttribute("form", staff.toForm(u));
        model.addAttribute("editing", true);
        model.addAttribute("departments", departments.active());
        return "staff/form";
    }

    @PostMapping("/{id}/edit")
    public String update(@PathVariable Long id, @Valid @ModelAttribute("form") StaffForm form, BindingResult br, Model model, RedirectAttributes ra) {
        if (br.hasErrors()) {
            model.addAttribute("editing", true);
            model.addAttribute("departments", departments.active());
            return "staff/form";
        }
        staff.update(id, form);
        ra.addFlashAttribute("success", "Staff account updated.");
        return "redirect:/staff";
    }

    @PostMapping("/{id}/toggle")
    public String toggle(@PathVariable Long id, RedirectAttributes ra) {
        staff.toggleStatus(id);
        ra.addFlashAttribute("success", "Account status changed.");
        return "redirect:/staff";
    }
}
