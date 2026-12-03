package com.medicare.config;

import com.medicare.entity.Notification;
import com.medicare.entity.User;
import com.medicare.repository.NotificationRepository;
import com.medicare.service.CurrentUserService;
import com.medicare.service.SettingService;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import java.util.List;

/** Adds data needed by the shared header (hospital name, user, notifications) to every page. */
@ControllerAdvice(basePackages = "com.medicare.controller")
public class GlobalModelAdvice {
    private final CurrentUserService currentUser;
    private final NotificationRepository notifications;
    private final SettingService settings;

    public GlobalModelAdvice(CurrentUserService currentUser, NotificationRepository notifications, SettingService settings) {
        this.currentUser = currentUser;
        this.notifications = notifications;
        this.settings = settings;
    }

    @ModelAttribute
    public void addCommon(Model model) {
        model.addAttribute("hospitalName", settings.hospitalName());
        User user = currentUser.getUserOrNull();
        if (user != null) {
            model.addAttribute("me", user);
            model.addAttribute("unreadCount", notifications.countByRecipientIdAndReadFalse(user.getId()));
            List<Notification> recent = notifications.findTop6ByRecipientIdOrderByCreatedAtDesc(user.getId());
            model.addAttribute("recentNotifications", recent);
        }
    }
}
