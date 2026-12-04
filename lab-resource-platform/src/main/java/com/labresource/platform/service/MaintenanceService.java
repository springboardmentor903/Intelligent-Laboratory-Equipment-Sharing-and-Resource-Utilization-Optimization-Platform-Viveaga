
package com.labresource.platform.service;

import com.labresource.platform.dto.MaintenanceDTO;
import com.labresource.platform.dto.MaintenanceRequestDTO;
import com.labresource.platform.entity.BookingStatus;
import com.labresource.platform.entity.Equipment;
import com.labresource.platform.entity.EquipmentStatus;
import com.labresource.platform.entity.MaintenanceRecord;
import com.labresource.platform.entity.MaintenanceStatus;
import com.labresource.platform.entity.MaintenanceType;
import com.labresource.platform.repository.BookingRepository;
import com.labresource.platform.repository.EquipmentRepository;
import com.labresource.platform.repository.MaintenanceRecordRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

@Service
@Transactional
public class MaintenanceService {

    private final MaintenanceRecordRepository maintenanceRepository;
    private final EquipmentRepository equipmentRepository;
    private final BookingRepository bookingRepository;

    public MaintenanceService(
            MaintenanceRecordRepository maintenanceRepository,
            EquipmentRepository equipmentRepository,
            BookingRepository bookingRepository) {

        this.maintenanceRepository = maintenanceRepository;
        this.equipmentRepository = equipmentRepository;
        this.bookingRepository = bookingRepository;
    }

    // =====================================================
    // 1. SCHEDULE MAINTENANCE
    // =====================================================

    public MaintenanceDTO scheduleMaintenance(
            MaintenanceRequestDTO request) {

        if (request.getEquipmentId() == null) {
            throw new IllegalArgumentException(
                    "Equipment ID is required");
        }

        if (request.getMaintenanceType() == null) {
            throw new IllegalArgumentException(
                    "Maintenance type is required");
        }

        if (request.getTitle() == null
                || request.getTitle().isBlank()) {
            throw new IllegalArgumentException(
                    "Maintenance title is required");
        }

        if (request.getScheduledDate() == null) {
            throw new IllegalArgumentException(
                    "Scheduled date is required");
        }

        if (request.getScheduledDate().isBefore(LocalDateTime.now())) {
            throw new IllegalArgumentException(
                    "Scheduled date cannot be in the past");
        }

        // Validate expected duration
        BigDecimal expectedDuration =
                request.getExpectedDurationHours();

        if (expectedDuration == null
                || expectedDuration.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException(
                    "Expected maintenance duration must be greater than zero");
        }

        // Convert hours to seconds
        long durationSeconds;

        try {
            durationSeconds = expectedDuration
                    .multiply(BigDecimal.valueOf(3600))
                    .longValueExact();
        } catch (ArithmeticException e) {
            throw new IllegalArgumentException(
                    "Maintenance duration must be in valid hour increments");
        }

        if (durationSeconds <= 0) {
            throw new IllegalArgumentException(
                    "Maintenance duration is too small");
        }

        LocalDateTime maintenanceStart =
                request.getScheduledDate();

        LocalDateTime maintenanceEnd =
                maintenanceStart.plusSeconds(durationSeconds);

        Equipment equipment = equipmentRepository
                .findById(request.getEquipmentId())
                .orElseThrow(() ->
                        new RuntimeException("Equipment not found"));

        if (equipment.getStatus() == EquipmentStatus.OUT_OF_SERVICE
                || equipment.getStatus() == EquipmentStatus.RETIRED) {

            throw new IllegalStateException(
                    "Maintenance cannot be scheduled for "
                            + "out-of-service or retired equipment");
        }

        // =====================================================
        // CHECK 1: BOOKING CONFLICTS
        // =====================================================

        boolean bookingConflict =
                bookingRepository.existsOverlappingBooking(
                        equipment.getId(),
                        maintenanceStart,
                        maintenanceEnd,
                        List.of(
                                BookingStatus.APPROVED,
                                BookingStatus.IN_USE
                        )
                );

        if (bookingConflict) {
            throw new IllegalStateException(
                    "Maintenance scheduling failed: equipment has "
                            + "an overlapping booking during the "
                            + "maintenance period");
        }

        // =====================================================
        // CHECK 2: MAINTENANCE CONFLICTS (NEW)
        // =====================================================

        List<MaintenanceRecord> existingMaintenances =
                maintenanceRepository.findByEquipmentIdAndStatusIn(
                        equipment.getId(),
                        List.of(
                                MaintenanceStatus.SCHEDULED,
                                MaintenanceStatus.IN_PROGRESS
                        )
                );

        for (MaintenanceRecord existing : existingMaintenances) {

            LocalDateTime existingStart =
                    existing.getScheduledDate();

            // Use actual start time for in-progress maintenance
            if (existing.getStatus() == MaintenanceStatus.IN_PROGRESS
                    && existing.getStartedAt() != null) {

                existingStart = existing.getStartedAt();
            }

            BigDecimal existingDuration =
                    existing.getExpectedDurationHours();

            // Compatibility with old records without duration
            long existingDurationSeconds = 1;

            if (existingDuration != null
                    && existingDuration.compareTo(BigDecimal.ZERO) > 0) {

                existingDurationSeconds = existingDuration
                        .multiply(BigDecimal.valueOf(3600))
                        .longValueExact();
            }

            LocalDateTime existingEnd =
                    existingStart.plusSeconds(existingDurationSeconds);

            // Check time overlap
            boolean maintenanceOverlap =
                    maintenanceStart.isBefore(existingEnd)
                            && maintenanceEnd.isAfter(existingStart);

            if (maintenanceOverlap) {
                throw new IllegalStateException(
                        "Maintenance scheduling failed: another maintenance "
                                + "task overlaps this period");
            }
        }

        // =====================================================
        // VALIDATE MAINTENANCE COST
        // =====================================================

        BigDecimal cost = request.getMaintenanceCost() == null
                ? BigDecimal.ZERO
                : request.getMaintenanceCost();

        if (cost.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException(
                    "Maintenance cost cannot be negative");
        }

        // =====================================================
        // CREATE MAINTENANCE RECORD
        // =====================================================

        MaintenanceRecord record = new MaintenanceRecord();

        record.setEquipment(equipment);
        record.setMaintenanceType(request.getMaintenanceType());
        record.setStatus(MaintenanceStatus.SCHEDULED);
        record.setTitle(request.getTitle().trim());
        record.setDescription(request.getDescription());
        record.setTechnicianName(request.getTechnicianName());
        record.setScheduledDate(maintenanceStart);
        record.setExpectedDurationHours(expectedDuration);
        record.setMaintenanceCost(cost);
        record.setDowntimeHours(BigDecimal.ZERO);

        MaintenanceRecord saved =
                maintenanceRepository.save(record);

        return convertToDTO(saved);
    }

    // =====================================================
    // 2. GET ALL MAINTENANCE
    // =====================================================

    @Transactional(readOnly = true)
    public List<MaintenanceDTO> getAllMaintenance() {

        return maintenanceRepository.findAll()
                .stream()
                .map(this::convertToDTO)
                .toList();
    }

    // =====================================================
    // 3. GET MAINTENANCE BY ID
    // =====================================================

    @Transactional(readOnly = true)
    public MaintenanceDTO getMaintenanceById(Long id) {

        MaintenanceRecord record = maintenanceRepository
                .findById(id)
                .orElseThrow(() ->
                        new RuntimeException(
                                "Maintenance record not found"));

        return convertToDTO(record);
    }

    // =====================================================
    // 4. GET MAINTENANCE BY EQUIPMENT
    // =====================================================

    @Transactional(readOnly = true)
    public List<MaintenanceDTO> getMaintenanceByEquipment(
            Long equipmentId) {

        if (!equipmentRepository.existsById(equipmentId)) {
            throw new RuntimeException("Equipment not found");
        }

        return maintenanceRepository
                .findByEquipmentIdOrderByScheduledDateDesc(equipmentId)
                .stream()
                .map(this::convertToDTO)
                .toList();
    }

    // =====================================================
    // 5. GET MAINTENANCE BY STATUS
    // =====================================================

    @Transactional(readOnly = true)
    public List<MaintenanceDTO> getMaintenanceByStatus(
            MaintenanceStatus status) {

        return maintenanceRepository.findByStatus(status)
                .stream()
                .map(this::convertToDTO)
                .toList();
    }

    // =====================================================
    // 6. GET MAINTENANCE BY TYPE
    // =====================================================

    @Transactional(readOnly = true)
    public List<MaintenanceDTO> getMaintenanceByType(
            MaintenanceType type) {

        return maintenanceRepository.findByMaintenanceType(type)
                .stream()
                .map(this::convertToDTO)
                .toList();
    }

    // =====================================================
    // 7. GET UPCOMING MAINTENANCE
    // =====================================================

    @Transactional(readOnly = true)
    public List<MaintenanceDTO> getUpcomingMaintenance() {

        return maintenanceRepository
                .findByStatusAndScheduledDateAfterOrderByScheduledDateAsc(
                        MaintenanceStatus.SCHEDULED,
                        LocalDateTime.now())
                .stream()
                .map(this::convertToDTO)
                .toList();
    }

    // =====================================================
    // 8. START MAINTENANCE
    // =====================================================

    public MaintenanceDTO startMaintenance(Long id) {

        MaintenanceRecord record = maintenanceRepository
                .findById(id)
                .orElseThrow(() ->
                        new RuntimeException(
                                "Maintenance record not found"));

        if (record.getStatus() != MaintenanceStatus.SCHEDULED) {
            throw new IllegalStateException(
                    "Only scheduled maintenance can be started");
        }

        LocalDateTime now = LocalDateTime.now();

        if (record.getScheduledDate().isAfter(now)) {
            throw new IllegalStateException(
                    "Maintenance cannot start before its scheduled date");
        }

        Equipment equipment = record.getEquipment();

        if (equipment.getStatus() != EquipmentStatus.AVAILABLE) {
            throw new IllegalStateException(
                    "Equipment must be AVAILABLE before maintenance can start");
        }

        // Check for another maintenance task already in progress
        boolean anotherMaintenanceInProgress =
                maintenanceRepository.existsByEquipmentIdAndStatusIn(
                        equipment.getId(),
                        List.of(MaintenanceStatus.IN_PROGRESS)
                );

        if (anotherMaintenanceInProgress) {
            throw new IllegalStateException(
                    "Another maintenance task is already in progress");
        }

        // Recheck bookings before starting maintenance
        LocalDateTime maintenanceEnd =
                calculateExpectedEnd(record, now);

        boolean bookingConflict =
                bookingRepository.existsOverlappingBooking(
                        equipment.getId(),
                        now,
                        maintenanceEnd,
                        List.of(
                                BookingStatus.APPROVED,
                                BookingStatus.IN_USE
                        )
                );

        if (bookingConflict) {
            throw new IllegalStateException(
                    "Maintenance cannot start because an approved "
                            + "booking overlaps the expected maintenance period");
        }

        // Start maintenance
        record.setStatus(MaintenanceStatus.IN_PROGRESS);
        record.setStartedAt(now);

        equipment.setStatus(
                EquipmentStatus.UNDER_MAINTENANCE);

        equipmentRepository.save(equipment);

        MaintenanceRecord saved =
                maintenanceRepository.save(record);

        return convertToDTO(saved);
    }

    // =====================================================
    // 9. COMPLETE MAINTENANCE
    // =====================================================

    public MaintenanceDTO completeMaintenance(Long id) {

        MaintenanceRecord record = maintenanceRepository
                .findById(id)
                .orElseThrow(() ->
                        new RuntimeException(
                                "Maintenance record not found"));

        if (record.getStatus() != MaintenanceStatus.IN_PROGRESS) {
            throw new IllegalStateException(
                    "Only in-progress maintenance can be completed");
        }

        Equipment equipment = record.getEquipment();

        LocalDateTime completedAt = LocalDateTime.now();

        record.setCompletedAt(completedAt);
        record.setStatus(MaintenanceStatus.COMPLETED);

        // Calculate actual downtime in hours
        Duration duration = Duration.between(
                record.getStartedAt(),
                completedAt);

        BigDecimal downtime = BigDecimal.valueOf(
                        duration.toSeconds())
                .divide(
                        BigDecimal.valueOf(3600),
                        2,
                        RoundingMode.HALF_UP);

        record.setDowntimeHours(downtime);

        // Restore equipment status safely
        restoreEquipmentStatus(equipment);

        MaintenanceRecord saved =
                maintenanceRepository.save(record);

        return convertToDTO(saved);
    }

    // =====================================================
    // 10. CANCEL MAINTENANCE
    // =====================================================

    public MaintenanceDTO cancelMaintenance(Long id) {

        MaintenanceRecord record = maintenanceRepository
                .findById(id)
                .orElseThrow(() ->
                        new RuntimeException(
                                "Maintenance record not found"));

        if (record.getStatus() == MaintenanceStatus.COMPLETED) {
            throw new IllegalStateException(
                    "Completed maintenance cannot be cancelled");
        }

        if (record.getStatus() == MaintenanceStatus.CANCELLED) {
            throw new IllegalStateException(
                    "Maintenance is already cancelled");
        }

        Equipment equipment = record.getEquipment();

        if (record.getStatus() == MaintenanceStatus.IN_PROGRESS) {
            restoreEquipmentStatus(equipment);
        }

        record.setStatus(MaintenanceStatus.CANCELLED);

        MaintenanceRecord saved =
                maintenanceRepository.save(record);

        return convertToDTO(saved);
    }

    // =====================================================
    // 11. RESTORE EQUIPMENT STATUS
    // =====================================================

    private void restoreEquipmentStatus(Equipment equipment) {

        // Do not overwrite unrelated equipment restrictions
        if (equipment.getStatus()
                != EquipmentStatus.UNDER_MAINTENANCE) {
            return;
        }

        LocalDateTime now = LocalDateTime.now();

        // Check if a booking is currently in use
        boolean currentlyInUse =
                bookingRepository.existsOverlappingBooking(
                        equipment.getId(),
                        now,
                        now.plusSeconds(1),
                        List.of(BookingStatus.IN_USE)
                );

        if (currentlyInUse) {
            equipment.setStatus(EquipmentStatus.BOOKED);
            equipmentRepository.save(equipment);
            return;
        }

        // Check for upcoming approved bookings
        List<com.labresource.platform.entity.Booking> upcomingBookings =
                bookingRepository.findUpcomingBookings(
                        equipment.getId(),
                        BookingStatus.APPROVED,
                        now);

        if (!upcomingBookings.isEmpty()) {
            equipment.setStatus(EquipmentStatus.BOOKED);
        } else {
            equipment.setStatus(EquipmentStatus.AVAILABLE);
        }

        equipmentRepository.save(equipment);
    }

    // =====================================================
    // 12. CALCULATE EXPECTED MAINTENANCE END
    // =====================================================

    private LocalDateTime calculateExpectedEnd(
            MaintenanceRecord record,
            LocalDateTime startTime) {

        BigDecimal durationHours =
                record.getExpectedDurationHours();

        // Compatibility for older maintenance records
        if (durationHours == null
                || durationHours.compareTo(BigDecimal.ZERO) <= 0) {
            return startTime.plusSeconds(1);
        }

        long durationSeconds = durationHours
                .multiply(BigDecimal.valueOf(3600))
                .longValueExact();

        if (durationSeconds <= 0) {
            return startTime.plusSeconds(1);
        }

        return startTime.plusSeconds(durationSeconds);
    }

    // =====================================================
    // 13. CONVERT ENTITY TO DTO
    // =====================================================

    private MaintenanceDTO convertToDTO(
            MaintenanceRecord record) {

        MaintenanceDTO dto = new MaintenanceDTO();

        dto.setId(record.getId());

        Equipment equipment = record.getEquipment();

        dto.setEquipmentId(equipment.getId());
        dto.setEquipmentName(equipment.getName());
        dto.setAssetTag(equipment.getAssetTag());

        dto.setMaintenanceType(record.getMaintenanceType());
        dto.setStatus(record.getStatus());

        dto.setTitle(record.getTitle());
        dto.setDescription(record.getDescription());
        dto.setTechnicianName(record.getTechnicianName());

        dto.setScheduledDate(record.getScheduledDate());
        dto.setExpectedDurationHours(
                record.getExpectedDurationHours());
        dto.setStartedAt(record.getStartedAt());
        dto.setCompletedAt(record.getCompletedAt());

        dto.setMaintenanceCost(record.getMaintenanceCost());
        dto.setDowntimeHours(record.getDowntimeHours());

        dto.setCreatedAt(record.getCreatedAt());

        return dto;
    }
}
