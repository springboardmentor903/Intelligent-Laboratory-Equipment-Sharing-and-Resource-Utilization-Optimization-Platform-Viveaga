package com.labresource.platform;

import com.labresource.platform.dto.*;
import com.labresource.platform.entity.*;
import com.labresource.platform.repository.*;
import com.labresource.platform.scheduler.NotificationAlertScheduler;
import com.labresource.platform.service.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@TestPropertySource(properties = "app.notification.broker=async")
class NotificationSystemIntegrationTest {

    @Autowired private NotificationService notificationService;
    @Autowired private NotificationPreferenceService preferenceService;
    @Autowired private NotificationDeviceService deviceService;
    @Autowired private ProfileService profileService;
    @Autowired private NotificationAlertScheduler alertScheduler;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private NotificationDeliveryRepository deliveryRepository;
    @Autowired private NotificationPreferenceRepository preferenceRepository;
    @Autowired private NotificationDeviceRepository deviceRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private EquipmentRepository equipmentRepository;
    @Autowired private BookingRepository bookingRepository;
    @Autowired private CalibrationRecordRepository calibrationRecordRepository;
    @Autowired private InstitutionRepository institutionRepository;
    @Autowired private DepartmentRepository departmentRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private PlatformTransactionManager transactionManager;
    @Autowired private JdbcTemplate jdbcTemplate;

    private final List<Long> createdNotificationIds = new ArrayList<>();
    private final List<Long> createdDeviceIds = new ArrayList<>();
    private final List<Long> createdBookingIds = new ArrayList<>();
    private final List<Long> createdCalibrationIds = new ArrayList<>();
    private final List<Long> createdUserIds = new ArrayList<>();

    private Long maxNotificationIdBefore = 0L;

    @BeforeEach
    void captureBaseline() {
        Long maxId = jdbcTemplate.queryForObject("SELECT COALESCE(MAX(id), 0) FROM notifications", Long.class);
        maxNotificationIdBefore = maxId != null ? maxId : 0L;
    }

    @AfterEach
    void cleanupTestRecords() {
        jdbcTemplate.update("DELETE FROM notification_deliveries WHERE notification_id > ?", maxNotificationIdBefore);
        jdbcTemplate.update("DELETE FROM notifications WHERE id > ?", maxNotificationIdBefore);

        for (Long id : createdBookingIds) {
            bookingRepository.deleteById(id);
        }
        createdBookingIds.clear();
        for (Long id : createdBookingIds) {
            bookingRepository.deleteById(id);
        }
        createdBookingIds.clear();

        for (Long id : createdCalibrationIds) {
            calibrationRecordRepository.deleteById(id);
        }
        createdCalibrationIds.clear();

        for (Long id : createdNotificationIds) {
            jdbcTemplate.update("DELETE FROM notification_deliveries WHERE notification_id = ?", id);
            jdbcTemplate.update("DELETE FROM notifications WHERE id = ?", id);
        }
        createdNotificationIds.clear();

        for (Long id : createdDeviceIds) {
            deviceRepository.findById(id).ifPresent(deviceRepository::delete);
        }
        createdDeviceIds.clear();

        for (Long id : createdUserIds) {
            jdbcTemplate.update("DELETE FROM notification_deliveries WHERE notification_id IN (SELECT id FROM notifications WHERE recipient_id = ?)", id);
            jdbcTemplate.update("DELETE FROM notifications WHERE recipient_id = ?", id);
            jdbcTemplate.update("DELETE FROM notification_devices WHERE user_id = ?", id);
            jdbcTemplate.update("DELETE FROM notification_preferences WHERE user_id = ?", id);
            jdbcTemplate.update("DELETE FROM users WHERE id = ?", id);
        }
        createdUserIds.clear();
    }

    private User createTempUser(String prefix, Role role, Institution inst, Department dept) {
        User u = new User();
        u.setFullName("Test " + prefix);
        u.setEmail(prefix + "." + System.nanoTime() + "@test.local");
        u.setPassword(passwordEncoder.encode("TestPass@123"));
        u.setRole(role);
        u.setInstitution(inst);
        u.setDepartment(dept);
        User saved = userRepository.save(u);
        createdUserIds.add(saved.getId());
        return saved;
    }

    @Test
    void multiRecipientCreationPaginationFilterReadAndOwnershipIsolation() {
        Institution inst = institutionRepository.findAll().getFirst();
        Department dept = departmentRepository.findByInstitution_Id(inst.getId()).getFirst();

        User userA = createTempUser("notifA", Role.RESEARCHER_STUDENT, inst, dept);
        User userB = createTempUser("notifB", Role.LAB_TECHNICIAN, inst, dept);

        // Pass userA twice intentionally to assert per-event deduplication + separate record for userB
        List<Notification> created = notificationService.notifyUsers(
                List.of(userA, userA, userB),
                NotificationType.BOOKING_CONFIRMED,
                "Booking confirmed",
                "Your booking was confirmed.",
                "BOOKING",
                101L
        );
        created.forEach(n -> createdNotificationIds.add(n.getId()));
        assertEquals(2, created.size());
        assertNotEquals(created.get(0).getId(), created.get(1).getId());

        Notification nA2 = notificationService.notifyUser(
                userA,
                NotificationType.CALIBRATION_EXPIRED,
                "Calibration expired",
                "Calibration has expired.",
                "CALIBRATION",
                202L
        );
        createdNotificationIds.add(nA2.getId());

        assertEquals(2L, notificationService.getUnreadCount(userA.getEmail()).getUnreadCount());
        assertEquals(1L, notificationService.getUnreadCount(userB.getEmail()).getUnreadCount());

        // Pagination (size=1) newest first
        Page<NotificationResponseDTO> page0 = notificationService.getMyNotifications(
                userA.getEmail(), false, null, 0, 1
        );
        assertEquals(2, page0.getTotalElements());
        assertEquals(2, page0.getTotalPages());
        assertEquals(NotificationType.CALIBRATION_EXPIRED, page0.getContent().getFirst().getNotificationType());

        // Type filter
        Page<NotificationResponseDTO> typed = notificationService.getMyNotifications(
                userA.getEmail(), false, NotificationType.BOOKING_CONFIRMED, 0, 10
        );
        assertEquals(1, typed.getTotalElements());

        // Cross-user access must return 403 FORBIDDEN
        ResponseStatusException forbidden = assertThrows(ResponseStatusException.class,
                () -> notificationService.markAsRead(userB.getEmail(), nA2.getId()));
        assertEquals(HttpStatus.FORBIDDEN, forbidden.getStatusCode());

        // Mark single read + unread filter + mark all read
        NotificationResponseDTO readDto = notificationService.markAsRead(userA.getEmail(), nA2.getId());
        assertTrue(readDto.isReadStatus());
        assertEquals(1L, notificationService.getUnreadCount(userA.getEmail()).getUnreadCount());

        Page<NotificationResponseDTO> unreadPage = notificationService.getMyNotifications(
                userA.getEmail(), true, null, 0, 10
        );
        assertEquals(1, unreadPage.getTotalElements());

        Map<String, Object> allRead = notificationService.markAllAsRead(userA.getEmail());
        assertEquals(1, allRead.get("updatedCount"));
        assertEquals(0L, notificationService.getUnreadCount(userA.getEmail()).getUnreadCount());
    }

    @Test
    void defaultPreferencesSmsPhoneGuardAndInAppProtection() {
        Institution inst = institutionRepository.findAll().getFirst();
        User user = createTempUser("prefs", Role.RESEARCHER_STUDENT, inst, null);

        NotificationPreferenceDTO defaults = preferenceService.getMyPreferences(user.getEmail());
        assertTrue(defaults.isInAppEnabled());
        assertTrue(defaults.isEmailEnabled());
        assertFalse(defaults.isSmsEnabled());
        assertFalse(defaults.isPushEnabled());
        assertFalse(defaults.isPhoneNumberRegistered());

        // Cannot disable in-app
        NotificationPreferenceUpdateDTO disableInApp = new NotificationPreferenceUpdateDTO();
        disableInApp.setInAppEnabled(false);
        disableInApp.setEmailEnabled(true);
        disableInApp.setSmsEnabled(false);
        disableInApp.setPushEnabled(false);
        assertThrows(ResponseStatusException.class,
                () -> preferenceService.updateMyPreferences(user.getEmail(), disableInApp));

        // Cannot enable SMS without phone number
        NotificationPreferenceUpdateDTO enableSms = new NotificationPreferenceUpdateDTO();
        enableSms.setInAppEnabled(true);
        enableSms.setEmailEnabled(true);
        enableSms.setSmsEnabled(true);
        enableSms.setPushEnabled(false);
        ResponseStatusException smsEx = assertThrows(ResponseStatusException.class,
                () -> preferenceService.updateMyPreferences(user.getEmail(), enableSms));
        assertEquals(HttpStatus.BAD_REQUEST, smsEx.getStatusCode());

        // Register phone via profile -> SMS preference update now succeeds
        UserProfileUpdateDTO profileUpdate = new UserProfileUpdateDTO();
        profileUpdate.setPhoneNumber("+91 9876543210");
        UserProfileDTO updatedProfile = profileService.updateProfile(user.getEmail(), profileUpdate);
        assertEquals("+91 9876543210", updatedProfile.getPhoneNumber());

        NotificationPreferenceDTO savedPrefs = preferenceService.updateMyPreferences(user.getEmail(), enableSms);
        assertTrue(savedPrefs.isSmsEnabled());
        assertTrue(savedPrefs.isPhoneNumberRegistered());
    }

    @Test
    void deviceRegistrationDeduplicationAndOwnershipValidation() {
        Institution inst = institutionRepository.findAll().getFirst();
        User owner = createTempUser("devOwner", Role.RESEARCHER_STUDENT, inst, null);
        User other = createTempUser("devOther", Role.RESEARCHER_STUDENT, inst, null);

        String token = "fcm-test-token-" + System.nanoTime();
        NotificationDeviceRegisterDTO req = new NotificationDeviceRegisterDTO();
        req.setDeviceToken(token);
        req.setPlatform("WEB");

        NotificationDeviceDTO first = deviceService.registerDevice(owner.getEmail(), req);
        createdDeviceIds.add(first.getId());

        NotificationDeviceDTO second = deviceService.registerDevice(owner.getEmail(), req);
        assertEquals(first.getId(), second.getId());
        assertEquals(1, deviceService.listMyDevices(owner.getEmail()).size());

        // Another user must NOT see or remove owner's device
        assertTrue(deviceService.listMyDevices(other.getEmail()).isEmpty());
        ResponseStatusException forbidden = assertThrows(ResponseStatusException.class,
                () -> deviceService.removeDevice(other.getEmail(), first.getId()));
        assertEquals(HttpStatus.FORBIDDEN, forbidden.getStatusCode());

        deviceService.removeDevice(owner.getEmail(), first.getId());
        assertTrue(deviceService.listMyDevices(owner.getEmail()).isEmpty());
    }

    @Test
    void transactionRollbackPreventsInAppNotificationAndDeliveryPersistence() {
        Institution inst = institutionRepository.findAll().getFirst();
        User user = createTempUser("rollback", Role.RESEARCHER_STUDENT, inst, null);

        TransactionTemplate txTemplate = new TransactionTemplate(transactionManager);
        assertThrows(IllegalStateException.class, () ->
                txTemplate.executeWithoutResult(status -> {
                    notificationService.notifyUser(
                            user,
                            NotificationType.BOOKING_CONFIRMED,
                            "Rolled back",
                            "Should never commit.",
                            "BOOKING",
                            999L
                    );
                    throw new IllegalStateException("Simulated business failure");
                })
        );

        assertEquals(0L, notificationService.getUnreadCount(user.getEmail()).getUnreadCount());
        assertEquals(0L, notificationRepository.findUserNotifications(
                user.getId(), false, null, org.springframework.data.domain.PageRequest.of(0, 10)
        ).getTotalElements());
    }

    @Test
    void scheduledReminderAndCalibrationExpiryPreventDuplicates() {
        Equipment eq = equipmentRepository.findByStatusNotIn(
                        List.of(EquipmentStatus.RETIRED, EquipmentStatus.OUT_OF_SERVICE))
                .stream()
                .filter(e -> e.getStatus() == EquipmentStatus.AVAILABLE
                        && e.getDepartment() != null
                        && e.getDepartment().getInstitution() != null)
                .findFirst()
                .orElseThrow();

        Institution inst = eq.getDepartment().getInstitution();
        User student = createTempUser("schedStudent", Role.RESEARCHER_STUDENT, inst, eq.getDepartment());

        LocalDateTime nowUtc = LocalDateTime.now(ZoneOffset.UTC);

        Booking approvedUpcoming = new Booking();
        approvedUpcoming.setUser(student);
        approvedUpcoming.setEquipment(eq);
        approvedUpcoming.setStartTime(nowUtc.plusMinutes(25));
        approvedUpcoming.setEndTime(nowUtc.plusMinutes(55));
        approvedUpcoming.setPurpose("Upcoming reminder test");
        approvedUpcoming.setUsageMode(UsageMode.EXCLUSIVE);
        approvedUpcoming.setStatus(BookingStatus.APPROVED);
        approvedUpcoming = bookingRepository.save(approvedUpcoming);
        createdBookingIds.add(approvedUpcoming.getId());

        Booking cancelledUpcoming = new Booking();
        cancelledUpcoming.setUser(student);
        cancelledUpcoming.setEquipment(eq);
        cancelledUpcoming.setStartTime(nowUtc.plusMinutes(30));
        cancelledUpcoming.setEndTime(nowUtc.plusMinutes(60));
        cancelledUpcoming.setPurpose("Cancelled booking should not notify");
        cancelledUpcoming.setUsageMode(UsageMode.EXCLUSIVE);
        cancelledUpcoming.setStatus(BookingStatus.CANCELLED);
        cancelledUpcoming = bookingRepository.save(cancelledUpcoming);
        createdBookingIds.add(cancelledUpcoming.getId());

        // Run reminder scheduler TWICE
        alertScheduler.sendUpcomingBookingReminders();
        alertScheduler.sendUpcomingBookingReminders();

        Page<NotificationResponseDTO> reminders = notificationService.getMyNotifications(
                student.getEmail(), false, NotificationType.BOOKING_REMINDER, 0, 10
        );
        assertEquals(1, reminders.getTotalElements());
        assertEquals(approvedUpcoming.getId(), reminders.getContent().getFirst().getReferenceId());
        reminders.getContent().forEach(r -> createdNotificationIds.add(r.getId()));

        // Verify Calibration expiry dedup for the institution's lab managers
        User tempManager = createTempUser("calMgr", Role.LAB_MANAGER, inst, eq.getDepartment());
        CalibrationRecord expiredRec = new CalibrationRecord();
        expiredRec.setEquipment(eq);
        expiredRec.setCalibrationDate(LocalDate.now().minusMonths(13));
        expiredRec.setNextDueDate(LocalDate.now().minusDays(3));
        expiredRec.setPerformedBy("Cal Lab");
        expiredRec.setCertificateNumber("CERT-EXP-" + System.nanoTime());
        expiredRec = calibrationRecordRepository.save(expiredRec);
        createdCalibrationIds.add(expiredRec.getId());

        alertScheduler.sendCalibrationExpiryAlerts();
        alertScheduler.sendCalibrationExpiryAlerts();

        Page<NotificationResponseDTO> calAlerts = notificationService.getMyNotifications(
                tempManager.getEmail(), false, NotificationType.CALIBRATION_EXPIRED, 0, 20
        );
        long matchingEq = calAlerts.getContent().stream()
                .filter(n -> eq.getId().equals(n.getReferenceId()))
                .count();
        assertEquals(1L, matchingEq);
    }

    @Test
    void afterCommitCreatesDeliveryRecordsAndWeeklyIdleDedupEnforced() throws Exception {
        Institution inst = institutionRepository.findAll().getFirst();
        Department dept = departmentRepository.findByInstitution_Id(inst.getId()).getFirst();
        Equipment eq = equipmentRepository.findAll().stream()
                .filter(e -> e.getDepartment() != null)
                .findFirst()
                .orElseThrow();
        User manager = createTempUser("idleMgr", Role.LAB_MANAGER, inst, dept);

        // Weekly idle alert dedup via notifyOncePerWindow
        LocalDateTime nowUtc = LocalDateTime.now(ZoneOffset.UTC);
        boolean firstIdle = notificationService.notifyOncePerWindow(
                manager,
                NotificationType.IDLE_EQUIPMENT_ALERT,
                "Idle equipment alert: " + eq.getName(),
                "95.0% idle over past 7 days.",
                "IDLE_EQUIPMENT",
                eq.getId(),
                "IDLE_TEST:" + eq.getId() + ":W1:" + manager.getId(),
                nowUtc.minusDays(7)
        );
        boolean secondIdleSameWeekDifferentKey = notificationService.notifyOncePerWindow(
                manager,
                NotificationType.IDLE_EQUIPMENT_ALERT,
                "Idle equipment alert: " + eq.getName(),
                "95.0% idle over past 7 days.",
                "IDLE_EQUIPMENT",
                eq.getId(),
                "IDLE_TEST:" + eq.getId() + ":W2:" + manager.getId(),
                nowUtc.minusDays(7)
        );
        assertTrue(firstIdle);
        assertFalse(secondIdleSameWeekDifferentKey);

        Page<NotificationResponseDTO> idlePage = notificationService.getMyNotifications(
                manager.getEmail(), false, NotificationType.IDLE_EQUIPMENT_ALERT, 0, 10
        );
        assertEquals(1, idlePage.getTotalElements());
        Long notifId = idlePage.getContent().getFirst().getId();

        // Wait briefly for @Async AFTER_COMMIT delivery consumer to populate NotificationDelivery records
        List<NotificationDelivery> deliveries = List.of();
        for (int i = 0; i < 20; i++) {
            deliveries = deliveryRepository.findByNotification_Id(notifId);
            if (deliveries.size() == 3) {
                break;
            }
            Thread.sleep(150);
        }
        assertEquals(3, deliveries.size(), "Expected EMAIL, SMS, PUSH delivery rows after commit");

        NotificationDelivery sms = deliveries.stream()
                .filter(d -> d.getChannel() == NotificationChannel.SMS)
                .findFirst().orElseThrow();
        NotificationDelivery push = deliveries.stream()
                .filter(d -> d.getChannel() == NotificationChannel.PUSH)
                .findFirst().orElseThrow();
        NotificationDelivery email = deliveries.stream()
                .filter(d -> d.getChannel() == NotificationChannel.EMAIL)
                .findFirst().orElseThrow();

        assertEquals(DeliveryStatus.SKIPPED, sms.getStatus());
        assertEquals(DeliveryStatus.SKIPPED, push.getStatus());
        // MAIL_HOST is blank by default in test env, so email safely marks FAILED without rolling back TX
        assertEquals(DeliveryStatus.FAILED, email.getStatus());
    }
}
