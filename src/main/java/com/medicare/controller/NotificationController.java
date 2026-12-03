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
@RequestMapping("/notifications")
public class NotificationController {
    private final NotificationService notifications;
    private final CurrentUserService currentUser;

    public NotificationController(NotificationService notifications, CurrentUserService currentUser) {
        this.notifications = notifications;
        this.currentUser = currentUser;
    }

    @GetMapping
    public String list(@RequestParam(defaultValue = "all") String filter, @RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("page", notifications.page(currentUser.getUser(), filter.equals("unread"), PageRequest.of(Math.max(page, 0), 15)));
        model.addAttribute("filter", filter);
        return "notifications/list";
    }

    /** Marks the notification as read and jumps to the related page. */
    @GetMapping("/{id}/open")
    public String open(@PathVariable Long id, @RequestParam(required = false) String to) {
        User u = currentUser.getUser();
        notifications.markRead(id, u);
        if (to != null && to.startsWith("/") && !to.startsWith("//")) return "redirect:" + to;
        return "redirect:/notifications";
    }

    @PostMapping("/{id}/read")
    public String read(@PathVariable Long id, HttpServletRequest req) {
        notifications.markRead(id, currentUser.getUser());
        return AppointmentController.back(req, "/notifications");
    }

    @PostMapping("/read-all")
    public String readAll(RedirectAttributes ra) {
        int n = notifications.markAllRead(currentUser.getUser());
        ra.addFlashAttribute("success", n + " notification(s) marked as read.");
        return "redirect:/notifications";
    }
}
