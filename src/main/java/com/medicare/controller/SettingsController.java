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
@PreAuthorize("hasRole('ADMIN')")
public class SettingsController {
    private final SettingService settings;
    private final AuditService audit;

    public SettingsController(SettingService settings, AuditService audit) {
        this.settings = settings;
        this.audit = audit;
    }

    @GetMapping("/settings")
    public String view(Model model) {
        model.addAttribute("form", settings.current());
        return "settings/settings";
    }

    @PostMapping("/settings")
    public String save(@Valid @ModelAttribute("form") SettingsForm form, BindingResult br, RedirectAttributes ra) {
        if (br.hasErrors()) return "settings/settings";
        settings.save(form);
        audit.log("SETTINGS_UPDATED", "Setting", null, "Hospital settings changed");
        ra.addFlashAttribute("success", "Settings saved.");
        return "redirect:/settings";
    }

    @GetMapping("/audit")
    public String auditLog(@RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("page", audit.page(PageRequest.of(Math.max(page, 0), 20)));
        return "audit/list";
    }
}
