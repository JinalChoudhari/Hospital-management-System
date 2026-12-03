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
@RequestMapping("/billing")
public class BillingController {
    private final BillingService billing;
    private final PatientService patients;
    private final SettingService settings;

    public BillingController(BillingService billing, PatientService patients, SettingService settings) {
        this.billing = billing;
        this.patients = patients;
        this.settings = settings;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST')")
    public String list(@RequestParam(defaultValue = "") String q, @RequestParam(required = false) PaymentStatus status,
                       @RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("page", billing.search(q, status, PageRequest.of(Math.max(page, 0), 10, Sort.by("createdAt").descending())));
        model.addAttribute("q", q);
        model.addAttribute("status", status);
        model.addAttribute("statuses", PaymentStatus.values());
        return "billing/list";
    }

    @GetMapping("/new")
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST')")
    public String newForm(@RequestParam(required = false) Long patientId, Model model) {
        InvoiceForm f = new InvoiceForm();
        f.setPatientId(patientId);
        if (patientId != null) model.addAttribute("selectedPatient", patients.get(patientId));
        model.addAttribute("form", f);
        model.addAttribute("chargeTypes", ChargeType.values());
        return "billing/form";
    }

    @PostMapping("/new")
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST')")
    public String create(@Valid @ModelAttribute("form") InvoiceForm form, BindingResult br, Model model, RedirectAttributes ra) {
        if (br.hasErrors()) {
            if (form.getPatientId() != null) model.addAttribute("selectedPatient", patients.get(form.getPatientId()));
            model.addAttribute("chargeTypes", ChargeType.values());
            return "billing/form";
        }
        Invoice inv = billing.create(form);
        ra.addFlashAttribute("success", "Invoice " + inv.getInvoiceNumber() + " created.");
        return "redirect:/billing/" + inv.getId();
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST','PATIENT')")
    public String view(@PathVariable Long id, Model model) {
        model.addAttribute("invoice", billing.getAuthorized(id));
        model.addAttribute("itemForm", new InvoiceItemForm());
        model.addAttribute("paymentForm", new PaymentForm());
        model.addAttribute("chargeTypes", ChargeType.values());
        model.addAttribute("methods", PaymentMethod.values());
        model.addAttribute("taxPercent", settings.taxPercent());
        model.addAttribute("hospitalAddress", settings.hospitalAddress());
        model.addAttribute("hospitalPhone", settings.hospitalPhone());
        return "billing/view";
    }

    @PostMapping("/{id}/items")
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST')")
    public String addItem(@PathVariable Long id, @Valid @ModelAttribute("itemForm") InvoiceItemForm form, BindingResult br, RedirectAttributes ra) {
        if (br.hasErrors()) {
            ra.addFlashAttribute("error", "Enter a description and a valid price for the charge.");
            return "redirect:/billing/" + id;
        }
        billing.addItem(id, form);
        ra.addFlashAttribute("success", "Charge added.");
        return "redirect:/billing/" + id;
    }

    @PostMapping("/{id}/payments")
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST')")
    public String pay(@PathVariable Long id, @Valid @ModelAttribute("paymentForm") PaymentForm form, BindingResult br, RedirectAttributes ra) {
        if (br.hasErrors()) {
            ra.addFlashAttribute("error", "Enter a positive payment amount.");
            return "redirect:/billing/" + id;
        }
        Payment p = billing.recordPayment(id, form);
        ra.addFlashAttribute("success", "Payment of ₹" + p.getAmount() + " recorded.");
        return "redirect:/billing/" + id;
    }

    @PostMapping("/{id}/discount")
    @PreAuthorize("hasRole('ADMIN')")
    public String discount(@PathVariable Long id, @RequestParam BigDecimal discount, RedirectAttributes ra) {
        billing.setDiscount(id, discount);
        ra.addFlashAttribute("success", "Discount applied.");
        return "redirect:/billing/" + id;
    }

    @PostMapping("/{id}/void")
    @PreAuthorize("hasRole('ADMIN')")
    public String voidInvoice(@PathVariable Long id, RedirectAttributes ra) {
        billing.voidInvoice(id);
        ra.addFlashAttribute("success", "Invoice voided.");
        return "redirect:/billing/" + id;
    }

    @GetMapping("/receipts/{paymentId}")
    @PreAuthorize("hasAnyRole('ADMIN','RECEPTIONIST','PATIENT')")
    public String receipt(@PathVariable Long paymentId, Model model) {
        model.addAttribute("payment", billing.getPaymentAuthorized(paymentId));
        model.addAttribute("hospitalAddress", settings.hospitalAddress());
        model.addAttribute("hospitalPhone", settings.hospitalPhone());
        return "billing/receipt";
    }
}
