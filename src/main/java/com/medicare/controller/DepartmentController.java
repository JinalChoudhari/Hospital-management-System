package com.medicare.controller;

import com.medicare.dto.*;
import com.medicare.entity.*;
import com.medicare.enums.*;
import com.medicare.service.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.data.domain.*;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import java.time.*;
import java.util.*;
import java.util.stream.*;

@Controller
@RequestMapping("/departments")
@PreAuthorize("hasRole('ADMIN')")
public class DepartmentController {
    private final DepartmentService departments;

    public DepartmentController(DepartmentService departments) { this.departments = departments; }

    @GetMapping
    public String list(Model model) {
        List<Department> all = departments.all();
        model.addAttribute("departments", all);
        Map<Long, Long> counts = new HashMap<>();
        all.forEach(d -> counts.put(d.getId(), departments.doctorCount(d.getId())));
        model.addAttribute("counts", counts);
        return "departments/list";
    }

    @GetMapping("/new")
    public String newForm(Model model) {
        model.addAttribute("form", new DepartmentForm());
        return "departments/form";
    }

    @PostMapping("/new")
    public String create(@Valid @ModelAttribute("form") DepartmentForm form, BindingResult br, RedirectAttributes ra) {
        if (br.hasErrors()) return "departments/form";
        departments.save(null, form);
        ra.addFlashAttribute("success", "Department created.");
        return "redirect:/departments";
    }

    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable Long id, Model model) {
        model.addAttribute("form", departments.toForm(departments.get(id)));
        return "departments/form";
    }

    @PostMapping("/{id}/edit")
    public String update(@PathVariable Long id, @Valid @ModelAttribute("form") DepartmentForm form, BindingResult br, RedirectAttributes ra) {
        if (br.hasErrors()) return "departments/form";
        departments.save(id, form);
        ra.addFlashAttribute("success", "Department updated.");
        return "redirect:/departments";
    }

    @PostMapping("/{id}/toggle")
    public String toggle(@PathVariable Long id, RedirectAttributes ra) {
        departments.toggleActive(id);
        ra.addFlashAttribute("success", "Department status changed.");
        return "redirect:/departments";
    }
}
