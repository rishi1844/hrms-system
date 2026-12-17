package com.hrms_backend.Service;

import com.hrms_backend.DTO.NotificationRes;
import com.hrms_backend.Entity.ApprovalStatus;
import com.hrms_backend.Entity.Holiday;
import com.hrms_backend.Entity.HolidayType;
import com.hrms_backend.Entity.InAppNotification;
import com.hrms_backend.Entity.NotificationType;
import com.hrms_backend.Entity.User;
import com.hrms_backend.Exception.BadRequestException;
import com.hrms_backend.Exception.ResourceNotFoundException;
import com.hrms_backend.Repository.HolidayRepo;
import com.hrms_backend.Repository.NotificationRepo;
import com.hrms_backend.Repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Set;

@Service
@Transactional(readOnly = true)
public class NotificationService {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Kolkata");
    private static final Set<NotificationType> APPROVAL_TYPES = Set.of(
            NotificationType.USER_APPROVED, NotificationType.USER_REJECTED);

    private final NotificationRepo notifications;
    private final UserRepository users;
    private final HolidayRepo holidays;

    public NotificationService(NotificationRepo notifications, UserRepository users, HolidayRepo holidays) {
        this.notifications = notifications;
        this.users = users;
        this.holidays = holidays;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void record(User recipient, NotificationType type, Long referenceId) {
        String eventKey = type.name() + ":" + referenceId;
        notifications.save(new InAppNotification(recipient, type, referenceId, eventKey, type.message(), now()));
    }

    public Page<NotificationRes> getInbox(String email, boolean unreadOnly, int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new BadRequestException("Page must be non-negative and size must be between 1 and 100");
        }
        User user = findRecipient(email);
        return notifications.findInbox(user.getId(), !user.hasApplicationApproval(), APPROVAL_TYPES, unreadOnly,
                        PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt", "id")))
                .map(this::toResponse);
    }

    public long countUnread(String email) {
        User user = findRecipient(email);
        return notifications.countUnread(user.getId(), !user.hasApplicationApproval(), APPROVAL_TYPES);
    }

    @Transactional
    public NotificationRes markRead(String email, Long id) {
        User user = findRecipient(email);
        Long recipientId = user.getId();
        boolean approvalOnly = !user.hasApplicationApproval();
        notifications.markRead(recipientId, approvalOnly, APPROVAL_TYPES, id, now());
        return notifications.findVisible(recipientId, approvalOnly, APPROVAL_TYPES, id)
                .map(this::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found"));
    }

    @Transactional
    public int markAllRead(String email) {
        User user = findRecipient(email);
        return notifications.markAllRead(user.getId(), !user.hasApplicationApproval(), APPROVAL_TYPES, now());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public int sendUpcomingHolidayReminders(LocalDate today) {
        LocalDateTime sentAt = now();
        int sent = 0;
        for (Holiday holiday : holidays.lockHolidaysForReminders(today, today.plusDays(3))) {
            String key = NotificationType.UPCOMING_HOLIDAY.name() + ":" + holiday.getId() + ":" + holiday.getHolidayDate();
            String message = holiday.getName() + " is on " + holiday.getHolidayDate()
                    + (holiday.getType() == HolidayType.OPTIONAL ? " (optional holiday)." : ".");
            for (Long userId : users.findHolidayReminderRecipients(holiday.getHolidayDate(), ApprovalStatus.APPROVED, key)) {
                notifications.save(new InAppNotification(users.getReferenceById(userId),
                        NotificationType.UPCOMING_HOLIDAY, holiday.getId(), key, message, sentAt));
                sent++;
            }
        }
        return sent;
    }

    private User findRecipient(String email) {
        return users.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Notification inbox not found"));
    }

    private NotificationRes toResponse(InAppNotification notification) {
        return new NotificationRes(notification.getId(), notification.getType(), notification.getType().title(),
                notification.getMessage(), notification.getReferenceId(), notification.getCreatedAt(),
                notification.getReadAt(), notification.getReadAt() != null);
    }

    private LocalDateTime now() {
        return LocalDateTime.now(BUSINESS_ZONE).truncatedTo(ChronoUnit.MICROS);
    }
}
