package com.medicare.service;

import com.medicare.entity.Appointment;
import com.medicare.enums.AppointmentStatus;
import com.medicare.enums.NotificationType;
import com.medicare.repository.AppointmentRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** Background jobs: appointment reminders and inventory alerts. */
@Component
public class ScheduledTasks {
    private final AppointmentRepository appointments;
    private final NotificationService notifications;

    public ScheduledTasks(AppointmentRepository appointments, NotificationService notifications) {
        this.appointments = appointments;
        this.notifications = notifications;
    }

    /** Every 30 minutes: remind patients about confirmed appointments in the next 24 hours. */
    @Scheduled(fixedDelay = 30 * 60 * 1000L, initialDelay = 20 * 1000L)
    @Transactional
    public void sendAppointmentReminders() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime limit = now.plusHours(24);
        for (Appointment a : appointments.findByAppointmentDateBetweenAndStatusAndReminderSentFalse(
                LocalDate.now(), LocalDate.now().plusDays(1), AppointmentStatus.CONFIRMED)) {
            LocalDateTime start = a.getStartDateTime();
            if (start.isAfter(now) && start.isBefore(limit)) {
                notifications.notifyPatient(a.getPatient(), "Appointment reminder",
                        "Reminder: " + a.getDoctor().getName() + " on " + AppointmentService.when(a) + ".",
                        NotificationType.APPOINTMENT, "/portal/appointments");
                a.setReminderSent(true);
            }
        }
    }

    /** Every 6 hours: low-stock and expiry alerts for pharmacy administration. */
    @Scheduled(fixedDelay = 6 * 60 * 60 * 1000L, initialDelay = 40 * 1000L)
    @Transactional
    public void inventoryAlerts() {
        notifications.checkInventoryAlerts();
    }
}
