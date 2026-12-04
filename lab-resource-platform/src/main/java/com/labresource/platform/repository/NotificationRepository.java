package com.labresource.platform.repository;

import com.labresource.platform.entity.Notification;
import com.labresource.platform.entity.NotificationType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    @Query("""
        SELECT n
        FROM Notification n
        WHERE n.recipient.id = :recipientId
          AND (:unreadOnly = false OR n.readStatus = false)
          AND (:notificationType IS NULL OR n.notificationType = :notificationType)
        ORDER BY n.createdAt DESC, n.id DESC
        """)
    Page<Notification> findUserNotifications(
            @Param("recipientId") Long recipientId,
            @Param("unreadOnly") boolean unreadOnly,
            @Param("notificationType") NotificationType notificationType,
            Pageable pageable
    );

    long countByRecipient_IdAndReadStatusFalse(Long recipientId);

    Optional<Notification> findByIdAndRecipient_Id(Long id, Long recipientId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
        UPDATE Notification n
        SET n.readStatus = true, n.readAt = :readAt
        WHERE n.recipient.id = :recipientId
          AND n.readStatus = false
        """)
    int markAllAsRead(
            @Param("recipientId") Long recipientId,
            @Param("readAt") LocalDateTime readAt
    );

    boolean existsByEventKey(String eventKey);

    boolean existsByRecipient_IdAndNotificationTypeAndReferenceTypeAndReferenceIdAndCreatedAtGreaterThanEqual(
            Long recipientId,
            NotificationType notificationType,
            String referenceType,
            Long referenceId,
            LocalDateTime cutoff
    );

    @Query("""
        SELECT n
        FROM Notification n
        WHERE n.createdAt <= :cutoff
          AND NOT EXISTS (
              SELECT d.id
              FROM NotificationDelivery d
              WHERE d.notification.id = n.id
          )
        ORDER BY n.createdAt ASC, n.id ASC
        """)
    List<Notification> findNotificationsWithoutDeliveriesOlderThan(@Param("cutoff") LocalDateTime cutoff);
}
