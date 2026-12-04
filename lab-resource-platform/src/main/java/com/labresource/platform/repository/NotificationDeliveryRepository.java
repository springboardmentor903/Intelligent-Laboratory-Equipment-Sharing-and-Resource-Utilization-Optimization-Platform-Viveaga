package com.labresource.platform.repository;

import com.labresource.platform.entity.DeliveryStatus;
import com.labresource.platform.entity.NotificationChannel;
import com.labresource.platform.entity.NotificationDelivery;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface NotificationDeliveryRepository extends JpaRepository<NotificationDelivery, Long> {

    boolean existsByNotification_IdAndChannel(Long notificationId, NotificationChannel channel);

    List<NotificationDelivery> findByNotification_Id(Long notificationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT d
        FROM NotificationDelivery d
        JOIN FETCH d.notification n
        JOIN FETCH n.recipient r
        WHERE n.id = :notificationId
          AND d.channel = :channel
        """)
    Optional<NotificationDelivery> findByNotificationIdAndChannelForUpdate(
            @Param("notificationId") Long notificationId,
            @Param("channel") NotificationChannel channel
    );

    @Query("""
        SELECT d.id
        FROM NotificationDelivery d
        WHERE d.status = com.labresource.platform.entity.DeliveryStatus.FAILED
          AND d.attemptCount < :maxAttempts
        ORDER BY d.updatedAt ASC, d.id ASC
        """)
    List<Long> findFailedDeliveryIdsForRetry(@Param("maxAttempts") int maxAttempts);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT d
        FROM NotificationDelivery d
        JOIN FETCH d.notification n
        JOIN FETCH n.recipient r
        WHERE d.id = :id
        """)
    Optional<NotificationDelivery> findByIdForUpdate(@Param("id") Long id);

    @Query("""
        SELECT d
        FROM NotificationDelivery d
        JOIN FETCH d.notification n
        JOIN FETCH n.recipient r
        WHERE r.institution.id = :institutionId
          AND d.status = :status
          AND d.updatedAt >= :sinceUtc
        ORDER BY d.updatedAt DESC, d.id DESC
    """)
    List<NotificationDelivery> findFailedDeliveriesForInstitutionSince(
            @Param("institutionId") Long institutionId,
            @Param("status") DeliveryStatus status,
            @Param("sinceUtc") LocalDateTime sinceUtc
    );
}
