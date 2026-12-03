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
public class DashboardController {
    private final DashboardService dashboard;
    private final CurrentUserService currentUser;

    public DashboardController(DashboardService dashboard, CurrentUserService currentUser) {
        this.dashboard = dashboard;
        this.currentUser = currentUser;
    }

    /** Sends every role to its own dashboard. */
    @GetMapping("/dashboard")
    public String dashboard(@RequestParam(defaultValue = "7") int days, Model model) {
        User u = currentUser.getUser();
        int hour = LocalTime.now().getHour();
        model.addAttribute("greeting", hour < 12 ? "Good morning" : hour < 17 ? "Good afternoon" : "Good evening");
        model.addAttribute("today", LocalDate.now());
        switch (u.getRole()) {
            case ADMIN -> { model.addAllAttributes(dashboard.admin(days)); return "dashboard/admin"; }
            case DOCTOR -> { model.addAllAttributes(dashboard.doctor()); return "dashboard/doctor"; }
            case RECEPTIONIST -> { model.addAllAttributes(dashboard.receptionist()); return "dashboard/receptionist"; }
            default -> { model.addAllAttributes(dashboard.patient()); return "dashboard/patient"; }
        }
    }
}
