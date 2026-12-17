package com.hrms_backend.Controller;

import com.hrms_backend.DTO.NotificationRes;
import com.hrms_backend.Service.NotificationService;
import org.springframework.data.web.PagedModel;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;

@RestController
@RequestMapping("/notifications/me")
public class NotificationController {

    private final NotificationService notifications;

    public NotificationController(NotificationService notifications) {
        this.notifications = notifications;
    }

    @GetMapping
    public PagedModel<NotificationRes> inbox(Principal principal, @RequestParam(defaultValue = "0") int page,
                                             @RequestParam(defaultValue = "20") int size) {
        return new PagedModel<>(notifications.getInbox(principal.getName(), false, page, size));
    }

    @GetMapping("/unread")
    public PagedModel<NotificationRes> unread(Principal principal, @RequestParam(defaultValue = "0") int page,
                                              @RequestParam(defaultValue = "20") int size) {
        return new PagedModel<>(notifications.getInbox(principal.getName(), true, page, size));
    }

    @GetMapping("/unread-count")
    public UnreadCount unreadCount(Principal principal) {
        return new UnreadCount(notifications.countUnread(principal.getName()));
    }

    @PatchMapping("/{id}/read")
    public NotificationRes markRead(Principal principal, @PathVariable Long id) {
        return notifications.markRead(principal.getName(), id);
    }

    @PatchMapping("/read-all")
    public MarkedCount markAllRead(Principal principal) {
        return new MarkedCount(notifications.markAllRead(principal.getName()));
    }

    public record UnreadCount(long unreadCount) {
    }

    public record MarkedCount(int markedCount) {
    }
}
