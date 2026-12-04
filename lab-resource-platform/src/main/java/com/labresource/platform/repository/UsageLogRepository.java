
package com.labresource.platform.repository;

import com.labresource.platform.entity.UsageLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface UsageLogRepository extends JpaRepository<UsageLog, Long> {

    Optional<UsageLog> findTopByBookingIdAndActualEndTimeIsNullOrderByActualStartTimeDesc(
            Long bookingId
    );

    List<UsageLog> findByActualStartTimeBetween(
            LocalDateTime startTime,
            LocalDateTime endTime
    );

    List<UsageLog> findByActualStartTimeBetweenAndActualEndTimeIsNotNull(
            LocalDateTime startTime,
            LocalDateTime endTime
    );

    List<UsageLog> findByActualEndTimeIsNotNullOrderByActualEndTimeDesc();

    List<UsageLog> findByEquipmentIdAndActualStartTimeBetweenAndActualEndTimeIsNotNull(
            Long equipmentId,
            LocalDateTime startTime,
            LocalDateTime endTime
    );

    List<UsageLog> findByBookingId(Long bookingId);

    @Query("""
            SELECT u FROM UsageLog u
            WHERE u.actualStartTime < :endTime
            AND (u.actualEndTime IS NULL OR u.actualEndTime > :startTime)
            """)
    List<UsageLog> findOverlappingUsageLogs(
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime
    );

    @Query("""
            SELECT u FROM UsageLog u
            WHERE u.user.id = :userId
              AND u.actualStartTime IS NOT NULL
              AND u.actualStartTime < :endUtc
              AND (u.actualEndTime IS NULL OR u.actualEndTime > :startUtc)
            """)
    List<UsageLog> findByUserOverlappingWindow(
            @Param("userId") Long userId,
            @Param("startUtc") LocalDateTime startUtc,
            @Param("endUtc") LocalDateTime endUtc
    );

    @Query("""
            SELECT u FROM UsageLog u
            JOIN FETCH u.equipment e
            JOIN FETCH e.department ed
            JOIN FETCH u.user usr
            JOIN FETCH usr.department ud
            JOIN FETCH u.booking b
            WHERE ed.institution.id = :institutionId
              AND usr.institution.id = :institutionId
              AND ud.id <> ed.id
              AND b.sharing IS NULL
              AND u.actualStartTime IS NOT NULL
              AND u.actualStartTime < :endUtc
              AND (u.actualEndTime IS NULL OR u.actualEndTime > :startUtc)
            """)
    List<UsageLog> findCrossDepartmentInternalUsageLogs(
            @Param("institutionId") Long institutionId,
            @Param("startUtc") LocalDateTime startUtc,
            @Param("endUtc") LocalDateTime endUtc
    );
}
