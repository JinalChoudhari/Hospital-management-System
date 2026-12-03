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
@RequestMapping("/profile")
public class ProfileController {
    private final ProfileService profile;
    private final CurrentUserService currentUser;

    public ProfileController(ProfileService profile, CurrentUserService currentUser) {
        this.profile = profile;
        this.currentUser = currentUser;
    }

    @GetMapping
    public String view(Model model) {
        model.addAttribute("form", profile.current());
        return "profile/profile";
    }

    @PostMapping
    public String update(@Valid @ModelAttribute("form") ProfileForm form, BindingResult br, RedirectAttributes ra) {
        if (br.hasErrors()) return "profile/profile";
        profile.update(form);
        ra.addFlashAttribute("success", "Profile updated.");
        return "redirect:/profile";
    }

    @GetMapping("/password")
    public String passwordForm(Model model) {
        model.addAttribute("form", new PasswordForm());
        return "profile/password";
    }

    @PostMapping("/password")
    public String changePassword(@Valid @ModelAttribute("form") PasswordForm form, BindingResult br, RedirectAttributes ra) {
        if (br.hasErrors()) return "profile/password";
        profile.changePassword(form);
        ra.addFlashAttribute("success", "Password changed.");
        return "redirect:/profile";
    }
}
