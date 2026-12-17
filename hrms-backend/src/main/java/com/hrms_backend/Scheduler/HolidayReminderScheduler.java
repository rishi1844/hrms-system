package com.hrms_backend.Scheduler;

import com.hrms_backend.Service.NotificationService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.ZoneId;

@Component
@Slf4j
public class HolidayReminderScheduler {

    private final NotificationService notifications;

    public HolidayReminderScheduler(NotificationService notifications) {
        this.notifications = notifications;
    }

    @Scheduled(cron = "${hrms.notifications.holiday-reminder-cron:0 0 9 * * *}", zone = "Asia/Kolkata")
    public void sendHolidayReminders() {
        int sent = notifications.sendUpcomingHolidayReminders(LocalDate.now(ZoneId.of("Asia/Kolkata")));
        if (sent > 0) {
            log.info("Created {} in-app holiday reminders", sent);
        }
    }
}
