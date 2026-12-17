package com.hrms_backend.DTO;

import com.hrms_backend.Entity.NotificationType;

import java.time.LocalDateTime;

public record NotificationRes(Long id, NotificationType type, String title, String message, Long referenceId,
                              LocalDateTime createdAt, LocalDateTime readAt, boolean read) {
}
