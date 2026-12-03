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
@RequestMapping("/pharmacy")
@PreAuthorize("hasRole('ADMIN')")
public class PharmacyController {
    private final PharmacyService pharmacy;

    public PharmacyController(PharmacyService pharmacy) { this.pharmacy = pharmacy; }

    @GetMapping
    public String stock(@RequestParam(defaultValue = "") String q, @RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("page", pharmacy.search(q, PageRequest.of(Math.max(page, 0), 10, Sort.by("name"))));
        model.addAttribute("q", q);
        model.addAttribute("pendingCount", pharmacy.pendingPrescriptions().size());
        return "pharmacy/list";
    }

    @GetMapping("/medicines/new")
    public String newForm(Model model) {
        model.addAttribute("form", new MedicineForm());
        return "pharmacy/form";
    }

    @PostMapping("/medicines/new")
    public String create(@Valid @ModelAttribute("form") MedicineForm form, BindingResult br, RedirectAttributes ra) {
        if (br.hasErrors()) return "pharmacy/form";
        Medicine m = pharmacy.save(null, form);
        ra.addFlashAttribute("success", "Medicine added. Now receive a stock batch.");
        return "redirect:/pharmacy/medicines/" + m.getId();
    }

    @GetMapping("/medicines/{id}/edit")
    public String editForm(@PathVariable Long id, Model model) {
        model.addAttribute("form", pharmacy.toForm(pharmacy.get(id)));
        return "pharmacy/form";
    }

    @PostMapping("/medicines/{id}/edit")
    public String update(@PathVariable Long id, @Valid @ModelAttribute("form") MedicineForm form, BindingResult br, RedirectAttributes ra) {
        if (br.hasErrors()) return "pharmacy/form";
        pharmacy.save(id, form);
        ra.addFlashAttribute("success", "Medicine updated.");
        return "redirect:/pharmacy/medicines/" + id;
    }

    @GetMapping("/medicines/{id}")
    public String detail(@PathVariable Long id, Model model) {
        Medicine m = pharmacy.get(id);
        BatchForm b = new BatchForm();
        b.setMedicineId(id);
        model.addAttribute("medicine", m);
        model.addAttribute("batchForm", b);
        model.addAttribute("movements", pharmacy.movementsFor(id));
        return "pharmacy/view";
    }

    @PostMapping("/batches")
    public String addBatch(@Valid @ModelAttribute("batchForm") BatchForm form, BindingResult br, Model model, RedirectAttributes ra) {
        if (br.hasErrors()) {
            Medicine m = pharmacy.get(form.getMedicineId());
            model.addAttribute("medicine", m);
            model.addAttribute("movements", pharmacy.movementsFor(m.getId()));
            return "pharmacy/view";
        }
        pharmacy.addBatch(form);
        ra.addFlashAttribute("success", "Stock received.");
        return "redirect:/pharmacy/medicines/" + form.getMedicineId();
    }

    @PostMapping("/batches/{id}/adjust")
    public String adjust(@PathVariable Long id, @RequestParam int delta, @RequestParam(required = false) String reason,
                         @RequestParam Long medicineId, RedirectAttributes ra) {
        pharmacy.adjust(id, delta, reason);
        ra.addFlashAttribute("success", "Stock adjusted.");
        return "redirect:/pharmacy/medicines/" + medicineId;
    }

    @GetMapping("/dispense")
    public String dispenseQueue(Model model) {
        model.addAttribute("prescriptions", pharmacy.pendingPrescriptions());
        model.addAttribute("movements", pharmacy.recentMovements());
        return "pharmacy/dispense";
    }

    @PostMapping("/dispense/{prescriptionId}")
    public String dispense(@PathVariable Long prescriptionId, RedirectAttributes ra) {
        pharmacy.dispense(prescriptionId);
        ra.addFlashAttribute("success", "Medicines dispensed, stock updated and charges added to the patient's bill.");
        return "redirect:/pharmacy/dispense";
    }
}
