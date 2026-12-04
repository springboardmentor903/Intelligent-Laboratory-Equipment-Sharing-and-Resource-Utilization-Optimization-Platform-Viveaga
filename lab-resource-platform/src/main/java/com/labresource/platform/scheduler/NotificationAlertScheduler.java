package com.labresource.platform.scheduler;

import com.labresource.platform.dto.IdleTimeDTO;
import com.labresource.platform.entity.*;
import com.labresource.platform.repository.BookingRepository;
import com.labresource.platform.repository.CalibrationRecordRepository;
import com.labresource.platform.repository.EquipmentRepository;
import com.labresource.platform.service.CalibrationService;
import com.labresource.platform.service.NotificationService;
import com.labresource.platform.service.UtilizationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.WeekFields;
import java.util.*;

@Component
public class NotificationAlertScheduler {

    private static final Logger log = LoggerFactory.getLogger(NotificationAlertScheduler.class);
    private static final DateTimeFormatter LOCAL_FMT = DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a");

    private final BookingRepository bookingRepository;
    private final EquipmentRepository equipmentRepository;
    private final CalibrationRecordRepository calibrationRecordRepository;
    private final CalibrationService calibrationService;
    private final UtilizationService utilizationService;
    private final NotificationService notificationService;
    private final ZoneId platformTimeZone;

    public NotificationAlertScheduler(
            BookingRepository bookingRepository,
            EquipmentRepository equipmentRepository,
            CalibrationRecordRepository calibrationRecordRepository,
            CalibrationService calibrationService,
            UtilizationService utilizationService,
            NotificationService notificationService,
            ZoneId platformTimeZone) {
        this.bookingRepository = bookingRepository;
        this.equipmentRepository = equipmentRepository;
        this.calibrationRecordRepository = calibrationRecordRepository;
        this.calibrationService = calibrationService;
        this.utilizationService = utilizationService;
        this.notificationService = notificationService;
        this.platformTimeZone = platformTimeZone;
    }

    // 1. Booking Reminder: every 5 minutes for approved bookings starting within the next 60 minutes.
    @Scheduled(fixedRate = 300000)
    public void sendUpcomingBookingReminders() {
        LocalDateTime nowUtc = LocalDateTime.now(ZoneOffset.UTC);
        LocalDateTime horizonUtc = nowUtc.plusMinutes(60);

        List<Booking> upcomingBookings = bookingRepository.findApprovedBookingsStartingBetween(
                BookingStatus.APPROVED,
                nowUtc,
                horizonUtc
        );

        for (Booking booking : upcomingBookings) {
            try {
                User owner = booking.getUser();
                Equipment equipment = booking.getEquipment();
                if (owner == null || equipment == null) {
                    continue;
                }

                LocalDateTime localStart = booking.getStartTime()
                        .atZone(ZoneOffset.UTC)
                        .withZoneSameInstant(platformTimeZone)
                        .toLocalDateTime();

                String eventKey = "BOOKING_REMINDER:" + booking.getId() + ":" + owner.getId();
                notificationService.notifyUserOnce(
                        owner,
                        NotificationType.BOOKING_REMINDER,
                        "Upcoming booking reminder",
                        String.format("Your booking for %s starts at %s.",
                                equipment.getName(),
                                localStart.format(LOCAL_FMT)),
                        "BOOKING",
                        booking.getId(),
                        eventKey
                );
            } catch (Exception ex) {
                log.error("Failed processing booking reminder for booking {}: {}",
                        booking.getId(), ex.getMessage(), ex);
            }
        }
    }

    // 2. Calibration Expiry: daily at 6:00 AM Asia/Kolkata.
    @Scheduled(cron = "0 0 6 * * *", zone = "Asia/Kolkata")
    public void sendCalibrationExpiryAlerts() {
        LocalDate today = LocalDate.now(platformTimeZone);
        List<Equipment> activeEquipment = equipmentRepository.findByStatusNotIn(
                List.of(EquipmentStatus.RETIRED, EquipmentStatus.OUT_OF_SERVICE)
        );
        if (activeEquipment.isEmpty()) {
            return;
        }

        List<Long> equipmentIds = activeEquipment.stream().map(Equipment::getId).toList();
        Map<Long, CalibrationRecord> latestByEquipment = new HashMap<>();
        for (CalibrationRecord rec : calibrationRecordRepository
                .findByEquipment_IdInOrderByCalibrationDateDescIdDesc(equipmentIds)) {
            latestByEquipment.putIfAbsent(rec.getEquipment().getId(), rec);
        }

        Map<Long, List<User>> managersByInstitution = new HashMap<>();

        for (Equipment eq : activeEquipment) {
            try {
                CalibrationRecord latest = latestByEquipment.get(eq.getId());
                if (latest == null) {
                    continue;
                }
                if (calibrationService.calculateStatus(latest, today) != CalibrationStatus.EXPIRED) {
                    continue;
                }
                if (eq.getDepartment() == null || eq.getDepartment().getInstitution() == null) {
                    continue;
                }
                Long institutionId = eq.getDepartment().getInstitution().getId();
                List<User> labManagers = managersByInstitution.computeIfAbsent(
                        institutionId,
                        id -> notificationService.findInstitutionUsersByRoles(id, List.of(Role.LAB_MANAGER))
                );
                for (User manager : labManagers) {
                    String eventKey = "CALIBRATION_EXPIRED:" + latest.getId() + ":" + manager.getId();
                    notificationService.notifyUserOnce(
                            manager,
                            NotificationType.CALIBRATION_EXPIRED,
                            "Calibration expired: " + eq.getName(),
                            String.format("Calibration for %s (%s) expired on %s.",
                                    eq.getName(),
                                    eq.getAssetTag(),
                                    latest.getNextDueDate()),
                            "CALIBRATION",
                            eq.getId(),
                            eventKey
                    );
                }
            } catch (Exception ex) {
                log.error("Failed processing calibration expiry notification for equipment {}: {}",
                        eq.getId(), ex.getMessage(), ex);
            }
        }
    }

    // 3. Idle Equipment Alert: daily at 6:30 AM Asia/Kolkata using existing UtilizationService threshold (>=90% idle).
    @Scheduled(cron = "0 30 6 * * *", zone = "Asia/Kolkata")
    public void sendIdleEquipmentAlerts() {
        List<Equipment> activeEquipment = equipmentRepository.findByStatusNotIn(
                List.of(EquipmentStatus.RETIRED, EquipmentStatus.OUT_OF_SERVICE, EquipmentStatus.UNDER_MAINTENANCE)
        );
        if (activeEquipment.isEmpty()) {
            return;
        }

        List<IdleTimeDTO> idleItems = utilizationService.calculateIdleTimeForEquipment(activeEquipment);
        if (idleItems.isEmpty()) {
            return;
        }

        Map<Long, Equipment> equipmentById = new HashMap<>();
        for (Equipment eq : activeEquipment) {
            equipmentById.put(eq.getId(), eq);
        }

        LocalDate today = LocalDate.now(platformTimeZone);
        WeekFields weekFields = WeekFields.ISO;
        String weekKey = today.get(weekFields.weekBasedYear()) + "-W"
                + String.format("%02d", today.get(weekFields.weekOfWeekBasedYear()));
        LocalDateTime sevenDaysAgoUtc = LocalDateTime.now(ZoneOffset.UTC).minusDays(7);

        Map<Long, List<User>> managersByInstitution = new HashMap<>();

        for (IdleTimeDTO idle : idleItems) {
            try {
                Equipment eq = equipmentById.get(idle.getEquipmentId());
                if (eq == null || eq.getDepartment() == null || eq.getDepartment().getInstitution() == null) {
                    continue;
                }
                Long institutionId = eq.getDepartment().getInstitution().getId();
                List<User> labManagers = managersByInstitution.computeIfAbsent(
                        institutionId,
                        id -> notificationService.findInstitutionUsersByRoles(id, List.of(Role.LAB_MANAGER))
                );
                for (User manager : labManagers) {
                    String eventKey = "IDLE_EQUIPMENT:" + eq.getId() + ":" + weekKey + ":" + manager.getId();
                    notificationService.notifyOncePerWindow(
                            manager,
                            NotificationType.IDLE_EQUIPMENT_ALERT,
                            "Idle equipment alert: " + eq.getName(),
                            String.format("%s (%s) recorded %.1f%% idle time (%.1f idle hrs) over the past 7 days.",
                                    eq.getName(),
                                    eq.getAssetTag(),
                                    idle.getIdlePercentage(),
                                    idle.getIdleHours()),
                            "IDLE_EQUIPMENT",
                            eq.getId(),
                            eventKey,
                            sevenDaysAgoUtc
                    );
                }
            } catch (Exception ex) {
                log.error("Failed processing idle equipment alert for equipment {}: {}",
                        idle.getEquipmentId(), ex.getMessage(), ex);
            }
        }
    }
}
