
package com.labresource.platform.repository;

import com.labresource.platform.entity.Booking;
import com.labresource.platform.entity.BookingStatus;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface BookingRepository extends JpaRepository<Booking, Long> {

    List<Booking> findByRecurringSeriesIdOrderByStartTimeAsc(
            String recurringSeriesId
    );

    // Fetch bookings belonging to a particular user
    @Query("""
        SELECT b
        FROM Booking b
        JOIN FETCH b.user
        JOIN FETCH b.equipment
        WHERE b.user.id = :userId
        ORDER BY b.createdAt DESC
        """)
    List<Booking> findByUser_Id(@Param("userId") Long userId);

    // Fetch all bookings with user and equipment details
    @Query("""
        SELECT b
        FROM Booking b
        JOIN FETCH b.user
        JOIN FETCH b.equipment
        ORDER BY b.createdAt DESC
        """)
    List<Booking> findAllWithDetails();

    // Fetch bookings for a particular equipment
    @Query("""
        SELECT b
        FROM Booking b
        JOIN FETCH b.user
        JOIN FETCH b.equipment
        WHERE b.equipment.id = :equipmentId
        ORDER BY b.createdAt DESC
        """)
    List<Booking> findByEquipment_Id(
            @Param("equipmentId") Long equipmentId
    );

    // Check whether the requested time overlaps another booking
    @Query("""
        SELECT COUNT(b) > 0
        FROM Booking b
        WHERE b.equipment.id = :equipmentId
          AND b.status IN :statuses
          AND b.startTime < :endTime
          AND b.endTime > :startTime
        """)
    boolean existsOverlappingBooking(
            @Param("equipmentId") Long equipmentId,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime,
            @Param("statuses") List<BookingStatus> statuses
    );

    // Find a booking only when it belongs to the specified user
    @Query("""
        SELECT b
        FROM Booking b
        JOIN FETCH b.user
        JOIN FETCH b.equipment
        WHERE b.id = :bookingId
          AND b.user.id = :userId
        """)
    Optional<Booking> findByIdAndUserId(
            @Param("bookingId") Long bookingId,
            @Param("userId") Long userId
    );

    // Find bookings whose start time has passed
    List<Booking> findByStatusAndStartTimeBefore(
            BookingStatus status,
            LocalDateTime startTime
    );

    // Find approved bookings whose end time has passed
    List<Booking> findByStatusAndEndTimeBefore(
            BookingStatus status,
            LocalDateTime endTime
    );

    // Find currently active bookings
    @Query("""
        SELECT b
        FROM Booking b
        JOIN FETCH b.equipment
        JOIN FETCH b.user
        WHERE b.status = :status
        """)
    List<Booking> findBookingsByStatusWithDetails(
            @Param("status") BookingStatus status
    );

    // Find the next approved booking for an equipment
    @Query("""
        SELECT b
        FROM Booking b
        WHERE b.equipment.id = :equipmentId
          AND b.status = :status
          AND b.startTime > :currentTime
        ORDER BY b.startTime ASC
        """)
    List<Booking> findUpcomingBookings(
            @Param("equipmentId") Long equipmentId,
            @Param("status") BookingStatus status,
            @Param("currentTime") LocalDateTime currentTime
    );

    // Count bookings for each equipment within a date range
    @Query("""
        SELECT b.equipment.id, COUNT(b)
        FROM Booking b
        WHERE b.startTime < :endTime
          AND b.endTime > :startTime
          AND b.status IN :statuses
        GROUP BY b.equipment.id
        ORDER BY COUNT(b) DESC
        """)
    List<Object[]> countBookingsByEquipment(
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime,
            @Param("statuses") List<BookingStatus> statuses
    );

    // Find bookings that overlap a requested time slot
    @Query("""
        SELECT b
        FROM Booking b
        WHERE b.equipment.id = :equipmentId
          AND b.status IN :statuses
          AND b.startTime < :endTime
          AND b.endTime > :startTime
        ORDER BY b.startTime ASC
        """)
    List<Booking> findOverlappingBookings(
            @Param("equipmentId") Long equipmentId,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime,
            @Param("statuses") List<BookingStatus> statuses
    );

    // Fetch all valid bookings overlapping a date range for multiple equipment
    @Query("""
        SELECT b
        FROM Booking b
        JOIN FETCH b.equipment
        WHERE b.equipment.id IN :equipmentIds
          AND b.status IN :statuses
          AND b.startTime < :endTime
          AND b.endTime > :startTime
        ORDER BY b.startTime ASC
        """)
    List<Booking> findOverlappingBookingsForEquipment(
            @Param("equipmentIds") List<Long> equipmentIds,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime,
            @Param("statuses") List<BookingStatus> statuses
    );

    // Find external sharing bookings for one partner institution
    // within a specified week/date range
    @Query("""
        SELECT b
        FROM Booking b
        JOIN FETCH b.user u
        JOIN FETCH b.equipment
        WHERE b.equipment.id = :equipmentId
          AND b.sharing.id = :sharingId
          AND u.institution.id = :partnerInstitutionId
          AND b.status IN :statuses
          AND b.startTime < :endTime
          AND b.endTime > :startTime
        ORDER BY b.startTime ASC
        """)
    List<Booking> findPartnerSharingBookingsInRange(
            @Param("equipmentId") Long equipmentId,
            @Param("sharingId") Long sharingId,
            @Param("partnerInstitutionId") Long partnerInstitutionId,
            @Param("startTime") LocalDateTime startTime,
            @Param("endTime") LocalDateTime endTime,
            @Param("statuses") List<BookingStatus> statuses
    );
    // Find approved bookings starting within a specific UTC window (for upcoming reminders)
    @Query("""
        SELECT b
        FROM Booking b
        JOIN FETCH b.user
        JOIN FETCH b.equipment
        WHERE b.status = :status
          AND b.startTime > :windowStart
          AND b.startTime <= :windowEnd
        ORDER BY b.startTime ASC
        """)
    List<Booking> findApprovedBookingsStartingBetween(
            @Param("status") BookingStatus status,
            @Param("windowStart") LocalDateTime windowStart,
            @Param("windowEnd") LocalDateTime windowEnd
    );

    @Query("""
        SELECT b
        FROM Booking b
        JOIN FETCH b.equipment e
        JOIN FETCH e.department d
        LEFT JOIN FETCH e.category
        JOIN FETCH b.user u
        WHERE u.id = :userId
          AND (
              b.status = com.labresource.platform.entity.BookingStatus.IN_USE
              OR (b.status IN :upcomingStatuses AND b.endTime >= :nowUtc)
          )
        ORDER BY b.startTime ASC, b.id ASC
    """)
    List<Booking> findNextActiveOrUpcomingBookingsForUser(
            @Param("userId") Long userId,
            @Param("upcomingStatuses") Collection<BookingStatus> upcomingStatuses,
            @Param("nowUtc") LocalDateTime nowUtc,
            Pageable pageable
    );

    @Query("""
        SELECT b.status, COUNT(b)
        FROM Booking b
        WHERE b.user.id = :userId
          AND b.startTime >= :startUtc
          AND b.startTime < :endUtc
        GROUP BY b.status
    """)
    List<Object[]> countUserBookingsGroupedByStatusInWindow(
            @Param("userId") Long userId,
            @Param("startUtc") LocalDateTime startUtc,
            @Param("endUtc") LocalDateTime endUtc
    );

    @Query("""
        SELECT DISTINCT b.equipment.id
        FROM Booking b
        WHERE b.user.id = :userId
    """)
    List<Long> findDistinctEquipmentIdsBookedByUser(@Param("userId") Long userId);

    @Query("""
        SELECT b.equipment.category.id, b.equipment.category.name, COUNT(b)
        FROM Booking b
        WHERE b.user.id = :userId
          AND b.startTime >= :sinceUtc
          AND b.status NOT IN :excludedStatuses
        GROUP BY b.equipment.category.id, b.equipment.category.name
        ORDER BY COUNT(b) DESC, b.equipment.category.id ASC
    """)
    List<Object[]> countUserCategoryBookingsSince(
            @Param("userId") Long userId,
            @Param("sinceUtc") LocalDateTime sinceUtc,
            @Param("excludedStatuses") Collection<BookingStatus> excludedStatuses
    );

    @Query("""
        SELECT b.equipment.id, COUNT(b)
        FROM Booking b
        WHERE b.equipment.department.institution.id = :institutionId
          AND b.startTime >= :sinceUtc
          AND b.status NOT IN :excludedStatuses
        GROUP BY b.equipment.id
        ORDER BY COUNT(b) DESC, b.equipment.id ASC
    """)
    List<Object[]> countBookingsByEquipmentForInstitutionSince(
            @Param("institutionId") Long institutionId,
            @Param("sinceUtc") LocalDateTime sinceUtc,
            @Param("excludedStatuses") Collection<BookingStatus> excludedStatuses
    );

    @Query("""
        SELECT b.status, COUNT(b)
        FROM Booking b
        WHERE b.equipment.id IN :equipmentIds
          AND b.startTime < :endUtc
          AND b.endTime > :startUtc
        GROUP BY b.status
    """)
    List<Object[]> countBookingsGroupedByStatusForEquipmentIdsInWindow(
            @Param("equipmentIds") Collection<Long> equipmentIds,
            @Param("startUtc") LocalDateTime startUtc,
            @Param("endUtc") LocalDateTime endUtc
    );

    @Query("""
        SELECT DISTINCT b.equipment.id
        FROM Booking b
        WHERE b.equipment.id IN :equipmentIds
          AND b.startTime < :endUtc
          AND b.endTime > :startUtc
          AND b.status NOT IN :excludedStatuses
    """)
    List<Long> findDistinctBookedEquipmentIdsInWindow(
            @Param("equipmentIds") Collection<Long> equipmentIds,
            @Param("startUtc") LocalDateTime startUtc,
            @Param("endUtc") LocalDateTime endUtc,
            @Param("excludedStatuses") Collection<BookingStatus> excludedStatuses
    );

    @Query("""
        SELECT b.equipment.id, COUNT(b)
        FROM Booking b
        WHERE b.equipment.id IN :equipmentIds
          AND b.startTime < :endUtc
          AND b.endTime > :startUtc
          AND b.status IN :statuses
        GROUP BY b.equipment.id
        ORDER BY COUNT(b) DESC
    """)
    List<Object[]> countBookingsByEquipmentIdsInWindow(
            @Param("equipmentIds") Collection<Long> equipmentIds,
            @Param("startUtc") LocalDateTime startUtc,
            @Param("endUtc") LocalDateTime endUtc,
            @Param("statuses") Collection<BookingStatus> statuses
    );

    @Query("""
        SELECT b
        FROM Booking b
        JOIN FETCH b.equipment e
        JOIN FETCH e.department
        JOIN FETCH b.user u
        WHERE e.id IN :equipmentIds
          AND b.status = com.labresource.platform.entity.BookingStatus.PENDING
        ORDER BY b.startTime ASC, b.createdAt ASC
    """)
    List<Booking> findPendingBookingsForEquipmentIds(@Param("equipmentIds") Collection<Long> equipmentIds);

    @Query("""
        SELECT b.status, COUNT(b)
        FROM Booking b
        WHERE b.equipment.department.institution.id = :institutionId
        GROUP BY b.status
    """)
    List<Object[]> countBookingsGroupedByStatusForInstitution(@Param("institutionId") Long institutionId);
}
