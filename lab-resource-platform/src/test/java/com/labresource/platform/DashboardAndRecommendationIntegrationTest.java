package com.labresource.platform;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.labresource.platform.config.DashboardProperties;
import com.labresource.platform.entity.*;
import com.labresource.platform.repository.*;
import com.labresource.platform.security.JwtService;
import com.labresource.platform.service.DashboardCacheService;
import com.labresource.platform.service.ManagerDashboardService;
import com.labresource.platform.service.NotificationService;
import jakarta.servlet.Filter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
class DashboardAndRecommendationIntegrationTest {

    @MockitoBean
    private JavaMailSender javaMailSender;

    @Autowired private WebApplicationContext webApplicationContext;
    @Autowired @Qualifier("springSecurityFilterChain") private Filter springSecurityFilterChain;
    @Autowired private JwtService jwtService;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private DashboardCacheService cacheService;
    @Autowired private DashboardProperties dashboardProperties;
    @Autowired private ManagerDashboardService managerDashboardService;
    @Autowired private NotificationService notificationService;

    @Autowired private InstitutionRepository institutionRepository;
    @Autowired private DepartmentRepository departmentRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private EquipmentCategoryRepository categoryRepository;
    @Autowired private EquipmentRepository equipmentRepository;
    @Autowired private BookingRepository bookingRepository;
    @Autowired private UsageLogRepository usageLogRepository;
    @Autowired private UsageChargeRepository usageChargeRepository;
    @Autowired private WaitlistRepository waitlistRepository;
    @Autowired private WorkOrderRepository workOrderRepository;
    @Autowired private PreventiveMaintenanceScheduleRepository preventiveScheduleRepository;
    @Autowired private CalibrationRecordRepository calibrationRecordRepository;
    @Autowired private NotificationDeliveryRepository deliveryRepository;
    @Autowired private UtilizationSnapshotRepository snapshotRepository;
    @Autowired private RoleRequestRepository roleRequestRepository;

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    private final List<Long> createdNotificationIds = new ArrayList<>();
    private final List<Long> createdChargeIds = new ArrayList<>();
    private final List<Long> createdUsageLogIds = new ArrayList<>();
    private final List<Long> createdWaitlistIds = new ArrayList<>();
    private final List<Long> createdBookingIds = new ArrayList<>();
    private final List<Long> createdWorkOrderIds = new ArrayList<>();
    private final List<Long> createdCalibrationIds = new ArrayList<>();
    private final List<Long> createdScheduleIds = new ArrayList<>();
    private final List<Long> createdSnapshotIds = new ArrayList<>();
    private final List<Long> createdEquipmentIds = new ArrayList<>();
    private final List<Long> createdCategoryIds = new ArrayList<>();
    private final List<Long> createdRoleRequestIds = new ArrayList<>();
    private final List<Long> createdUserIds = new ArrayList<>();
    private final List<Long> createdDepartmentIds = new ArrayList<>();
    private final List<Long> createdInstitutionIds = new ArrayList<>();

    private Long maxNotificationIdBefore = 0L;

    @BeforeEach
    void setup() {
        mockMvc = MockMvcBuilders.webAppContextSetup(webApplicationContext)
                .addFilters(springSecurityFilterChain)
                .build();
        cacheService.clear();
        cacheService.resetClock();
        Long maxId = jdbcTemplate.queryForObject("SELECT COALESCE(MAX(id), 0) FROM notifications", Long.class);
        maxNotificationIdBefore = maxId != null ? maxId : 0L;
    }

    @AfterEach
    void cleanup() {
        cacheService.clear();
        cacheService.resetClock();

        jdbcTemplate.update("DELETE FROM notification_deliveries WHERE notification_id > ?", maxNotificationIdBefore);
        jdbcTemplate.update("DELETE FROM notifications WHERE id > ?", maxNotificationIdBefore);

        for (Long id : createdNotificationIds) {
            jdbcTemplate.update("DELETE FROM notification_deliveries WHERE notification_id = ?", id);
            jdbcTemplate.update("DELETE FROM notifications WHERE id = ?", id);
        }
        createdNotificationIds.clear();

        for (Long id : createdChargeIds) {
            jdbcTemplate.update("DELETE FROM usage_charges WHERE id = ?", id);
        }
        createdChargeIds.clear();

        for (Long id : createdUsageLogIds) {
            jdbcTemplate.update("DELETE FROM usage_logs WHERE id = ?", id);
        }
        createdUsageLogIds.clear();

        for (Long id : createdWaitlistIds) {
            jdbcTemplate.update("DELETE FROM waitlists WHERE id = ?", id);
        }
        createdWaitlistIds.clear();

        for (Long id : createdBookingIds) {
            jdbcTemplate.update("DELETE FROM bookings WHERE id = ?", id);
        }
        createdBookingIds.clear();

        for (Long id : createdWorkOrderIds) {
            jdbcTemplate.update("DELETE FROM service_logs WHERE work_order_id = ?", id);
            jdbcTemplate.update("DELETE FROM work_orders WHERE id = ?", id);
        }
        createdWorkOrderIds.clear();

        for (Long id : createdCalibrationIds) {
            jdbcTemplate.update("DELETE FROM calibration_records WHERE id = ?", id);
        }
        createdCalibrationIds.clear();

        for (Long id : createdScheduleIds) {
            jdbcTemplate.update("DELETE FROM preventive_maintenance_schedules WHERE id = ?", id);
        }
        createdScheduleIds.clear();

        for (Long id : createdSnapshotIds) {
            jdbcTemplate.update("DELETE FROM utilization_snapshots WHERE id = ?", id);
        }
        createdSnapshotIds.clear();

        for (Long id : createdEquipmentIds) {
            jdbcTemplate.update("DELETE FROM equipment_operating_hours WHERE equipment_id = ?", id);
            jdbcTemplate.update("DELETE FROM equipment WHERE id = ?", id);
        }
        createdEquipmentIds.clear();

        for (Long id : createdCategoryIds) {
            jdbcTemplate.update("DELETE FROM equipment_categories WHERE id = ?", id);
        }
        createdCategoryIds.clear();

        for (Long id : createdRoleRequestIds) {
            jdbcTemplate.update("DELETE FROM role_requests WHERE id = ?", id);
        }
        createdRoleRequestIds.clear();

        for (Long id : createdUserIds) {
            jdbcTemplate.update("DELETE FROM notification_deliveries WHERE notification_id IN (SELECT id FROM notifications WHERE recipient_id = ?)", id);
            jdbcTemplate.update("DELETE FROM notifications WHERE recipient_id = ?", id);
            jdbcTemplate.update("DELETE FROM notification_devices WHERE user_id = ?", id);
            jdbcTemplate.update("DELETE FROM notification_preferences WHERE user_id = ?", id);
            jdbcTemplate.update("DELETE FROM users WHERE id = ?", id);
        }
        createdUserIds.clear();

        for (Long id : createdDepartmentIds) {
            jdbcTemplate.update("DELETE FROM department_budgets WHERE department_id = ?", id);
            jdbcTemplate.update("DELETE FROM departments WHERE id = ?", id);
        }
        createdDepartmentIds.clear();

        for (Long id : createdInstitutionIds) {
            jdbcTemplate.update("DELETE FROM institutions WHERE id = ?", id);
        }
        createdInstitutionIds.clear();
    }

    private String tokenFor(User u) {
        return "Bearer " + jwtService.generateToken(u.getEmail(), u.getRole().name());
    }

    private Institution createInst(String prefix) {
        Institution inst = new Institution();
        inst.setName(prefix + "-" + System.nanoTime());
        inst.setAddress("Test Lab St");
        Institution saved = institutionRepository.save(inst);
        createdInstitutionIds.add(saved.getId());
        return saved;
    }

    private Department createDept(Institution inst, String name, BigDecimal target) {
        Department d = new Department();
        d.setName(name + "-" + System.nanoTime());
        d.setInstitution(inst);
        d.setTargetUtilization(target);
        Department saved = departmentRepository.save(d);
        createdDepartmentIds.add(saved.getId());
        return saved;
    }

    private User createUser(String prefix, Role role, Institution inst, Department dept) {
        User u = new User();
        u.setFullName("Test " + prefix);
        u.setEmail(prefix + "." + System.nanoTime() + "@t6test.local");
        u.setPassword(passwordEncoder.encode("TestPass@123"));
        u.setRole(role);
        u.setInstitution(inst);
        u.setDepartment(dept);
        u.setActive(true);
        User saved = userRepository.save(u);
        createdUserIds.add(saved.getId());
        return saved;
    }

    private EquipmentCategory createCategory(String name) {
        EquipmentCategory cat = new EquipmentCategory();
        cat.setName(name + "-" + System.nanoTime());
        EquipmentCategory saved = categoryRepository.save(cat);
        createdCategoryIds.add(saved.getId());
        return saved;
    }

    private Equipment createEquipment(String name, Department dept, EquipmentCategory cat, EquipmentStatus status,
                                      LocalDate purchaseDate, BigDecimal purchaseCost) {
        Equipment eq = new Equipment();
        eq.setName(name);
        eq.setAssetTag("T6-" + System.nanoTime());
        eq.setDepartment(dept);
        eq.setCategory(cat);
        eq.setStatus(status);
        eq.setPurchaseDate(purchaseDate);
        eq.setPurchaseCost(purchaseCost);
        eq.setHourlyCost(new BigDecimal("100.00"));
        eq.setAvailableHoursPerDay(new BigDecimal("8.00"));
        Equipment saved = equipmentRepository.save(eq);
        createdEquipmentIds.add(saved.getId());
        return saved;
    }

    private Booking createBooking(User user, Equipment eq, LocalDateTime startUtc, LocalDateTime endUtc, BookingStatus status) {
        Booking b = new Booking();
        b.setUser(user);
        b.setEquipment(eq);
        b.setStartTime(startUtc);
        b.setEndTime(endUtc);
        b.setPurpose("T6 verification test");
        b.setStatus(status);
        b.setUsageMode(UsageMode.EXCLUSIVE);
        Booking saved = bookingRepository.save(b);
        createdBookingIds.add(saved.getId());
        return saved;
    }

    private UsageLog createUsageLog(Booking booking, LocalDateTime startUtc, LocalDateTime endUtc) {
        UsageLog log = new UsageLog();
        log.setBooking(booking);
        log.setEquipment(booking.getEquipment());
        log.setUser(booking.getUser());
        log.setUsageMode(booking.getUsageMode());
        log.setActualStartTime(startUtc);
        log.setActualEndTime(endUtc);
        UsageLog saved = usageLogRepository.save(log);
        createdUsageLogIds.add(saved.getId());
        return saved;
    }

    private UsageCharge createUsageCharge(Booking booking, BigDecimal amount, ChargeType type) {
        UsageCharge uc = new UsageCharge();
        uc.setBooking(booking);
        uc.setUser(booking.getUser());
        uc.setEquipment(booking.getEquipment());
        uc.setInstitution(booking.getEquipment().getDepartment().getInstitution());
        uc.setUserInstitution(booking.getUser().getInstitution());
        uc.setDepartment(booking.getUser().getDepartment());
        uc.setChargeType(type);
        uc.setChargeStatus(ChargeStatus.PENDING);
        uc.setActualUsageMinutes(60L);
        uc.setHourlyRate(amount);
        uc.setAmount(amount);
        UsageCharge saved = usageChargeRepository.save(uc);
        createdChargeIds.add(saved.getId());
        return saved;
    }

    // -------------------------------------------------------------------------
    // TEST 1 & 2 & 11: Researcher Dashboard, Role Isolation, Recommendation Ranking & Fallback
    // -------------------------------------------------------------------------
    @Test
    void researcherDashboardAndRecommendationsAndFallback() throws Exception {
        Institution inst = createInst("T6ResInst");
        Department dept = createDept(inst, "BioLab", new BigDecimal("75.00"));
        EquipmentCategory catMicro = createCategory("Microscopy");
        EquipmentCategory catSpec = createCategory("Spectroscopy");

        User researcherWithHistory = createUser("res1", Role.RESEARCHER_STUDENT, inst, dept);
        User researcherNoHistory = createUser("res2", Role.RESEARCHER_STUDENT, inst, dept);
        User otherUser = createUser("res3", Role.RESEARCHER_STUDENT, inst, dept);
        User manager = createUser("mgr", Role.LAB_MANAGER, inst, dept);

        Equipment eqBookedByUser = createEquipment("Confocal Booked", dept, catMicro, EquipmentStatus.AVAILABLE, null, null);
        Equipment eqLowUtil = createEquipment("Fluorescence LowUtil", dept, catMicro, EquipmentStatus.AVAILABLE, null, null);
        Equipment eqHighUtil = createEquipment("Electron HighUtil", dept, catMicro, EquipmentStatus.AVAILABLE, null, null);
        Equipment eqPopularSpec = createEquipment("Popular Spectrometer", dept, catSpec, EquipmentStatus.AVAILABLE, null, null);
        Equipment eqMaint = createEquipment("Broken Microscope", dept, catMicro, EquipmentStatus.UNDER_MAINTENANCE, null, null);

        LocalDateTime nowUtc = LocalDateTime.now(ZoneOffset.UTC);

        // Researcher 1: 1 past COMPLETED booking on eqBookedByUser + usage log (2h) + charge (250)
        Booking completedB = createBooking(researcherWithHistory, eqBookedByUser,
                nowUtc.minusDays(5).minusHours(2), nowUtc.minusDays(5), BookingStatus.COMPLETED);
        createUsageLog(completedB, nowUtc.minusDays(5).minusHours(2), nowUtc.minusDays(5));
        createUsageCharge(completedB, new BigDecimal("250.00"), ChargeType.INTERNAL);
        // 1 NO_SHOW
        createBooking(researcherWithHistory, eqBookedByUser,
                nowUtc.minusDays(3).minusHours(1), nowUtc.minusDays(3), BookingStatus.NO_SHOW);
        // 2 upcoming active bookings
        createBooking(researcherWithHistory, eqBookedByUser,
                nowUtc.plusHours(4), nowUtc.plusHours(6), BookingStatus.PENDING);
        createBooking(researcherWithHistory, eqBookedByUser,
                nowUtc.plusDays(1), nowUtc.plusDays(1).plusHours(2), BookingStatus.APPROVED);

        // Give eqHighUtil heavy recent usage by otherUser so eqLowUtil ranks BEFORE eqHighUtil
        Booking heavyB = createBooking(otherUser, eqHighUtil,
                nowUtc.minusDays(2).minusHours(10), nowUtc.minusDays(2), BookingStatus.COMPLETED);
        createUsageLog(heavyB, nowUtc.minusDays(2).minusHours(10), nowUtc.minusDays(2));

        // Give eqPopularSpec multiple (5) bookings in last 90 days so it leads fallback ranking
        createBooking(otherUser, eqPopularSpec, nowUtc.minusDays(10), nowUtc.minusDays(10).plusHours(1), BookingStatus.COMPLETED);
        createBooking(otherUser, eqPopularSpec, nowUtc.minusDays(9), nowUtc.minusDays(9).plusHours(1), BookingStatus.COMPLETED);
        createBooking(otherUser, eqPopularSpec, nowUtc.minusDays(8), nowUtc.minusDays(8).plusHours(1), BookingStatus.COMPLETED);
        createBooking(otherUser, eqPopularSpec, nowUtc.minusDays(7), nowUtc.minusDays(7).plusHours(1), BookingStatus.COMPLETED);
        createBooking(otherUser, eqPopularSpec, nowUtc.minusDays(6), nowUtc.minusDays(6).plusHours(1), BookingStatus.COMPLETED);

        // Waitlist WAITING + NOTIFIED (OFFERED) for researcher 1
        Waitlist w1 = new Waitlist();
        w1.setUser(researcherWithHistory);
        w1.setEquipment(eqLowUtil);
        w1.setRequestedStartTime(nowUtc.plusDays(2));
        w1.setRequestedEndTime(nowUtc.plusDays(2).plusHours(1));
        w1.setPurpose("Waitlist 1");
        w1.setStatus(WaitlistStatus.WAITING);
        createdWaitlistIds.add(waitlistRepository.save(w1).getId());

        Waitlist w2 = new Waitlist();
        w2.setUser(researcherWithHistory);
        w2.setEquipment(eqHighUtil);
        w2.setRequestedStartTime(nowUtc.plusDays(3));
        w2.setRequestedEndTime(nowUtc.plusDays(3).plusHours(1));
        w2.setOfferedStartTime(nowUtc.plusDays(3));
        w2.setOfferedEndTime(nowUtc.plusDays(3).plusHours(1));
        w2.setOfferedAt(nowUtc);
        w2.setOfferExpiresAt(nowUtc.plusHours(1));
        w2.setPurpose("Waitlist offer");
        w2.setStatus(WaitlistStatus.NOTIFIED);
        createdWaitlistIds.add(waitlistRepository.save(w2).getId());

        // Create 4 notifications so unread count & latest 3 are verified
        for (int i = 1; i <= 4; i++) {
            Notification n = notificationService.notifyUser(
                    researcherWithHistory, NotificationType.BOOKING_REMINDER,
                    "Notice " + i, "Body " + i, "SYSTEM", (long) i);
            createdNotificationIds.add(n.getId());
        }

        // Verify non-researcher receives 403
        mockMvc.perform(get("/api/dashboard/researcher").header("Authorization", tokenFor(manager)))
                .andExpect(status().isForbidden());

        // Researcher 1 dashboard
        MvcResult res1 = mockMvc.perform(get("/api/dashboard/researcher")
                        .header("Authorization", tokenFor(researcherWithHistory)))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode root1 = objectMapper.readTree(res1.getResponse().getContentAsString());
        assertEquals(2, root1.get("nextBookings").size());
        assertEquals(4, root1.get("equipmentAvailabilityOverview").get("availableCount").asInt());
        assertEquals(1, root1.get("equipmentAvailabilityOverview").get("underMaintenanceCount").asInt());
        assertEquals(1, root1.get("usageSummaryLast90Days").get("noShowCount").asInt());
        assertTrue(root1.get("usageSummaryLast90Days").get("actualHours").asDouble() >= 2.0);
        assertEquals(250.0, root1.get("usageSummaryLast90Days").get("usageCost").asDouble(), 0.01);
        assertEquals(1, root1.get("waitingCount").asInt());
        assertEquals(1, root1.get("offeredCount").asInt());
        assertEquals(1, root1.get("waitlistOffers").size());
        assertEquals(4, root1.get("unreadNotificationCount").asInt());
        assertEquals(3, root1.get("latestNotifications").size());

        // Recommendation check: from catMicro, unbooked, sorted lowest utilization first, excludes UNDER_MAINTENANCE & eqBookedByUser
        JsonNode recs1 = root1.get("recommendedEquipment");
        assertEquals(2, recs1.size());
        assertEquals(eqLowUtil.getId().longValue(), recs1.get(0).get("equipmentId").asLong());
        assertEquals(eqHighUtil.getId().longValue(), recs1.get(1).get("equipmentId").asLong());
        assertEquals("CATEGORY_AFFINITY_LOW_UTILIZATION", recs1.get(0).get("reasonCode").asText());

        // Researcher 2 (no booking history) -> fallback to most booked in last 90 days (eqPopularSpec first!)
        MvcResult res2 = mockMvc.perform(get("/api/dashboard/researcher")
                        .header("Authorization", tokenFor(researcherNoHistory)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode recs2 = objectMapper.readTree(res2.getResponse().getContentAsString()).get("recommendedEquipment");
        assertFalse(recs2.isEmpty());
        assertEquals(eqPopularSpec.getId().longValue(), recs2.get(0).get("equipmentId").asLong());
        assertEquals("INSTITUTION_POPULAR_LAST_90_DAYS", recs2.get(0).get("reasonCode").asText());

        // Verify researcher dashboard is NOT cached (immediate state reflection on next request)
        createBooking(researcherNoHistory, eqPopularSpec,
                nowUtc.plusHours(3), nowUtc.plusHours(4), BookingStatus.PENDING);
        MvcResult res2After = mockMvc.perform(get("/api/dashboard/researcher")
                        .header("Authorization", tokenFor(researcherNoHistory)))
                .andExpect(status().isOk())
                .andReturn();
        assertEquals(1, objectMapper.readTree(res2After.getResponse().getContentAsString()).get("nextBookings").size());
    }

    // -------------------------------------------------------------------------
    // TEST 3 & 4 & 10 & 11: Manager & Department Head Scopes, Restrictions, Cache Scope & 403
    // -------------------------------------------------------------------------
    @Test
    void managerAndDepartmentHeadScopesAndCacheIsolation() throws Exception {
        Institution inst = createInst("T6MgrInst");
        Institution otherInst = createInst("T6OtherInst");
        Department deptA = createDept(inst, "Chem", new BigDecimal("70.00"));
        Department deptB = createDept(inst, "Phys", new BigDecimal("80.00"));
        Department otherDept = createDept(otherInst, "BioOther", new BigDecimal("75.00"));
        EquipmentCategory cat = createCategory("Analyzers");

        User manager = createUser("mgr", Role.LAB_MANAGER, inst, deptA);
        User deptHeadA = createUser("dhA", Role.DEPARTMENT_HEAD, inst, deptA);
        User researcher = createUser("res", Role.RESEARCHER_STUDENT, inst, deptA);

        Equipment eqA1 = createEquipment("Chem Eq 1", deptA, cat, EquipmentStatus.AVAILABLE, null, null);
        Equipment eqB1 = createEquipment("Phys Eq 1", deptB, cat, EquipmentStatus.AVAILABLE, null, null);

        LocalDateTime nowUtc = LocalDateTime.now(ZoneOffset.UTC);
        createBooking(researcher, eqA1, nowUtc.plusDays(1), nowUtc.plusDays(1).plusHours(2), BookingStatus.PENDING);

        // Unauthorized role -> 403
        mockMvc.perform(get("/api/dashboard/manager").header("Authorization", tokenFor(researcher)))
                .andExpect(status().isForbidden());

        // Lab Manager institution-wide sees both bookable items & pending approval
        MvcResult mgrAll = mockMvc.perform(get("/api/dashboard/manager")
                        .header("Authorization", tokenFor(manager)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode mgrAllJson = objectMapper.readTree(mgrAll.getResponse().getContentAsString());
        assertEquals(2, mgrAllJson.get("totalBookableEquipmentCount").asInt());
        assertEquals(1, mgrAllJson.get("pendingBookingApprovalCount").asInt());

        // Lab Manager filtered to Dept B -> sees only eqB1, pending approvals = 0
        MvcResult mgrDeptB = mockMvc.perform(get("/api/dashboard/manager")
                        .param("departmentId", deptB.getId().toString())
                        .header("Authorization", tokenFor(manager)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode mgrDeptBJson = objectMapper.readTree(mgrDeptB.getResponse().getContentAsString());
        assertEquals(1, mgrDeptBJson.get("totalBookableEquipmentCount").asInt());
        assertEquals(0, mgrDeptBJson.get("pendingBookingApprovalCount").asInt());

        // Cross-institution department filter -> 403
        mockMvc.perform(get("/api/dashboard/manager")
                        .param("departmentId", otherDept.getId().toString())
                        .header("Authorization", tokenFor(manager)))
                .andExpect(status().isForbidden());

        // Department Head accessing own department -> 200, pendingBookingApprovals = null, departmentSharingRequests present
        MvcResult dhOk = mockMvc.perform(get("/api/dashboard/manager")
                        .header("Authorization", tokenFor(deptHeadA)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode dhJson = objectMapper.readTree(dhOk.getResponse().getContentAsString());
        assertEquals(1, dhJson.get("totalBookableEquipmentCount").asInt());
        assertTrue(dhJson.get("pendingBookingApprovals").isNull());
        assertTrue(dhJson.get("departmentSharingRequests").isArray());

        // Department Head trying to access Dept B -> 403
        mockMvc.perform(get("/api/dashboard/manager")
                        .param("departmentId", deptB.getId().toString())
                        .header("Authorization", tokenFor(deptHeadA)))
                .andExpect(status().isForbidden());

        // Verify cache keys exist independently per scope & role
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Kolkata"));
        String keyMgrAll = managerDashboardService.buildCacheKey(inst.getId(), null, Role.LAB_MANAGER, today.minusDays(29), today);
        String keyMgrB = managerDashboardService.buildCacheKey(inst.getId(), deptB.getId(), Role.LAB_MANAGER, today.minusDays(29), today);
        String keyDhA = managerDashboardService.buildCacheKey(inst.getId(), deptA.getId(), Role.DEPARTMENT_HEAD, today.minusDays(29), today);
        assertTrue(cacheService.containsValidKey(keyMgrAll));
        assertTrue(cacheService.containsValidKey(keyMgrB));
        assertTrue(cacheService.containsValidKey(keyDhA));
    }

    // -------------------------------------------------------------------------
    // TEST 5, 6, 7, 8, 9, 11: Institution Admin, System Admin Read-Only, Procurement, Lifecycle ROI, System Actions
    // -------------------------------------------------------------------------
    @Test
    void institutionDashboardProcurementLifecycleAndSystemMonitoring() throws Exception {
        Institution inst1 = createInst("T6Inst1");
        Institution inst2 = createInst("T6Inst2");
        Department dept1 = createDept(inst1, "Nano", new BigDecimal("60.00"));
        Department dept2 = createDept(inst1, "Optics", new BigDecimal("70.00"));
        EquipmentCategory cat1 = createCategory("Cryo");
        EquipmentCategory cat2 = createCategory("Laser");

        User instAdmin = createUser("ia1", Role.INSTITUTION_ADMINISTRATOR, inst1, null);
        User sysAdmin = createUser("sa1", Role.SYSTEM_ADMINISTRATOR, null, null);
        User dept2User = createUser("u2", Role.RESEARCHER_STUDENT, inst1, dept2);
        User pendingDhUser = createUser("dhCand", Role.RESEARCHER_STUDENT, inst1, dept1);
        User rejectDhUser = createUser("dhRej", Role.RESEARCHER_STUDENT, inst1, dept1);
        User targetUser = createUser("normalU", Role.LAB_TECHNICIAN, inst1, dept1);
        User otherInstUser = createUser("otherU", Role.RESEARCHER_STUDENT, inst2, null);

        // Snapshot for trend + lastUtilizationSnapshotDate
        UtilizationSnapshot snap = new UtilizationSnapshot();
        snap.setInstitution(inst1);
        snap.setDepartment(dept1);
        snap.setSnapshotDate(LocalDate.now(ZoneId.of("Asia/Kolkata")).minusDays(1));
        snap.setYearMonth(YearMonth.from(snap.getSnapshotDate()).toString());
        snap.setUsedHours(new BigDecimal("12.00"));
        snap.setAvailableHours(new BigDecimal("40.00"));
        snap.setUtilizationPercentage(new BigDecimal("30.00"));
        snap.setTargetPercentage(new BigDecimal("60.00"));
        createdSnapshotIds.add(snapshotRepository.save(snap).getId());

        // Equipment with purchase cost (ROI check) and equipment without purchase cost (null ROI check)
        Equipment eqRoi = createEquipment("ROI Cryostat", dept1, cat1, EquipmentStatus.AVAILABLE,
                LocalDate.now().minusYears(2), new BigDecimal("1000.00"));
        Equipment eqNoCost = createEquipment("ZeroCost Laser", dept1, cat2, EquipmentStatus.AVAILABLE,
                LocalDate.now().minusYears(1), null);

        LocalDateTime nowUtc = LocalDateTime.now(ZoneOffset.UTC);

        // Cross-department internal usage: dept2User books eqRoi owned by dept1 for 2 hours
        Booking crossB = createBooking(dept2User, eqRoi, nowUtc.minusDays(2).minusHours(2), nowUtc.minusDays(2), BookingStatus.COMPLETED);
        createUsageLog(crossB, nowUtc.minusDays(2).minusHours(2), nowUtc.minusDays(2));
        createUsageCharge(crossB, new BigDecimal("500.00"), ChargeType.INTERNAL);

        // Maintenance work order costing 400 (40% >= 30% of 1000 purchaseCost -> HIGH_MAINTENANCE!)
        // ROI = ((500 - 400) / 1000) * 100 = 10.00%
        WorkOrder wo = new WorkOrder();
        wo.setWorkOrderNumber("T6-WO-" + System.nanoTime());
        wo.setEquipment(eqRoi);
        wo.setCreatedBy(instAdmin);
        wo.setType(WorkOrderType.CORRECTIVE);
        wo.setStatus(WorkOrderStatus.COMPLETED);
        wo.setPriority(MaintenancePriority.HIGH);
        wo.setTitle("Cryo repair");
        wo.setActualStartAt(nowUtc.minusDays(4).minusHours(3));
        wo.setActualEndAt(nowUtc.minusDays(4));
        wo.setDowntimeStartAt(nowUtc.minusDays(4).minusHours(3));
        wo.setDowntimeEndAt(nowUtc.minusDays(4));
        wo.setActualCost(new BigDecimal("400.00"));
        createdWorkOrderIds.add(workOrderRepository.save(wo).getId());

        // HIGH_DEMAND category threshold check using 3 waitlists on cat2 + temporarily lower booking rate threshold if needed, OR waitlists >= 3 check
        for (int i = 0; i < 3; i++) {
            Waitlist wl = new Waitlist();
            wl.setUser(dept2User);
            wl.setEquipment(eqNoCost);
            wl.setRequestedStartTime(nowUtc.plusDays(1 + i));
            wl.setRequestedEndTime(nowUtc.plusDays(1 + i).plusHours(1));
            wl.setPurpose("Wait " + i);
            wl.setStatus(WaitlistStatus.WAITING);
            createdWaitlistIds.add(waitlistRepository.save(wl).getId());
        }

        // Failed notification delivery within last 7 days
        Notification notif = notificationService.notifyUser(
                targetUser, NotificationType.CALIBRATION_EXPIRED, "Alert", "Body", "SYSTEM", 99L);
        createdNotificationIds.add(notif.getId());
        NotificationDelivery del = new NotificationDelivery();
        del.setNotification(notif);
        del.setChannel(NotificationChannel.EMAIL);
        del.setStatus(DeliveryStatus.FAILED);
        del.setAttemptCount(2);
        del.setFailureReason("SMTP mock failure");
        del.setLastAttemptAt(nowUtc);
        deliveryRepository.save(del);

        // Pending Department Head role requests
        RoleRequest rrApprove = new RoleRequest();
        rrApprove.setUser(pendingDhUser);
        rrApprove.setRequestedRole(Role.DEPARTMENT_HEAD);
        rrApprove.setAssignedTo(instAdmin);
        rrApprove.setStatus("PENDING");
        createdRoleRequestIds.add(roleRequestRepository.save(rrApprove).getId());

        RoleRequest rrReject = new RoleRequest();
        rrReject.setUser(rejectDhUser);
        rrReject.setRequestedRole(Role.DEPARTMENT_HEAD);
        rrReject.setAssignedTo(instAdmin);
        rrReject.setStatus("PENDING");
        createdRoleRequestIds.add(roleRequestRepository.save(rrReject).getId());

        // 1) Unauthorized / cross-institution checks -> 403
        mockMvc.perform(get("/api/dashboard/institution").header("Authorization", tokenFor(dept2User)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/dashboard/institution")
                        .param("institutionId", inst2.getId().toString())
                        .header("Authorization", tokenFor(instAdmin)))
                .andExpect(status().isForbidden());

        // 2) Institution Admin dashboard -> readOnly=false, crossDepartmentSharingHours >= 2.0, snapshot trend present
        MvcResult instRes = mockMvc.perform(get("/api/dashboard/institution")
                        .header("Authorization", tokenFor(instAdmin)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode instJson = objectMapper.readTree(instRes.getResponse().getContentAsString());
        assertFalse(instJson.get("readOnly").asBoolean());
        assertTrue(instJson.get("crossDepartmentSharingHours").asDouble() >= 2.0);
        assertEquals(1, instJson.get("topDepartmentSharingPairs").size());
        assertEquals("SNAPSHOT", instJson.get("monthlyUtilizationTrends").get(0).get("source").asText());

        // 3) System Admin dashboard -> requires institutionId (400 if missing), readOnly=true when provided
        mockMvc.perform(get("/api/dashboard/institution").header("Authorization", tokenFor(sysAdmin)))
                .andExpect(status().isBadRequest());
        MvcResult sysInstRes = mockMvc.perform(get("/api/dashboard/institution")
                        .param("institutionId", inst1.getId().toString())
                        .header("Authorization", tokenFor(sysAdmin)))
                .andExpect(status().isOk())
                .andReturn();
        assertTrue(objectMapper.readTree(sysInstRes.getResponse().getContentAsString()).get("readOnly").asBoolean());

        // System Admin CANNOT mutate institution data via system endpoints -> 403
        mockMvc.perform(patch("/api/dashboard/institution/system/department-heads/" + rrApprove.getId() + "/approve")
                        .header("Authorization", tokenFor(sysAdmin)))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/dashboard/institution/system/users/" + targetUser.getId() + "/deactivate")
                        .header("Authorization", tokenFor(sysAdmin)))
                .andExpect(status().isForbidden());

        // 4) Procurement recommendations (HIGH_MAINTENANCE triggered on eqRoi, LOW_UTILIZATION triggered, configurable thresholds)
        MvcResult procRes = mockMvc.perform(get("/api/dashboard/institution/procurement")
                        .header("Authorization", tokenFor(instAdmin)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode procJson = objectMapper.readTree(procRes.getResponse().getContentAsString());
        List<String> codes = new ArrayList<>();
        procJson.get("recommendations").forEach(r -> codes.add(r.get("reasonCode").asText()));
        assertTrue(codes.contains("HIGH_MAINTENANCE"));
        assertTrue(codes.contains("LOW_UTILIZATION"));

        // Verify HIGH_DEMAND rule activates cleanly when booking rate >= threshold & >= 3 waitlists
        BigDecimal origRate = dashboardProperties.getProcurement().getHighDemandBookingRateThreshold();
        try {
            cacheService.clear();
            dashboardProperties.getProcurement().setHighDemandBookingRateThreshold(BigDecimal.ZERO);
            MvcResult procHdRes = mockMvc.perform(get("/api/dashboard/institution/procurement")
                            .header("Authorization", tokenFor(instAdmin)))
                    .andExpect(status().isOk())
                    .andReturn();
            List<String> hdCodes = new ArrayList<>();
            objectMapper.readTree(procHdRes.getResponse().getContentAsString())
                    .get("recommendations")
                    .forEach(r -> hdCodes.add(r.get("reasonCode").asText()));
            assertTrue(hdCodes.contains("HIGH_DEMAND"));
        } finally {
            dashboardProperties.getProcurement().setHighDemandBookingRateThreshold(origRate);
        }

        // 5) Lifecycle & ROI pagination + missing purchase cost -> null ROI
        MvcResult lifeRes = mockMvc.perform(get("/api/dashboard/institution/lifecycle")
                        .param("page", "0")
                        .param("size", "10")
                        .param("sortBy", "equipmentName")
                        .header("Authorization", tokenFor(instAdmin)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode content = objectMapper.readTree(lifeRes.getResponse().getContentAsString()).get("content");
        assertEquals(2, content.size());
        JsonNode roiNode = content.get(0);
        assertEquals("ROI Cryostat", roiNode.get("equipmentName").asText());
        assertEquals(10.00, roiNode.get("roiPercentage").asDouble(), 0.01);
        assertEquals(180L, roiNode.get("downtimeMinutes").asLong());
        assertEquals(1L, roiNode.get("workOrderCount").asLong());
        JsonNode zeroNode = content.get(1);
        assertEquals("ZeroCost Laser", zeroNode.get("equipmentName").asText());
        assertTrue(zeroNode.get("roiPercentage").isNull());

        // 6) System Monitoring + Approve/Reject Dept Head + Deactivate non-admin + Admin protection
        MvcResult sysMonRes = mockMvc.perform(get("/api/dashboard/institution/system")
                        .header("Authorization", tokenFor(instAdmin)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode sysMonJson = objectMapper.readTree(sysMonRes.getResponse().getContentAsString());
        assertEquals(1, sysMonJson.get("failedNotificationDeliveriesLast7Days").size());
        assertEquals(2, sysMonJson.get("pendingDepartmentHeadApprovals").size());
        assertEquals(snap.getSnapshotDate().toString(), sysMonJson.get("lastUtilizationSnapshotDate").asText());

        // Approve pending Dept Head
        mockMvc.perform(patch("/api/dashboard/institution/system/department-heads/" + rrApprove.getId() + "/approve")
                        .header("Authorization", tokenFor(instAdmin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));
        assertEquals(Role.DEPARTMENT_HEAD, userRepository.findById(pendingDhUser.getId()).orElseThrow().getRole());

        // Reject without reason -> 400; Reject with reason -> 200 + persisted reason
        mockMvc.perform(patch("/api/dashboard/institution/system/department-heads/" + rrReject.getId() + "/reject")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"   \"}")
                        .header("Authorization", tokenFor(instAdmin)))
                .andExpect(status().isBadRequest());

        mockMvc.perform(patch("/api/dashboard/institution/system/department-heads/" + rrReject.getId() + "/reject")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Incomplete department credentials\"}")
                        .header("Authorization", tokenFor(instAdmin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.rejectionReason").value("Incomplete department credentials"));

        // Deactivate non-admin user -> succeeds & blocks further JWT calls with 403
        mockMvc.perform(patch("/api/dashboard/institution/system/users/" + targetUser.getId() + "/deactivate")
                        .header("Authorization", tokenFor(instAdmin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false))
                .andExpect(jsonPath("$.status").value("INACTIVE"));

        mockMvc.perform(get("/api/notifications")
                        .header("Authorization", tokenFor(targetUser)))
                .andExpect(status().isForbidden());

        // Cannot deactivate admin or another institution's user -> 403
        mockMvc.perform(patch("/api/dashboard/institution/system/users/" + instAdmin.getId() + "/deactivate")
                        .header("Authorization", tokenFor(instAdmin)))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch("/api/dashboard/institution/system/users/" + otherInstUser.getId() + "/deactivate")
                        .header("Authorization", tokenFor(instAdmin)))
                .andExpect(status().isForbidden());
    }
}
