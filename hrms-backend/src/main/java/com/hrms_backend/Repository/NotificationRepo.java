package com.hrms_backend.Repository;

import com.hrms_backend.Entity.InAppNotification;
import com.hrms_backend.Entity.NotificationType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Optional;

public interface NotificationRepo extends JpaRepository<InAppNotification, Long> {

    String VISIBLE_TO_RECIPIENT = "n.recipient.id = :recipientId and (:approvalOnly = false or n.type in :approvalTypes)";

    @Query("select n from InAppNotification n where " + VISIBLE_TO_RECIPIENT
            + " and (:unreadOnly = false or n.readAt is null)")
    Page<InAppNotification> findInbox(Long recipientId, boolean approvalOnly, Collection<NotificationType> approvalTypes,
                                     boolean unreadOnly, Pageable pageable);

    @Query("select count(n) from InAppNotification n where " + VISIBLE_TO_RECIPIENT + " and n.readAt is null")
    long countUnread(Long recipientId, boolean approvalOnly, Collection<NotificationType> approvalTypes);

    @Query("select n from InAppNotification n where " + VISIBLE_TO_RECIPIENT + " and n.id = :id")
    Optional<InAppNotification> findVisible(Long recipientId, boolean approvalOnly,
                                           Collection<NotificationType> approvalTypes, Long id);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update InAppNotification n set n.readAt = :readAt where " + VISIBLE_TO_RECIPIENT
            + " and n.id = :id and n.readAt is null")
    int markRead(Long recipientId, boolean approvalOnly, Collection<NotificationType> approvalTypes, Long id,
                 LocalDateTime readAt);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update InAppNotification n set n.readAt = :readAt where " + VISIBLE_TO_RECIPIENT + " and n.readAt is null")
    int markAllRead(Long recipientId, boolean approvalOnly, Collection<NotificationType> approvalTypes,
                    LocalDateTime readAt);
}
