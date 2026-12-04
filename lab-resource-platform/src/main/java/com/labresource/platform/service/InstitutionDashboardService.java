package com.labresource.platform.service;

import com.labresource.platform.config.DashboardProperties;
import com.labresource.platform.config.FinanceProperties;
import com.labresource.platform.dto.*;
import com.labresource.platform.dto.InstitutionDashboardDTO.*;
import com.labresource.platform.dto.ManagerDashboardDTO.MaintenanceEquipmentSummaryDTO;
import com.labresource.platform.dto.ProcurementRecommendationsResponseDTO.*;
import com.labresource.platform.dto.SystemMonitoringDTO.*;
import com.labresource.platform.entity.*;
import com.labresource.platform.repository.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class InstitutionDashboardService {

    private static final List<WorkOrderStatus> ACTIVE_WO_STATUSES = List.of(
            WorkOrderStatus.OPEN,
            WorkOrderStatus.ASSIGNED,
            WorkOrderStatus.IN_PROGRESS
    );

    private final UserRepository userRepository;
    private final InstitutionRepository institutionRepository;
    private final DepartmentRepository departmentRepository;
    private final EquipmentRepository equipmentRepository;
    private final BookingRepository bookingRepository;
    private final UsageLogRepository usageLogRepository;
    private final UsageChargeRepository usageChargeRepository;
    private final WaitlistRepository waitlistRepository;
    private final WorkOrderRepository workOrderRepository;
    private final NotificationDeliveryRepository deliveryRepository;
    private final UtilizationSnapshotRepository snapshotRepository;
    private final UtilizationService utilizationService;
    private final SharingAnalyticsService sharingAnalyticsService;
    private final CostAnalyticsService costAnalyticsService;
    private final DepartmentBudgetService departmentBudgetService;
    private final InvoiceService invoiceService;
    private final CalibrationService calibrationService;
    private final RoleRequestService roleRequestService;
    private final RoleRequestRepository roleRequestRepository;
    private final DashboardCacheService cacheService;
    private final DashboardProperties dashboardProperties;
    private final FinanceProperties financeProperties;
    private final ZoneId platformTimeZone;

    public InstitutionDashboardService(
            UserRepository userRepository,
            InstitutionRepository institutionRepository,
            DepartmentRepository departmentRepository,
            EquipmentRepository equipmentRepository,
            BookingRepository bookingRepository,
            UsageLogRepository usageLogRepository,
            UsageChargeRepository usageChargeRepository,
            WaitlistRepository waitlistRepository,
            WorkOrderRepository workOrderRepository,
            NotificationDeliveryRepository deliveryRepository,
            UtilizationSnapshotRepository snapshotRepository,
            UtilizationService utilizationService,
            SharingAnalyticsService sharingAnalyticsService,
            CostAnalyticsService costAnalyticsService,
            DepartmentBudgetService departmentBudgetService,
            InvoiceService invoiceService,
            CalibrationService calibrationService,
            RoleRequestService roleRequestService,
            RoleRequestRepository roleRequestRepository,
            DashboardCacheService cacheService,
            DashboardProperties dashboardProperties,
            FinanceProperties financeProperties,
            ZoneId platformTimeZone) {
        this.userRepository = userRepository;
        this.institutionRepository = institutionRepository;
        this.departmentRepository = departmentRepository;
        this.equipmentRepository = equipmentRepository;
        this.bookingRepository = bookingRepository;
        this.usageLogRepository = usageLogRepository;
        this.usageChargeRepository = usageChargeRepository;
        this.waitlistRepository = waitlistRepository;
        this.workOrderRepository = workOrderRepository;
        this.deliveryRepository = deliveryRepository;
        this.snapshotRepository = snapshotRepository;
        this.utilizationService = utilizationService;
        this.sharingAnalyticsService = sharingAnalyticsService;
        this.costAnalyticsService = costAnalyticsService;
        this.departmentBudgetService = departmentBudgetService;
        this.invoiceService = invoiceService;
        this.calibrationService = calibrationService;
        this.roleRequestService = roleRequestService;
        this.roleRequestRepository = roleRequestRepository;
        this.cacheService = cacheService;
        this.dashboardProperties = dashboardProperties;
        this.financeProperties = financeProperties;
        this.platformTimeZone = platformTimeZone;
    }

    // =========================================================================
    // D. INSTITUTION ADMINISTRATOR DASHBOARD (2-minute cached)
    // =========================================================================

    @Transactional(readOnly = true)
    public InstitutionDashboardDTO getDashboard(
            String email,
            Long requestedInstitutionId,
            LocalDate fromDate,
            LocalDate toDate,
            Integer fiscalYear) {

        ResolvedScope scope = resolveAndAuthorizeInstitutionScope(email, requestedInstitutionId);
        LocalDate today = LocalDate.now(platformTimeZone);
        LocalDate effectiveTo = toDate != null ? toDate : today;
        LocalDate effectiveFrom = fromDate != null ? fromDate : effectiveTo.minusDays(29);
        if (effectiveFrom.isAfter(effectiveTo)) {
            throw new IllegalArgumentException("fromDate cannot be after toDate");
        }
        int effectiveFy = fiscalYear != null
                ? fiscalYear
                : financeProperties.resolveCurrentFiscalYear(today);

        String cacheKey = buildInstitutionCacheKey(
                scope.institution().getId(), scope.actor().getRole(), effectiveFrom, effectiveTo, effectiveFy);

        return cacheService.getOrCompute(cacheKey, () ->
                computeInstitutionDashboard(scope, effectiveFrom, effectiveTo, effectiveFy));
    }

    public String buildInstitutionCacheKey(
            Long institutionId,
            Role viewerRole,
            LocalDate fromDate,
            LocalDate toDate,
            int fiscalYear) {
        return "institution:" + institutionId
                + ":viewer:" + viewerRole.name()
                + ":from:" + fromDate
                + ":to:" + toDate
                + ":fy:" + fiscalYear;
    }

    private InstitutionDashboardDTO computeInstitutionDashboard(
            ResolvedScope scope,
            LocalDate fromDate,
            LocalDate toDate,
            int fiscalYear) {

        Institution institution = scope.institution();
        Long institutionId = institution.getId();

        List<Equipment> instEquipment = equipmentRepository
                .findByDepartment_Institution_IdOrderByNameAsc(institutionId);
        List<Department> departments = departmentRepository.findByInstitution_Id(institutionId);

        InstitutionDashboardDTO dto = new InstitutionDashboardDTO();
        dto.setInstitutionId(institutionId);
        dto.setInstitutionName(institution.getName());
        dto.setFromDate(fromDate);
        dto.setToDate(toDate);
        dto.setFiscalYear(fiscalYear);
        dto.setReadOnly(scope.readOnly());

        // 1. Department utilization against targets and utilization gaps
        dto.setDepartmentUtilization(buildDepartmentUtilization(departments, instEquipment, fromDate, toDate));

        // 2. Monthly utilization trends using existing snapshots (fallback to usage logs if empty)
        dto.setMonthlyUtilizationTrends(buildMonthlyTrends(institutionId, instEquipment, toDate));

        // 3. Idle equipment alerts
        dto.setIdleEquipmentAlerts(utilizationService.calculateIdleTimeForEquipment(instEquipment));

        // 4. Inter-institution sharing analytics
        InterInstitutionSharingSummaryDTO sharing = new InterInstitutionSharingSummaryDTO();
        sharing.setSummary(sharingAnalyticsService.getSummary(institutionId));
        sharing.setMonthlyTrend(sharingAnalyticsService.getTrend(institutionId));
        sharing.setPartners(sharingAnalyticsService.getPartners(institutionId));
        dto.setInterInstitutionSharingAnalytics(sharing);

        // 5. Cross-department sharing hours & 5 largest department sharing pairs
        computeCrossDepartmentSharing(institutionId, fromDate, toDate, dto);

        // 6. Cost and budget summary
        InstitutionCostBudgetSummaryDTO costBudget = new InstitutionCostBudgetSummaryDTO();
        costBudget.setCostSummary(costAnalyticsService.getEquipmentCostSummaryForInstitution(
                institutionId, fromDate, toDate));
        costBudget.setBudgetSummary(departmentBudgetService.getInstitutionBudgetSummaryForInstitution(
                institutionId, fiscalYear));
        costBudget.setFinancialSummary(invoiceService.getFinancialSummaryForInstitution(
                institutionId, fromDate, toDate));
        dto.setCostAndBudgetSummary(costBudget);

        return dto;
    }

    private List<DepartmentUtilizationTargetDTO> buildDepartmentUtilization(
            List<Department> departments,
            List<Equipment> instEquipment,
            LocalDate fromDate,
            LocalDate toDate) {

        Map<Long, DepartmentUtilizationDTO> utilMap = utilizationService
                .calculateDepartmentUtilizationForEquipment(instEquipment, fromDate, toDate)
                .stream()
                .collect(Collectors.toMap(DepartmentUtilizationDTO::getDepartmentId, d -> d));

        BigDecimal defaultTarget = dashboardProperties.getDefaultTargetUtilization();
        List<DepartmentUtilizationTargetDTO> results = new ArrayList<>();

        for (Department dept : departments) {
            DepartmentUtilizationDTO util = utilMap.get(dept.getId());
            BigDecimal used = util != null && util.getActualUsageHours() != null ? util.getActualUsageHours() : BigDecimal.ZERO;
            BigDecimal available = util != null && util.getAvailableHours() != null ? util.getAvailableHours() : BigDecimal.ZERO;
            BigDecimal pct = util != null && util.getUtilizationPercentage() != null
                    ? util.getUtilizationPercentage() : BigDecimal.ZERO;
            BigDecimal target = dept.getTargetUtilization() != null ? dept.getTargetUtilization() : defaultTarget;
            BigDecimal gap = pct.subtract(target).setScale(2, RoundingMode.HALF_UP);

            DepartmentUtilizationTargetDTO row = new DepartmentUtilizationTargetDTO();
            row.setDepartmentId(dept.getId());
            row.setDepartmentName(dept.getName());
            row.setUsedHours(used.setScale(2, RoundingMode.HALF_UP));
            row.setAvailableHours(available.setScale(2, RoundingMode.HALF_UP));
            row.setUtilizationPercentage(pct.setScale(2, RoundingMode.HALF_UP));
            row.setTargetUtilizationPercentage(target.setScale(2, RoundingMode.HALF_UP));
            row.setUtilizationGapPercentage(gap);
            row.setMeetingTarget(pct.compareTo(target) >= 0);
            results.add(row);
        }

        results.sort(Comparator.comparing(DepartmentUtilizationTargetDTO::getDepartmentName,
                Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)));
        return results;
    }

    private List<MonthlyUtilizationTrendDTO> buildMonthlyTrends(
            Long institutionId,
            List<Equipment> instEquipment,
            LocalDate anchorDate) {

        LocalDate sixMonthsAgo = anchorDate.minusMonths(5).withDayOfMonth(1);
        List<Object[]> snapshotRows = snapshotRepository
                .findMonthlyTrendsByInstitutionSince(institutionId, sixMonthsAgo);

        if (!snapshotRows.isEmpty()) {
            BigDecimal defaultTarget = dashboardProperties.getDefaultTargetUtilization();
            List<MonthlyUtilizationTrendDTO> trends = new ArrayList<>();
            for (Object[] row : snapshotRows) {
                String ym = (String) row[0];
                BigDecimal used = row[1] != null ? new BigDecimal(row[1].toString()) : BigDecimal.ZERO;
                BigDecimal available = row[2] != null ? new BigDecimal(row[2].toString()) : BigDecimal.ZERO;
                BigDecimal target = row[3] != null ? new BigDecimal(row[3].toString()) : defaultTarget;
                LocalDate snapDate = (LocalDate) row[4];

                BigDecimal pct = available.compareTo(BigDecimal.ZERO) > 0
                        ? used.multiply(BigDecimal.valueOf(100)).divide(available, 2, RoundingMode.HALF_UP)
                        : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

                MonthlyUtilizationTrendDTO trend = new MonthlyUtilizationTrendDTO();
                trend.setYearMonth(ym);
                trend.setUsedHours(used.setScale(2, RoundingMode.HALF_UP));
                trend.setAvailableHours(available.setScale(2, RoundingMode.HALF_UP));
                trend.setUtilizationPercentage(pct);
                trend.setTargetPercentage(target.setScale(2, RoundingMode.HALF_UP));
                trend.setSnapshotDate(snapDate);
                trend.setSource("SNAPSHOT");
                trends.add(trend);
            }
            return trends;
        }

        // Graceful fallback when no snapshots have been persisted yet
        if (instEquipment.isEmpty()) {
            return List.of();
        }
        List<MonthlyUtilizationTrendDTO> calculated = new ArrayList<>();
        BigDecimal defaultTarget = dashboardProperties.getDefaultTargetUtilization().setScale(2, RoundingMode.HALF_UP);
        YearMonth endYm = YearMonth.from(anchorDate);
        YearMonth startYm = endYm.minusMonths(5);

        for (YearMonth ym = startYm; !ym.isAfter(endYm); ym = ym.plusMonths(1)) {
            LocalDate mStart = ym.atDay(1);
            LocalDate mEnd = ym.equals(endYm) ? anchorDate : ym.atEndOfMonth();
            List<EquipmentUtilizationDTO> utils = utilizationService
                    .calculateEquipmentUtilizationForEquipment(instEquipment, mStart, mEnd);

            BigDecimal used = BigDecimal.ZERO;
            BigDecimal available = BigDecimal.ZERO;
            for (EquipmentUtilizationDTO u : utils) {
                if (u.getActualUsageHours() != null) used = used.add(u.getActualUsageHours());
                if (u.getAvailableHours() != null) available = available.add(u.getAvailableHours());
            }
            BigDecimal pct = available.compareTo(BigDecimal.ZERO) > 0
                    ? used.multiply(BigDecimal.valueOf(100)).divide(available, 2, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

            MonthlyUtilizationTrendDTO trend = new MonthlyUtilizationTrendDTO();
            trend.setYearMonth(ym.toString());
            trend.setUsedHours(used.setScale(2, RoundingMode.HALF_UP));
            trend.setAvailableHours(available.setScale(2, RoundingMode.HALF_UP));
            trend.setUtilizationPercentage(pct);
            trend.setTargetPercentage(defaultTarget);
            trend.setSnapshotDate(null);
            trend.setSource("CALCULATED_FROM_USAGE_LOGS");
            calculated.add(trend);
        }
        return calculated;
    }

    private void computeCrossDepartmentSharing(
            Long institutionId,
            LocalDate fromDate,
            LocalDate toDate,
            InstitutionDashboardDTO dto) {

        LocalDateTime startUtc = fromDate.atStartOfDay(platformTimeZone)
                .withZoneSameInstant(ZoneOffset.UTC)
                .toLocalDateTime();
        LocalDateTime endUtc = toDate.plusDays(1).atStartOfDay(platformTimeZone)
                .withZoneSameInstant(ZoneOffset.UTC)
                .toLocalDateTime();
        LocalDateTime nowUtc = LocalDateTime.now(ZoneOffset.UTC);

        List<UsageLog> crossDeptLogs = usageLogRepository
                .findCrossDepartmentInternalUsageLogs(institutionId, startUtc, endUtc);

        Map<String, PairAccum> pairs = new HashMap<>();
        long totalSeconds = 0L;

        for (UsageLog log : crossDeptLogs) {
            LocalDateTime rawStart = log.getActualStartTime();
            LocalDateTime rawEnd = log.getActualEndTime() != null ? log.getActualEndTime() : nowUtc;
            LocalDateTime s = rawStart.isBefore(startUtc) ? startUtc : rawStart;
            LocalDateTime e = rawEnd.isAfter(endUtc) ? endUtc : rawEnd;
            if (e.isAfter(nowUtc)) {
                e = nowUtc;
            }
            if (!e.isAfter(s)) {
                continue;
            }

            long seconds = ChronoUnit.SECONDS.between(s, e);
            totalSeconds += seconds;

            Department ownerDept = log.getEquipment().getDepartment();
            Department userDept = log.getUser().getDepartment();
            String pairKey = ownerDept.getId() + "->" + userDept.getId();

            PairAccum acc = pairs.computeIfAbsent(pairKey, k -> new PairAccum(ownerDept, userDept));
            acc.seconds += seconds;
            acc.sessions++;
        }

        dto.setCrossDepartmentSharingHours(BigDecimal.valueOf(totalSeconds)
                .divide(BigDecimal.valueOf(3600), 2, RoundingMode.HALF_UP));

        List<DepartmentSharingPairDTO> topPairs = pairs.values().stream()
                .sorted(Comparator.comparingLong((PairAccum p) -> p.seconds).reversed()
                        .thenComparing(p -> p.ownerDept.getName(), String.CASE_INSENSITIVE_ORDER))
                .limit(5)
                .map(p -> {
                    DepartmentSharingPairDTO row = new DepartmentSharingPairDTO();
                    row.setOwnerDepartmentId(p.ownerDept.getId());
                    row.setOwnerDepartmentName(p.ownerDept.getName());
                    row.setUserDepartmentId(p.userDept.getId());
                    row.setUserDepartmentName(p.userDept.getName());
                    row.setSharedHours(BigDecimal.valueOf(p.seconds)
                            .divide(BigDecimal.valueOf(3600), 2, RoundingMode.HALF_UP));
                    row.setUsageSessionCount(p.sessions);
                    return row;
                })
                .toList();
        dto.setTopDepartmentSharingPairs(topPairs);
    }

    // =========================================================================
    // E. PROCUREMENT RECOMMENDATIONS
    // =========================================================================

    @Transactional(readOnly = true)
    public ProcurementRecommendationsResponseDTO getProcurementRecommendations(
            String email,
            Long requestedInstitutionId) {

        ResolvedScope scope = resolveAndAuthorizeInstitutionScope(email, requestedInstitutionId);
        Long institutionId = scope.institution().getId();
        String cacheKey = "procurement:" + institutionId + ":viewer:" + scope.actor().getRole().name();

        return cacheService.getOrCompute(cacheKey, () -> computeProcurementRecommendations(scope));
    }

    private ProcurementRecommendationsResponseDTO computeProcurementRecommendations(ResolvedScope scope) {
        Institution inst = scope.institution();
        Long institutionId = inst.getId();
        LocalDate today = LocalDate.now(platformTimeZone);

        DashboardProperties.Procurement cfg = dashboardProperties.getProcurement();

        ProcurementRecommendationsResponseDTO response = new ProcurementRecommendationsResponseDTO();
        response.setInstitutionId(institutionId);
        response.setInstitutionName(inst.getName());
        response.setReadOnly(scope.readOnly());
        response.setEvaluatedAt(LocalDateTime.now(platformTimeZone));

        ThresholdsDTO thresholds = new ThresholdsDTO();
        thresholds.setHighDemandBookingRateThreshold(cfg.getHighDemandBookingRateThreshold());
        thresholds.setHighDemandMinWaitlistEntries(cfg.getHighDemandMinWaitlistEntries());
        thresholds.setHighDemandWindowDays(cfg.getHighDemandWindowDays());
        thresholds.setLowUtilizationThreshold(cfg.getLowUtilizationThreshold());
        thresholds.setLowUtilizationWindowDays(cfg.getLowUtilizationWindowDays());
        thresholds.setHighMaintenanceCostPercentageThreshold(cfg.getHighMaintenanceCostPercentageThreshold());
        thresholds.setHighMaintenanceWindowMonths(cfg.getHighMaintenanceWindowMonths());
        response.setThresholds(thresholds);

        List<Equipment> allEquipment = equipmentRepository
                .findByDepartment_Institution_IdOrderByNameAsc(institutionId);
        List<Equipment> activeEquipment = allEquipment.stream()
                .filter(e -> e.getStatus() != EquipmentStatus.RETIRED
                        && e.getStatus() != EquipmentStatus.OUT_OF_SERVICE)
                .toList();

        List<ProcurementRecommendationDTO> recs = new ArrayList<>();

        // Compute utilization metrics once over highDemandWindowDays & lowUtilizationWindowDays
        int highDemandDays = Math.max(cfg.getHighDemandWindowDays(), 1);
        int lowUtilDays = Math.max(cfg.getLowUtilizationWindowDays(), 1);

        LocalDate highDemandStart = today.minusDays(highDemandDays - 1L);
        List<EquipmentUtilizationDTO> highDemandUtils = utilizationService
                .calculateEquipmentUtilizationForEquipment(activeEquipment, highDemandStart, today);
        Map<Long, EquipmentUtilizationDTO> highDemandUtilMap = highDemandUtils.stream()
                .collect(Collectors.toMap(EquipmentUtilizationDTO::getEquipmentId, u -> u));

        Map<Long, EquipmentUtilizationDTO> lowUtilMap;
        if (lowUtilDays == highDemandDays) {
            lowUtilMap = highDemandUtilMap;
        } else {
            LocalDate lowUtilStart = today.minusDays(lowUtilDays - 1L);
            lowUtilMap = utilizationService
                    .calculateEquipmentUtilizationForEquipment(activeEquipment, lowUtilStart, today)
                    .stream()
                    .collect(Collectors.toMap(EquipmentUtilizationDTO::getEquipmentId, u -> u));
        }

        // Rule 1: HIGH_DEMAND per Category
        LocalDateTime waitlistSinceUtc = highDemandStart.atStartOfDay(platformTimeZone)
                .withZoneSameInstant(ZoneOffset.UTC)
                .toLocalDateTime();
        Map<Long, Long> waitlistByCategory = new HashMap<>();
        for (Object[] row : waitlistRepository.countWaitlistByCategoryForInstitutionSince(
                institutionId, waitlistSinceUtc)) {
            waitlistByCategory.put(((Number) row[0]).longValue(), ((Number) row[1]).longValue());
        }

        Map<Long, List<Equipment>> byCategory = activeEquipment.stream()
                .filter(e -> e.getCategory() != null)
                .collect(Collectors.groupingBy(e -> e.getCategory().getId()));

        for (Map.Entry<Long, List<Equipment>> entry : byCategory.entrySet()) {
            Long catId = entry.getKey();
            List<Equipment> catEquip = entry.getValue();
            String catName = catEquip.get(0).getCategory().getName();

            BigDecimal sumRates = BigDecimal.ZERO;
            int counted = 0;
            for (Equipment eq : catEquip) {
                EquipmentUtilizationDTO u = highDemandUtilMap.get(eq.getId());
                if (u != null && u.getAvailableHours() != null
                        && u.getAvailableHours().compareTo(BigDecimal.ZERO) > 0) {
                    BigDecimal bookedHours = u.getBookedHours() != null ? u.getBookedHours() : BigDecimal.ZERO;
                    BigDecimal bookingRate = bookedHours.multiply(BigDecimal.valueOf(100))
                            .divide(u.getAvailableHours(), 2, RoundingMode.HALF_UP);
                    sumRates = sumRates.add(bookingRate);
                    counted++;
                }
            }
            BigDecimal avgBookingRate = counted > 0
                    ? sumRates.divide(BigDecimal.valueOf(counted), 2, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            long waitlistCount = waitlistByCategory.getOrDefault(catId, 0L);

            if (avgBookingRate.compareTo(cfg.getHighDemandBookingRateThreshold()) >= 0
                    && waitlistCount >= cfg.getHighDemandMinWaitlistEntries()) {
                ProcurementRecommendationDTO rec = new ProcurementRecommendationDTO();
                rec.setReasonCode("HIGH_DEMAND");
                rec.setScopeType("CATEGORY");
                rec.setCategoryId(catId);
                rec.setCategoryName(catName);
                Map<String, Object> figures = new LinkedHashMap<>();
                figures.put("categoryAverageBookingRate", avgBookingRate);
                figures.put("waitlistEntries", waitlistCount);
                figures.put("windowDays", highDemandDays);
                figures.put("equipmentCount", catEquip.size());
                rec.setRelevantFigures(figures);
                rec.setSupportingDetails(String.format(
                        "Category '%s' reached %s%% average booking rate (>= %s%%) with %d waitlist entries (>= %d) in the last %d days.",
                        catName, avgBookingRate, cfg.getHighDemandBookingRateThreshold(),
                        waitlistCount, cfg.getHighDemandMinWaitlistEntries(), highDemandDays));
                recs.add(rec);
            }
        }

        // Rule 2: LOW_UTILIZATION per Equipment
        for (Equipment eq : activeEquipment) {
            EquipmentUtilizationDTO u = lowUtilMap.get(eq.getId());
            if (u == null || u.getAvailableHours() == null
                    || u.getAvailableHours().compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            BigDecimal utilPct = u.getUtilizationPercentage() != null
                    ? u.getUtilizationPercentage() : BigDecimal.ZERO;
            if (utilPct.compareTo(cfg.getLowUtilizationThreshold()) < 0) {
                ProcurementRecommendationDTO rec = new ProcurementRecommendationDTO();
                rec.setReasonCode("LOW_UTILIZATION");
                rec.setScopeType("EQUIPMENT");
                rec.setEquipmentId(eq.getId());
                rec.setEquipmentName(eq.getName());
                rec.setAssetTag(eq.getAssetTag());
                if (eq.getCategory() != null) {
                    rec.setCategoryId(eq.getCategory().getId());
                    rec.setCategoryName(eq.getCategory().getName());
                }
                if (eq.getDepartment() != null) {
                    rec.setDepartmentId(eq.getDepartment().getId());
                    rec.setDepartmentName(eq.getDepartment().getName());
                }
                Map<String, Object> figures = new LinkedHashMap<>();
                figures.put("utilizationPercentage", utilPct.setScale(2, RoundingMode.HALF_UP));
                figures.put("actualUsageHours", u.getActualUsageHours());
                figures.put("availableHours", u.getAvailableHours());
                figures.put("windowDays", lowUtilDays);
                rec.setRelevantFigures(figures);
                rec.setSupportingDetails(String.format(
                        "Equipment '%s' (%s) had %s%% utilization (< %s%%) over the last %d days.",
                        eq.getName(), eq.getAssetTag(), utilPct.setScale(2, RoundingMode.HALF_UP),
                        cfg.getLowUtilizationThreshold(), lowUtilDays));
                recs.add(rec);
            }
        }

        // Rule 3: HIGH_MAINTENANCE per Equipment (last 12 months)
        int maintMonths = Math.max(cfg.getHighMaintenanceWindowMonths(), 1);
        LocalDateTime maintSinceUtc = today.minusMonths(maintMonths).atStartOfDay(platformTimeZone)
                .withZoneSameInstant(ZoneOffset.UTC)
                .toLocalDateTime();
        Map<Long, BigDecimal> maintCostMap = new HashMap<>();
        for (Object[] row : workOrderRepository.sumCompletedMaintenanceCostByEquipmentSince(
                institutionId, maintSinceUtc)) {
            maintCostMap.put(((Number) row[0]).longValue(),
                    row[1] != null ? new BigDecimal(row[1].toString()) : BigDecimal.ZERO);
        }

        for (Equipment eq : allEquipment) {
            BigDecimal purchaseCost = eq.getPurchaseCost();
            if (purchaseCost == null || purchaseCost.compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }
            BigDecimal maintCost = maintCostMap.getOrDefault(eq.getId(), BigDecimal.ZERO)
                    .setScale(2, RoundingMode.HALF_UP);
            BigDecimal costRatioPct = maintCost.multiply(BigDecimal.valueOf(100))
                    .divide(purchaseCost, 2, RoundingMode.HALF_UP);
            if (costRatioPct.compareTo(cfg.getHighMaintenanceCostPercentageThreshold()) >= 0) {
                ProcurementRecommendationDTO rec = new ProcurementRecommendationDTO();
                rec.setReasonCode("HIGH_MAINTENANCE");
                rec.setScopeType("EQUIPMENT");
                rec.setEquipmentId(eq.getId());
                rec.setEquipmentName(eq.getName());
                rec.setAssetTag(eq.getAssetTag());
                if (eq.getCategory() != null) {
                    rec.setCategoryId(eq.getCategory().getId());
                    rec.setCategoryName(eq.getCategory().getName());
                }
                if (eq.getDepartment() != null) {
                    rec.setDepartmentId(eq.getDepartment().getId());
                    rec.setDepartmentName(eq.getDepartment().getName());
                }
                Map<String, Object> figures = new LinkedHashMap<>();
                figures.put("maintenanceCostLast12Months", maintCost);
                figures.put("purchaseCost", purchaseCost.setScale(2, RoundingMode.HALF_UP));
                figures.put("maintenanceToPurchasePercentage", costRatioPct);
                figures.put("windowMonths", maintMonths);
                figures.put("currency", financeProperties.getCurrency());
                rec.setRelevantFigures(figures);
                rec.setSupportingDetails(String.format(
                        "Equipment '%s' (%s) incurred %s %s in maintenance over the last %d months (%s%% of purchase cost %s >= %s%%).",
                        eq.getName(), eq.getAssetTag(), maintCost, financeProperties.getCurrency(),
                        maintMonths, costRatioPct, purchaseCost.setScale(2, RoundingMode.HALF_UP),
                        cfg.getHighMaintenanceCostPercentageThreshold()));
                recs.add(rec);
            }
        }

        response.setRecommendations(recs);
        return response;
    }

    // =========================================================================
    // F. EQUIPMENT LIFECYCLE AND ROI
    // =========================================================================

    @Transactional(readOnly = true)
    public Page<EquipmentLifecycleDTO> getEquipmentLifecycle(
            String email,
            Long requestedInstitutionId,
            Long departmentId,
            Long categoryId,
            EquipmentStatus status,
            String search,
            int page,
            int size,
            String sortBy,
            String sortDir) {

        ResolvedScope scope = resolveAndAuthorizeInstitutionScope(email, requestedInstitutionId);
        if (page < 0 || size < 1 || size > 100) {
            throw new IllegalArgumentException("Page must be >= 0 and size between 1 and 100");
        }
        Long institutionId = scope.institution().getId();

        if (departmentId != null) {
            Department dept = departmentRepository.findById(departmentId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Department not found"));
            if (dept.getInstitution() == null || !dept.getInstitution().getId().equals(institutionId)) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "Department does not belong to the selected institution");
            }
        }

        String keyword = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);
        List<Equipment> filteredEquipment = equipmentRepository
                .findByDepartment_Institution_IdOrderByNameAsc(institutionId)
                .stream()
                .filter(e -> departmentId == null
                        || (e.getDepartment() != null && departmentId.equals(e.getDepartment().getId())))
                .filter(e -> categoryId == null
                        || (e.getCategory() != null && categoryId.equals(e.getCategory().getId())))
                .filter(e -> status == null || e.getStatus() == status)
                .filter(e -> keyword.isEmpty()
                        || containsIgnoreCase(e.getName(), keyword)
                        || containsIgnoreCase(e.getAssetTag(), keyword)
                        || containsIgnoreCase(e.getModel(), keyword)
                        || containsIgnoreCase(e.getManufacturer(), keyword))
                .toList();

        Map<Long, CalibrationOverviewDTO> calMap = calibrationService.buildInstitutionOverviewList(institutionId)
                .stream()
                .collect(Collectors.toMap(CalibrationOverviewDTO::getEquipmentId, c -> c));

        Map<Long, Long> totalWoCountMap = new HashMap<>();
        for (Object[] row : workOrderRepository.countTotalWorkOrdersByEquipmentForInstitution(institutionId)) {
            totalWoCountMap.put(((Number) row[0]).longValue(), ((Number) row[1]).longValue());
        }

        Map<Long, BigDecimal> maintCostMap = new HashMap<>();
        Map<Long, Long> completedWoCountMap = new HashMap<>();
        for (Object[] row : workOrderRepository.sumCompletedMaintenanceCostByEquipmentForInstitution(institutionId)) {
            Long eqId = ((Number) row[0]).longValue();
            completedWoCountMap.put(eqId, row[1] != null ? ((Number) row[1]).longValue() : 0L);
            maintCostMap.put(eqId, row[2] != null ? new BigDecimal(row[2].toString()) : BigDecimal.ZERO);
        }

        Map<Long, BigDecimal> usageChargesMap = new HashMap<>();
        for (Object[] row : usageChargeRepository.sumNonCancelledAmountByEquipmentForInstitution(
                institutionId, ChargeStatus.CANCELLED)) {
            usageChargesMap.put(((Number) row[0]).longValue(),
                    row[1] != null ? new BigDecimal(row[1].toString()) : BigDecimal.ZERO);
        }

        LocalDateTime nowUtc = LocalDateTime.now(ZoneOffset.UTC);
        Map<Long, Long> downtimeMinutesMap = new HashMap<>();
        for (WorkOrder wo : workOrderRepository.findDowntimeWorkOrdersForInstitution(institutionId)) {
            Long eqId = wo.getEquipment().getId();
            LocalDateTime start = wo.getDowntimeStartAt();
            LocalDateTime end = wo.getDowntimeEndAt() != null ? wo.getDowntimeEndAt() : nowUtc;
            if (start != null && end.isAfter(start)) {
                downtimeMinutesMap.merge(eqId, Duration.between(start, end).toMinutes(), Long::sum);
            }
        }

        LocalDate today = LocalDate.now(platformTimeZone);
        String currency = financeProperties.getCurrency();

        List<EquipmentLifecycleDTO> rows = new ArrayList<>(filteredEquipment.size());
        for (Equipment eq : filteredEquipment) {
            Long eqId = eq.getId();
            EquipmentLifecycleDTO dto = new EquipmentLifecycleDTO();
            dto.setEquipmentId(eqId);
            dto.setEquipmentName(eq.getName());
            dto.setAssetTag(eq.getAssetTag());
            dto.setModel(eq.getModel());
            dto.setManufacturer(eq.getManufacturer());
            dto.setCurrentStatus(eq.getStatus());
            if (eq.getCategory() != null) {
                dto.setCategoryId(eq.getCategory().getId());
                dto.setCategoryName(eq.getCategory().getName());
            }
            if (eq.getDepartment() != null) {
                dto.setDepartmentId(eq.getDepartment().getId());
                dto.setDepartmentName(eq.getDepartment().getName());
            }

            // Age from purchase date
            LocalDate pDate = eq.getPurchaseDate();
            dto.setPurchaseDate(pDate);
            if (pDate != null) {
                long days = Math.max(ChronoUnit.DAYS.between(pDate, today), 0L);
                long months = Math.max(ChronoUnit.MONTHS.between(pDate, today), 0L);
                BigDecimal years = BigDecimal.valueOf(days)
                        .divide(BigDecimal.valueOf(365.25), 2, RoundingMode.HALF_UP);
                dto.setAgeDays(days);
                dto.setAgeMonths(months);
                dto.setAgeYears(years);
                Period p = pDate.isAfter(today) ? Period.ZERO : Period.between(pDate, today);
                dto.setEquipmentAgeLabel(String.format("%dy %dm", p.getYears(), p.getMonths()));
            }

            // Calibration state
            CalibrationOverviewDTO cal = calMap.get(eqId);
            dto.setLatestCalibrationStatus(cal != null && cal.getCalibrationStatus() != null
                    ? cal.getCalibrationStatus() : CalibrationStatus.NONE);
            if (cal != null) {
                dto.setLatestCalibrationDate(cal.getLatestCalibrationDate());
                dto.setNextCalibrationDueDate(cal.getNextDueDate());
            }

            // Work orders & downtime
            long woCount = totalWoCountMap.getOrDefault(eqId, 0L);
            long dtMins = downtimeMinutesMap.getOrDefault(eqId, 0L);
            dto.setWorkOrderCount(woCount);
            dto.setCompletedWorkOrderCount(completedWoCountMap.getOrDefault(eqId, 0L));
            dto.setDowntimeMinutes(dtMins);
            dto.setDowntimeHours(BigDecimal.valueOf(dtMins)
                    .divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP));

            // Costs & ROI
            BigDecimal purchaseCost = eq.getPurchaseCost() != null
                    ? eq.getPurchaseCost().setScale(2, RoundingMode.HALF_UP) : null;
            BigDecimal maintCost = maintCostMap.getOrDefault(eqId, BigDecimal.ZERO)
                    .setScale(2, RoundingMode.HALF_UP);
            BigDecimal usageCharges = usageChargesMap.getOrDefault(eqId, BigDecimal.ZERO)
                    .setScale(2, RoundingMode.HALF_UP);

            dto.setPurchaseCost(purchaseCost);
            dto.setMaintenanceCost(maintCost);
            dto.setUsageCharges(usageCharges);
            dto.setCurrency(currency);

            if (purchaseCost == null || purchaseCost.compareTo(BigDecimal.ZERO) <= 0) {
                dto.setRoiPercentage(null);
            } else {
                BigDecimal roi = usageCharges.subtract(maintCost)
                        .multiply(BigDecimal.valueOf(100))
                        .divide(purchaseCost, 2, RoundingMode.HALF_UP);
                dto.setRoiPercentage(roi);
            }

            rows.add(dto);
        }

        rows.sort(resolveLifecycleComparator(sortBy, sortDir));
        int fromIdx = Math.min(page * size, rows.size());
        int toIdx = Math.min(fromIdx + size, rows.size());
        return new PageImpl<>(rows.subList(fromIdx, toIdx), PageRequest.of(page, size), rows.size());
    }

    // =========================================================================
    // G. SYSTEM MONITORING AND USER MANAGEMENT
    // =========================================================================

    @Transactional(readOnly = true)
    public SystemMonitoringDTO getSystemMonitoring(String email, Long requestedInstitutionId) {
        ResolvedScope scope = resolveAndAuthorizeInstitutionScope(email, requestedInstitutionId);
        Institution inst = scope.institution();
        Long institutionId = inst.getId();

        SystemMonitoringDTO dto = new SystemMonitoringDTO();
        dto.setInstitutionId(institutionId);
        dto.setInstitutionName(inst.getName());
        dto.setReadOnly(scope.readOnly());
        dto.setLastUtilizationSnapshotDate(
                snapshotRepository.findMaxSnapshotDateByInstitutionId(institutionId).orElse(null));

        // 1. Institution users with role and status (no password/secrets)
        List<User> users = userRepository.findByInstitution_IdOrderByIdAsc(institutionId);
        long activeUsers = 0L;
        long inactiveUsers = 0L;
        List<InstitutionUserStatusDTO> userDTOs = new ArrayList<>(users.size());
        for (User u : users) {
            if (u.isActive()) activeUsers++;
            else inactiveUsers++;

            InstitutionUserStatusDTO uDto = new InstitutionUserStatusDTO();
            uDto.setId(u.getId());
            uDto.setFullName(u.getFullName());
            uDto.setEmail(u.getEmail());
            uDto.setRole(u.getRole() != null ? u.getRole().name() : null);
            if (u.getDepartment() != null) {
                uDto.setDepartmentId(u.getDepartment().getId());
                uDto.setDepartmentName(u.getDepartment().getName());
            }
            uDto.setActive(u.isActive());
            uDto.setStatus(u.isActive() ? "ACTIVE" : "INACTIVE");
            uDto.setCreatedAt(toPlatform(u.getCreatedAt()));
            uDto.setDeactivatedAt(toPlatform(u.getDeactivatedAt()));
            userDTOs.add(uDto);
        }
        dto.setUsers(userDTOs);

        // 2. Failed notification deliveries from the last 7 days
        LocalDateTime sevenDaysAgoUtc = LocalDateTime.now(ZoneOffset.UTC).minusDays(7);
        List<FailedNotificationDeliveryDTO> failedDeliveries = deliveryRepository
                .findFailedDeliveriesForInstitutionSince(institutionId, DeliveryStatus.FAILED, sevenDaysAgoUtc)
                .stream()
                .map(d -> {
                    FailedNotificationDeliveryDTO f = new FailedNotificationDeliveryDTO();
                    f.setDeliveryId(d.getId());
                    if (d.getNotification() != null) {
                        f.setNotificationId(d.getNotification().getId());
                        f.setNotificationTitle(d.getNotification().getTitle());
                        if (d.getNotification().getRecipient() != null) {
                            f.setRecipientId(d.getNotification().getRecipient().getId());
                            f.setRecipientName(d.getNotification().getRecipient().getFullName());
                            f.setRecipientEmail(d.getNotification().getRecipient().getEmail());
                        }
                    }
                    f.setChannel(d.getChannel() != null ? d.getChannel().name() : null);
                    f.setStatus(d.getStatus() != null ? d.getStatus().name() : null);
                    f.setAttemptCount(d.getAttemptCount());
                    f.setFailureReason(d.getFailureReason());
                    f.setLastAttemptAt(toPlatform(d.getLastAttemptAt()));
                    f.setUpdatedAt(toPlatform(d.getUpdatedAt()));
                    return f;
                })
                .toList();
        dto.setFailedNotificationDeliveriesLast7Days(failedDeliveries);

        // 3. Pending Department Head approvals
        List<RoleRequestResponse> pendingDeptHeads = roleRequestService
                .getPendingRequestsForInstitutionRole(institutionId, Role.DEPARTMENT_HEAD);
        dto.setPendingDepartmentHeadApprovals(pendingDeptHeads);

        // 4. Equipment under maintenance
        List<Equipment> underMaintEquipment = equipmentRepository
                .findByDepartment_Institution_IdAndStatusOrderByNameAsc(
                        institutionId, EquipmentStatus.UNDER_MAINTENANCE);
        dto.setEquipmentUnderMaintenance(buildMaintenanceSummaries(underMaintEquipment));

        // 5. System counts
        SystemCountsDTO counts = new SystemCountsDTO();
        counts.setTotalUsers(users.size());
        counts.setActiveUsers(activeUsers);
        counts.setInactiveUsers(inactiveUsers);
        counts.setTotalDepartments(departmentRepository.countByInstitution_Id(institutionId));

        Map<EquipmentStatus, Long> eqCounts = new EnumMap<>(EquipmentStatus.class);
        long totalEq = 0L;
        for (Object[] row : equipmentRepository.countGroupedByStatusForInstitution(institutionId)) {
            EquipmentStatus st = (EquipmentStatus) row[0];
            long c = ((Number) row[1]).longValue();
            eqCounts.put(st, c);
            totalEq += c;
        }
        counts.setTotalEquipment(totalEq);
        counts.setAvailableEquipment(eqCounts.getOrDefault(EquipmentStatus.AVAILABLE, 0L));
        counts.setBookedEquipment(eqCounts.getOrDefault(EquipmentStatus.BOOKED, 0L));
        counts.setUnderMaintenanceEquipment(eqCounts.getOrDefault(EquipmentStatus.UNDER_MAINTENANCE, 0L));
        counts.setOutOfServiceEquipment(eqCounts.getOrDefault(EquipmentStatus.OUT_OF_SERVICE, 0L));
        counts.setRetiredEquipment(eqCounts.getOrDefault(EquipmentStatus.RETIRED, 0L));

        Map<BookingStatus, Long> bookingCounts = new EnumMap<>(BookingStatus.class);
        long totalBookings = 0L;
        for (Object[] row : bookingRepository.countBookingsGroupedByStatusForInstitution(institutionId)) {
            BookingStatus st = (BookingStatus) row[0];
            long c = ((Number) row[1]).longValue();
            bookingCounts.put(st, c);
            totalBookings += c;
        }
        counts.setTotalBookings(totalBookings);
        counts.setPendingBookings(bookingCounts.getOrDefault(BookingStatus.PENDING, 0L));
        counts.setActiveBookings(
                bookingCounts.getOrDefault(BookingStatus.APPROVED, 0L)
                        + bookingCounts.getOrDefault(BookingStatus.IN_USE, 0L));

        List<Equipment> allInstEq = equipmentRepository
                .findByDepartment_Institution_IdOrderByNameAsc(institutionId);
        long openWo = 0L;
        if (!allInstEq.isEmpty()) {
            List<Long> eqIds = allInstEq.stream().map(Equipment::getId).toList();
            for (Object[] row : workOrderRepository.countGroupedByStatusForEquipmentIds(eqIds, ACTIVE_WO_STATUSES)) {
                openWo += ((Number) row[1]).longValue();
            }
        }
        counts.setOpenWorkOrders(openWo);
        counts.setPendingDepartmentHeadApprovalsCount(pendingDeptHeads.size());
        counts.setFailedNotificationDeliveriesLast7DaysCount(failedDeliveries.size());
        dto.setSystemCounts(counts);

        return dto;
    }

    @Transactional
    public RoleRequestResponse approveDepartmentHeadRequest(String email, Long requestId) {
        User admin = requireWritableInstitutionAdmin(email);
        RoleRequest req = validateDepartmentHeadRequestForInstitution(admin, requestId);
        RoleRequestResponse response = roleRequestService.reviewRequest(email, req.getId(), true, null);
        cacheService.invalidateInstitution(admin.getInstitution().getId());
        return response;
    }

    @Transactional
    public RoleRequestResponse rejectDepartmentHeadRequest(String email, Long requestId, String reason) {
        User admin = requireWritableInstitutionAdmin(email);
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("Rejection reason is required");
        }
        RoleRequest req = validateDepartmentHeadRequestForInstitution(admin, requestId);
        RoleRequestResponse response = roleRequestService.reviewRequest(email, req.getId(), false, reason.trim());
        cacheService.invalidateInstitution(admin.getInstitution().getId());
        return response;
    }

    @Transactional
    public InstitutionUserStatusDTO deactivateUser(String email, Long targetUserId) {
        User admin = requireWritableInstitutionAdmin(email);
        Long institutionId = admin.getInstitution().getId();

        User target = userRepository.findById(targetUserId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        if (target.getInstitution() == null || !target.getInstitution().getId().equals(institutionId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "You cannot deactivate a user belonging to another institution");
        }

        if (target.getRole() == Role.INSTITUTION_ADMINISTRATOR
                || target.getRole() == Role.SYSTEM_ADMINISTRATOR) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Administrator accounts cannot be deactivated");
        }

        if (target.getId().equals(admin.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "You cannot deactivate your own account");
        }

        if (target.isActive()) {
            target.setActive(false);
            target.setDeactivatedAt(LocalDateTime.now(ZoneOffset.UTC));
            target = userRepository.save(target);
        }

        cacheService.invalidateInstitution(institutionId);

        InstitutionUserStatusDTO dto = new InstitutionUserStatusDTO();
        dto.setId(target.getId());
        dto.setFullName(target.getFullName());
        dto.setEmail(target.getEmail());
        dto.setRole(target.getRole() != null ? target.getRole().name() : null);
        if (target.getDepartment() != null) {
            dto.setDepartmentId(target.getDepartment().getId());
            dto.setDepartmentName(target.getDepartment().getName());
        }
        dto.setActive(target.isActive());
        dto.setStatus(target.isActive() ? "ACTIVE" : "INACTIVE");
        dto.setCreatedAt(toPlatform(target.getCreatedAt()));
        dto.setDeactivatedAt(toPlatform(target.getDeactivatedAt()));
        return dto;
    }

    // =========================================================================
    // HELPERS & AUTHORIZATION
    // =========================================================================

    private RoleRequest validateDepartmentHeadRequestForInstitution(User admin, Long requestId) {
        RoleRequest req = roleRequestRepository.findById(requestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Role request not found"));
        if (req.getUser() == null
                || req.getUser().getInstitution() == null
                || !req.getUser().getInstitution().getId().equals(admin.getInstitution().getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "You cannot review role requests for another institution");
        }
        if (req.getRequestedRole() != Role.DEPARTMENT_HEAD) {
            throw new IllegalArgumentException(
                    "Only pending Department Head role requests can be managed from this endpoint");
        }
        return req;
    }

    private List<MaintenanceEquipmentSummaryDTO> buildMaintenanceSummaries(List<Equipment> underMaint) {
        if (underMaint.isEmpty()) {
            return List.of();
        }
        List<Long> eqIds = underMaint.stream().map(Equipment::getId).toList();
        Map<Long, WorkOrder> activeWoMap = new HashMap<>();
        for (WorkOrder wo : workOrderRepository.findByEquipment_IdInAndStatusInOrderByScheduledDateAscCreatedAtDesc(
                eqIds, List.of(WorkOrderStatus.IN_PROGRESS, WorkOrderStatus.ASSIGNED, WorkOrderStatus.OPEN))) {
            activeWoMap.putIfAbsent(wo.getEquipment().getId(), wo);
        }

        return underMaint.stream().map(eq -> {
            MaintenanceEquipmentSummaryDTO item = new MaintenanceEquipmentSummaryDTO();
            item.setEquipmentId(eq.getId());
            item.setEquipmentName(eq.getName());
            item.setAssetTag(eq.getAssetTag());
            if (eq.getDepartment() != null) {
                item.setDepartmentId(eq.getDepartment().getId());
                item.setDepartmentName(eq.getDepartment().getName());
            }
            WorkOrder wo = activeWoMap.get(eq.getId());
            if (wo != null) {
                item.setActiveWorkOrderId(wo.getId());
                item.setActiveWorkOrderNumber(wo.getWorkOrderNumber());
                item.setActiveWorkOrderStatus(wo.getStatus() != null ? wo.getStatus().name() : null);
                item.setWorkOrderTitle(wo.getTitle());
                if (wo.getAssignedTechnician() != null) {
                    item.setAssignedTechnicianName(wo.getAssignedTechnician().getFullName());
                }
                item.setActualStartAt(toPlatform(wo.getActualStartAt()));
                item.setExpectedEndAt(toPlatform(wo.getExpectedEndAt()));
            }
            return item;
        }).toList();
    }

    private ResolvedScope resolveAndAuthorizeInstitutionScope(String email, Long requestedInstitutionId) {
        if (email == null || email.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        User actor = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));
        if (!actor.isActive()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Your account has been deactivated");
        }

        Role role = actor.getRole();
        if (role == Role.INSTITUTION_ADMINISTRATOR) {
            if (actor.getInstitution() == null) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "Institution Administrator is not assigned to an institution");
            }
            Long ownInstId = actor.getInstitution().getId();
            if (requestedInstitutionId != null && !requestedInstitutionId.equals(ownInstId)) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "You cannot access another institution's dashboard");
            }
            return new ResolvedScope(actor, actor.getInstitution(), false);
        }

        if (role == Role.SYSTEM_ADMINISTRATOR) {
            if (requestedInstitutionId == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "institutionId parameter is required for System Administrators");
            }
            Institution targetInst = institutionRepository.findById(requestedInstitutionId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                            "Institution not found"));
            return new ResolvedScope(actor, targetInst, true);
        }

        throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                "Only Institution Administrators and System Administrators can access institution dashboards");
    }

    private User requireWritableInstitutionAdmin(String email) {
        if (email == null || email.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        User actor = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));
        if (!actor.isActive()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Your account has been deactivated");
        }
        if (actor.getRole() != Role.INSTITUTION_ADMINISTRATOR || actor.getInstitution() == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Only Institution Administrators can modify institution user or approval records");
        }
        return actor;
    }

    private Comparator<EquipmentLifecycleDTO> resolveLifecycleComparator(String sortBy, String sortDir) {
        boolean desc = "desc".equalsIgnoreCase(sortDir);
        String key = sortBy == null ? "equipmentName" : sortBy;
        Comparator<EquipmentLifecycleDTO> cmp = switch (key) {
            case "roiPercentage" -> Comparator.comparing(EquipmentLifecycleDTO::getRoiPercentage,
                    Comparator.nullsLast(Comparator.naturalOrder()));
            case "purchaseCost" -> Comparator.comparing(EquipmentLifecycleDTO::getPurchaseCost,
                    Comparator.nullsLast(Comparator.naturalOrder()));
            case "maintenanceCost" -> Comparator.comparing(EquipmentLifecycleDTO::getMaintenanceCost,
                    Comparator.nullsLast(Comparator.naturalOrder()));
            case "usageCharges" -> Comparator.comparing(EquipmentLifecycleDTO::getUsageCharges,
                    Comparator.nullsLast(Comparator.naturalOrder()));
            case "workOrderCount" -> Comparator.comparingLong(EquipmentLifecycleDTO::getWorkOrderCount);
            case "downtimeMinutes" -> Comparator.comparingLong(EquipmentLifecycleDTO::getDowntimeMinutes);
            case "ageDays" -> Comparator.comparing(EquipmentLifecycleDTO::getAgeDays,
                    Comparator.nullsLast(Comparator.naturalOrder()));
            default -> Comparator.comparing(EquipmentLifecycleDTO::getEquipmentName,
                    Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER));
        };
        return desc ? cmp.reversed() : cmp;
    }

    private boolean containsIgnoreCase(String value, String needle) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(needle);
    }

    private LocalDateTime toPlatform(LocalDateTime utcTime) {
        if (utcTime == null) {
            return null;
        }
        return utcTime.atZone(ZoneOffset.UTC)
                .withZoneSameInstant(platformTimeZone)
                .toLocalDateTime();
    }

    private record ResolvedScope(User actor, Institution institution, boolean readOnly) {
    }

    private static final class PairAccum {
        final Department ownerDept;
        final Department userDept;
        long seconds;
        long sessions;

        PairAccum(Department ownerDept, Department userDept) {
            this.ownerDept = ownerDept;
            this.userDept = userDept;
        }
    }
}
