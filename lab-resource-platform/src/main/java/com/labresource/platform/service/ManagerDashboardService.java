package com.labresource.platform.service;

import com.labresource.platform.config.DashboardProperties;
import com.labresource.platform.dto.*;
import com.labresource.platform.dto.InstitutionDashboardDTO.DepartmentUtilizationTargetDTO;
import com.labresource.platform.dto.ManagerDashboardDTO.*;
import com.labresource.platform.dto.ResearcherDashboardDTO.DashboardBookingItemDTO;
import com.labresource.platform.entity.*;
import com.labresource.platform.repository.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.*;
import java.util.*;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class ManagerDashboardService {

    private static final List<WorkOrderStatus> ACTIVE_WO_STATUSES = List.of(
            WorkOrderStatus.OPEN,
            WorkOrderStatus.ASSIGNED,
            WorkOrderStatus.IN_PROGRESS
    );

    private final UserRepository userRepository;
    private final DepartmentRepository departmentRepository;
    private final EquipmentRepository equipmentRepository;
    private final BookingRepository bookingRepository;
    private final WaitlistRepository waitlistRepository;
    private final WorkOrderRepository workOrderRepository;
    private final PreventiveMaintenanceScheduleRepository preventiveScheduleRepository;
    private final InstitutionSharingRequestRepository institutionSharingRequestRepository;
    private final SharingAccessRequestRepository sharingAccessRequestRepository;
    private final UtilizationService utilizationService;
    private final CalibrationService calibrationService;
    private final DashboardCacheService cacheService;
    private final DashboardProperties dashboardProperties;
    private final ZoneId platformTimeZone;

    public ManagerDashboardService(
            UserRepository userRepository,
            DepartmentRepository departmentRepository,
            EquipmentRepository equipmentRepository,
            BookingRepository bookingRepository,
            WaitlistRepository waitlistRepository,
            WorkOrderRepository workOrderRepository,
            PreventiveMaintenanceScheduleRepository preventiveScheduleRepository,
            InstitutionSharingRequestRepository institutionSharingRequestRepository,
            SharingAccessRequestRepository sharingAccessRequestRepository,
            UtilizationService utilizationService,
            CalibrationService calibrationService,
            DashboardCacheService cacheService,
            DashboardProperties dashboardProperties,
            ZoneId platformTimeZone) {
        this.userRepository = userRepository;
        this.departmentRepository = departmentRepository;
        this.equipmentRepository = equipmentRepository;
        this.bookingRepository = bookingRepository;
        this.waitlistRepository = waitlistRepository;
        this.workOrderRepository = workOrderRepository;
        this.preventiveScheduleRepository = preventiveScheduleRepository;
        this.institutionSharingRequestRepository = institutionSharingRequestRepository;
        this.sharingAccessRequestRepository = sharingAccessRequestRepository;
        this.utilizationService = utilizationService;
        this.calibrationService = calibrationService;
        this.cacheService = cacheService;
        this.dashboardProperties = dashboardProperties;
        this.platformTimeZone = platformTimeZone;
    }

    public ManagerDashboardDTO getDashboard(
            String email,
            Long requestedDepartmentId,
            LocalDate fromDate,
            LocalDate toDate) {

        User user = requireAuthorizedUser(email);
        Long institutionId = user.getInstitution().getId();

        // Authorization and scope validation ALWAYS execute BEFORE cache lookup
        Department scopedDepartment = resolveAndAuthorizeDepartmentScope(user, institutionId, requestedDepartmentId);
        Long scopedDepartmentId = scopedDepartment != null ? scopedDepartment.getId() : null;

        LocalDate today = LocalDate.now(platformTimeZone);
        LocalDate effectiveTo = toDate != null ? toDate : today;
        LocalDate effectiveFrom = fromDate != null ? fromDate : effectiveTo.minusDays(29);
        if (effectiveFrom.isAfter(effectiveTo)) {
            throw new IllegalArgumentException("fromDate cannot be after toDate");
        }

        String cacheKey = buildCacheKey(institutionId, scopedDepartmentId, user.getRole(), effectiveFrom, effectiveTo);
        return cacheService.getOrCompute(cacheKey, () ->
                computeDashboard(user, scopedDepartment, effectiveFrom, effectiveTo));
    }

    public String buildCacheKey(
            Long institutionId,
            Long departmentId,
            Role role,
            LocalDate fromDate,
            LocalDate toDate) {
        return "manager:" + institutionId
                + ":dept:" + (departmentId == null ? "ALL" : departmentId)
                + ":role:" + role.name()
                + ":from:" + fromDate
                + ":to:" + toDate;
    }

    private ManagerDashboardDTO computeDashboard(
            User user,
            Department scopedDepartment,
            LocalDate fromDate,
            LocalDate toDate) {

        Long institutionId = user.getInstitution().getId();
        Long scopedDepartmentId = scopedDepartment != null ? scopedDepartment.getId() : null;

        List<Equipment> scopedEquipment = scopedDepartmentId != null
                ? equipmentRepository.findByDepartment_IdOrderByNameAsc(scopedDepartmentId)
                : equipmentRepository.findByDepartment_Institution_IdOrderByNameAsc(institutionId);

        List<Long> equipmentIds = scopedEquipment.stream().map(Equipment::getId).toList();

        LocalDateTime startUtc = fromDate.atStartOfDay(platformTimeZone)
                .withZoneSameInstant(ZoneOffset.UTC)
                .toLocalDateTime();
        LocalDateTime endUtc = toDate.plusDays(1).atStartOfDay(platformTimeZone)
                .withZoneSameInstant(ZoneOffset.UTC)
                .toLocalDateTime();

        ManagerDashboardDTO dto = new ManagerDashboardDTO();
        dto.setRole(user.getRole().name());
        dto.setInstitutionId(institutionId);
        dto.setInstitutionName(user.getInstitution().getName());
        if (scopedDepartment != null) {
            dto.setDepartmentId(scopedDepartment.getId());
            dto.setDepartmentName(scopedDepartment.getName());
        }
        dto.setFromDate(fromDate);
        dto.setToDate(toDate);

        // 1. Utilization against target + heatmap (reusing UtilizationService bulk methods)
        dto.setUtilizationAgainstTarget(buildUtilizationAgainstTarget(
                institutionId, scopedDepartment, scopedEquipment, fromDate, toDate));
        dto.setUtilizationHeatmap(utilizationService.calculateEquipmentHeatmapForEquipment(
                scopedEquipment, fromDate, toDate));

        // 2. Booking adoption & No-show rate & High demand equipment
        List<Equipment> bookableEquipment = scopedEquipment.stream()
                .filter(e -> e.getStatus() != EquipmentStatus.RETIRED
                        && e.getStatus() != EquipmentStatus.OUT_OF_SERVICE)
                .toList();
        long bookableCount = bookableEquipment.size();
        dto.setTotalBookableEquipmentCount(bookableCount);

        if (equipmentIds.isEmpty()) {
            dto.setEquipmentWithBookingsCount(0L);
            dto.setBookingAdoptionPercentage(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
            dto.setNoShowCount(0L);
            dto.setTotalEvaluatedBookingsCount(0L);
            dto.setNoShowRate(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
            dto.setHighDemandEquipment(List.of());
            dto.setOpenWorkOrdersByStatus(defaultOpenWoMap());
            dto.setTotalOpenWorkOrders(0L);
            dto.setEquipmentUnderMaintenance(List.of());
        } else {
            List<Long> bookableIds = bookableEquipment.stream().map(Equipment::getId).toList();
            List<Long> adoptedIds = bookableIds.isEmpty()
                    ? List.of()
                    : bookingRepository.findDistinctBookedEquipmentIdsInWindow(
                            bookableIds, startUtc, endUtc,
                            List.of(BookingStatus.CANCELLED, BookingStatus.REJECTED));
            dto.setEquipmentWithBookingsCount(adoptedIds.size());
            dto.setBookingAdoptionPercentage(bookableCount == 0
                    ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                    : BigDecimal.valueOf(adoptedIds.size() * 100.0 / bookableCount)
                            .setScale(2, RoundingMode.HALF_UP));

            // No-show rate
            long noShowCount = 0L;
            long evaluatedCount = 0L;
            for (Object[] row : bookingRepository.countBookingsGroupedByStatusForEquipmentIdsInWindow(
                    equipmentIds, startUtc, endUtc)) {
                BookingStatus st = (BookingStatus) row[0];
                long c = ((Number) row[1]).longValue();
                if (st != BookingStatus.CANCELLED && st != BookingStatus.REJECTED) {
                    evaluatedCount += c;
                }
                if (st == BookingStatus.NO_SHOW) {
                    noShowCount = c;
                }
            }
            dto.setNoShowCount(noShowCount);
            dto.setTotalEvaluatedBookingsCount(evaluatedCount);
            dto.setNoShowRate(evaluatedCount == 0
                    ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                    : BigDecimal.valueOf(noShowCount * 100.0 / evaluatedCount)
                            .setScale(2, RoundingMode.HALF_UP));

            // High-demand equipment
            dto.setHighDemandEquipment(buildHighDemandEquipment(scopedEquipment, equipmentIds, startUtc, endUtc));

            // Open work orders grouped by status
            Map<String, Long> openWoMap = defaultOpenWoMap();
            long totalOpen = 0L;
            for (Object[] row : workOrderRepository.countGroupedByStatusForEquipmentIds(equipmentIds, ACTIVE_WO_STATUSES)) {
                WorkOrderStatus st = (WorkOrderStatus) row[0];
                long c = ((Number) row[1]).longValue();
                openWoMap.put(st.name(), c);
                totalOpen += c;
            }
            dto.setOpenWorkOrdersByStatus(openWoMap);
            dto.setTotalOpenWorkOrders(totalOpen);

            // Equipment currently under maintenance
            dto.setEquipmentUnderMaintenance(buildUnderMaintenanceList(scopedEquipment));
        }

        // 3. Preventive schedules due soon & overdue
        dto.setPreventiveSchedules(buildPreventiveSchedulesOverview(institutionId, scopedDepartmentId));

        // 4. Calibration overview counts (reusing CalibrationService)
        dto.setCalibrationOverviewCounts(buildCalibrationCounts(institutionId, scopedDepartmentId, dto));

        // 5. Role-specific sections
        if (user.getRole() == Role.LAB_MANAGER) {
            List<Booking> pendingBookings = equipmentIds.isEmpty()
                    ? List.of()
                    : bookingRepository.findPendingBookingsForEquipmentIds(equipmentIds);
            dto.setPendingBookingApprovals(pendingBookings.stream().map(this::toBookingItem).toList());
            dto.setPendingBookingApprovalCount((long) pendingBookings.size());
            dto.setDepartmentSharingRequests(null);
        } else {
            // DEPARTMENT_HEAD: read-only department sharing requests, never manager approvals
            dto.setPendingBookingApprovals(null);
            dto.setPendingBookingApprovalCount(null);
            dto.setDepartmentSharingRequests(buildDepartmentSharingRequests(scopedDepartmentId));
        }

        return dto;
    }

    private UtilizationTargetSummaryDTO buildUtilizationAgainstTarget(
            Long institutionId,
            Department scopedDepartment,
            List<Equipment> scopedEquipment,
            LocalDate fromDate,
            LocalDate toDate) {

        List<Department> scopedDepartments = scopedDepartment != null
                ? List.of(scopedDepartment)
                : departmentRepository.findByInstitution_Id(institutionId);

        Map<Long, DepartmentUtilizationDTO> deptUtilById = utilizationService
                .calculateDepartmentUtilizationForEquipment(scopedEquipment, fromDate, toDate)
                .stream()
                .collect(Collectors.toMap(DepartmentUtilizationDTO::getDepartmentId, d -> d));

        BigDecimal defaultTarget = dashboardProperties.getDefaultTargetUtilization();
        List<DepartmentUtilizationTargetDTO> breakdown = new ArrayList<>();
        BigDecimal totalUsed = BigDecimal.ZERO;
        BigDecimal totalAvailable = BigDecimal.ZERO;
        BigDecimal weightedTargetSum = BigDecimal.ZERO;
        long deptCount = 0L;

        for (Department dept : scopedDepartments) {
            DepartmentUtilizationDTO util = deptUtilById.get(dept.getId());
            BigDecimal used = util != null && util.getActualUsageHours() != null ? util.getActualUsageHours() : BigDecimal.ZERO;
            BigDecimal available = util != null && util.getAvailableHours() != null ? util.getAvailableHours() : BigDecimal.ZERO;
            BigDecimal pct = util != null && util.getUtilizationPercentage() != null
                    ? util.getUtilizationPercentage() : BigDecimal.ZERO;
            BigDecimal target = dept.getTargetUtilization() != null
                    ? dept.getTargetUtilization() : defaultTarget;
            BigDecimal gap = pct.subtract(target).setScale(2, RoundingMode.HALF_UP);

            DepartmentUtilizationTargetDTO item = new DepartmentUtilizationTargetDTO();
            item.setDepartmentId(dept.getId());
            item.setDepartmentName(dept.getName());
            item.setUsedHours(used.setScale(2, RoundingMode.HALF_UP));
            item.setAvailableHours(available.setScale(2, RoundingMode.HALF_UP));
            item.setUtilizationPercentage(pct.setScale(2, RoundingMode.HALF_UP));
            item.setTargetUtilizationPercentage(target.setScale(2, RoundingMode.HALF_UP));
            item.setUtilizationGapPercentage(gap);
            item.setMeetingTarget(pct.compareTo(target) >= 0);
            breakdown.add(item);

            totalUsed = totalUsed.add(used);
            totalAvailable = totalAvailable.add(available);
            weightedTargetSum = weightedTargetSum.add(target);
            deptCount++;
        }

        BigDecimal actualPct = totalAvailable.compareTo(BigDecimal.ZERO) > 0
                ? totalUsed.multiply(BigDecimal.valueOf(100)).divide(totalAvailable, 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal effectiveTarget = scopedDepartment != null && scopedDepartment.getTargetUtilization() != null
                ? scopedDepartment.getTargetUtilization().setScale(2, RoundingMode.HALF_UP)
                : (deptCount > 0
                        ? weightedTargetSum.divide(BigDecimal.valueOf(deptCount), 2, RoundingMode.HALF_UP)
                        : defaultTarget.setScale(2, RoundingMode.HALF_UP));

        UtilizationTargetSummaryDTO summary = new UtilizationTargetSummaryDTO();
        summary.setTotalUsedHours(totalUsed.setScale(2, RoundingMode.HALF_UP));
        summary.setTotalAvailableHours(totalAvailable.setScale(2, RoundingMode.HALF_UP));
        summary.setActualUtilizationPercentage(actualPct);
        summary.setTargetUtilizationPercentage(effectiveTarget);
        summary.setGapPercentage(actualPct.subtract(effectiveTarget).setScale(2, RoundingMode.HALF_UP));
        summary.setMeetingTarget(actualPct.compareTo(effectiveTarget) >= 0);
        summary.setDepartmentBreakdown(breakdown);
        return summary;
    }

    private List<HighDemandEquipmentDTO> buildHighDemandEquipment(
            List<Equipment> scopedEquipment,
            List<Long> equipmentIds,
            LocalDateTime startUtc,
            LocalDateTime endUtc) {

        List<BookingStatus> demandStatuses = List.of(
                BookingStatus.PENDING, BookingStatus.APPROVED, BookingStatus.IN_USE, BookingStatus.COMPLETED);

        Map<Long, Long> bookingCounts = new HashMap<>();
        for (Object[] row : bookingRepository.countBookingsByEquipmentIdsInWindow(
                equipmentIds, startUtc, endUtc, demandStatuses)) {
            bookingCounts.put(((Number) row[0]).longValue(), ((Number) row[1]).longValue());
        }

        Map<Long, Long> waitlistCounts = new HashMap<>();
        for (Object[] row : waitlistRepository.countWaitlistByEquipmentIdsSince(equipmentIds, startUtc)) {
            waitlistCounts.put(((Number) row[0]).longValue(), ((Number) row[1]).longValue());
        }

        return scopedEquipment.stream()
                .map(eq -> {
                    long bCount = bookingCounts.getOrDefault(eq.getId(), 0L);
                    long wCount = waitlistCounts.getOrDefault(eq.getId(), 0L);
                    HighDemandEquipmentDTO item = new HighDemandEquipmentDTO();
                    item.setEquipmentId(eq.getId());
                    item.setEquipmentName(eq.getName());
                    item.setAssetTag(eq.getAssetTag());
                    if (eq.getDepartment() != null) {
                        item.setDepartmentName(eq.getDepartment().getName());
                    }
                    if (eq.getCategory() != null) {
                        item.setCategoryName(eq.getCategory().getName());
                    }
                    item.setBookingCount(bCount);
                    item.setWaitlistCount(wCount);
                    String level = (bCount >= 10 || wCount >= 3) ? "HIGH"
                            : (bCount >= 5 || wCount >= 1) ? "MEDIUM" : "LOW";
                    item.setDemandLevel(level);
                    return item;
                })
                .filter(item -> item.getBookingCount() > 0 || item.getWaitlistCount() > 0)
                .sorted(Comparator
                        .comparingLong((HighDemandEquipmentDTO d) -> d.getBookingCount() + d.getWaitlistCount())
                        .reversed()
                        .thenComparing(HighDemandEquipmentDTO::getBookingCount, Comparator.reverseOrder()))
                .limit(10)
                .toList();
    }

    private List<MaintenanceEquipmentSummaryDTO> buildUnderMaintenanceList(List<Equipment> scopedEquipment) {
        List<Equipment> underMaint = scopedEquipment.stream()
                .filter(e -> e.getStatus() == EquipmentStatus.UNDER_MAINTENANCE)
                .toList();
        if (underMaint.isEmpty()) {
            return List.of();
        }
        List<Long> maintIds = underMaint.stream().map(Equipment::getId).toList();
        Map<Long, WorkOrder> activeWoMap = new HashMap<>();
        for (WorkOrder wo : workOrderRepository.findByEquipment_IdInAndStatusInOrderByScheduledDateAscCreatedAtDesc(
                maintIds, List.of(WorkOrderStatus.IN_PROGRESS, WorkOrderStatus.ASSIGNED, WorkOrderStatus.OPEN))) {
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

    private PreventiveScheduleOverviewDTO buildPreventiveSchedulesOverview(
            Long institutionId,
            Long scopedDepartmentId) {

        LocalDate today = LocalDate.now(platformTimeZone);
        List<PreventiveMaintenanceSchedule> activeSchedules = preventiveScheduleRepository
                .findByEquipment_Department_Institution_IdAndStatusOrderByNextDueDateAsc(
                        institutionId, PreventiveMaintenanceScheduleStatus.ACTIVE);

        List<PreventiveScheduleItemDTO> overdue = new ArrayList<>();
        List<PreventiveScheduleItemDTO> dueSoon = new ArrayList<>();

        for (PreventiveMaintenanceSchedule sch : activeSchedules) {
            if (scopedDepartmentId != null
                    && (sch.getEquipment() == null
                    || sch.getEquipment().getDepartment() == null
                    || !scopedDepartmentId.equals(sch.getEquipment().getDepartment().getId()))) {
                continue;
            }
            LocalDate dueDate = sch.getNextDueDate();
            if (dueDate == null) {
                continue;
            }
            if (dueDate.isBefore(today)) {
                overdue.add(toScheduleItem(sch, "OVERDUE"));
            } else if (!dueDate.isAfter(today.plusDays(7))) {
                dueSoon.add(toScheduleItem(sch, "DUE_SOON"));
            }
        }

        PreventiveScheduleOverviewDTO overview = new PreventiveScheduleOverviewDTO();
        overview.setOverdueCount(overdue.size());
        overview.setDueSoonCount(dueSoon.size());
        overview.setOverdueSchedules(overdue);
        overview.setDueSoonSchedules(dueSoon);
        return overview;
    }

    private PreventiveScheduleItemDTO toScheduleItem(PreventiveMaintenanceSchedule sch, String condition) {
        PreventiveScheduleItemDTO dto = new PreventiveScheduleItemDTO();
        dto.setScheduleId(sch.getId());
        if (sch.getEquipment() != null) {
            dto.setEquipmentId(sch.getEquipment().getId());
            dto.setEquipmentName(sch.getEquipment().getName());
            dto.setAssetTag(sch.getEquipment().getAssetTag());
            if (sch.getEquipment().getDepartment() != null) {
                dto.setDepartmentName(sch.getEquipment().getDepartment().getName());
            }
        }
        dto.setTitle(sch.getTitle());
        dto.setNextDueDate(sch.getNextDueDate());
        dto.setCondition(condition);
        return dto;
    }

    private Map<String, Long> buildCalibrationCounts(
            Long institutionId,
            Long scopedDepartmentId,
            ManagerDashboardDTO parent) {

        Map<String, Long> counts = new LinkedHashMap<>();
        for (CalibrationStatus st : CalibrationStatus.values()) {
            counts.put(st.name(), 0L);
        }

        List<CalibrationOverviewDTO> items = calibrationService.buildInstitutionOverviewList(institutionId)
                .stream()
                .filter(c -> scopedDepartmentId == null || scopedDepartmentId.equals(c.getDepartmentId()))
                .toList();

        for (CalibrationOverviewDTO item : items) {
            if (item.getCalibrationStatus() != null) {
                counts.merge(item.getCalibrationStatus().name(), 1L, Long::sum);
            }
        }
        parent.setTotalCalibrationTrackedEquipment(items.size());
        return counts;
    }

    private List<DepartmentSharingRequestSummaryDTO> buildDepartmentSharingRequests(Long departmentId) {
        List<DepartmentSharingRequestSummaryDTO> results = new ArrayList<>();

        for (InstitutionSharingRequest req : institutionSharingRequestRepository.findRelatedToDepartment(departmentId)) {
            DepartmentSharingRequestSummaryDTO item = new DepartmentSharingRequestSummaryDTO();
            item.setRequestType("INSTITUTION_SHARING");
            item.setRequestId(req.getId());
            if (req.getEquipmentSharing() != null) {
                if (req.getEquipmentSharing().getEquipment() != null) {
                    item.setEquipmentId(req.getEquipmentSharing().getEquipment().getId());
                    item.setEquipmentName(req.getEquipmentSharing().getEquipment().getName());
                    item.setAssetTag(req.getEquipmentSharing().getEquipment().getAssetTag());
                }
                if (req.getEquipmentSharing().getInstitution() != null) {
                    item.setOwnerInstitutionName(req.getEquipmentSharing().getInstitution().getName());
                }
            }
            if (req.getRequestingInstitution() != null) {
                item.setRequestingInstitutionName(req.getRequestingInstitution().getName());
            }
            if (req.getRequestedBy() != null) {
                item.setRequestedByName(req.getRequestedBy().getFullName());
            }
            item.setPurpose(req.getPurpose());
            item.setStatus(req.getStatus() != null ? req.getStatus().name() : null);
            item.setRequestedAt(req.getRequestedAt());
            item.setReadOnly(true);
            results.add(item);
        }

        for (SharingAccessRequest req : sharingAccessRequestRepository.findRelatedToDepartment(departmentId)) {
            DepartmentSharingRequestSummaryDTO item = new DepartmentSharingRequestSummaryDTO();
            item.setRequestType("SHARING_ACCESS");
            item.setRequestId(req.getId());
            if (req.getEquipmentSharing() != null) {
                if (req.getEquipmentSharing().getEquipment() != null) {
                    item.setEquipmentId(req.getEquipmentSharing().getEquipment().getId());
                    item.setEquipmentName(req.getEquipmentSharing().getEquipment().getName());
                    item.setAssetTag(req.getEquipmentSharing().getEquipment().getAssetTag());
                }
                if (req.getEquipmentSharing().getInstitution() != null) {
                    item.setOwnerInstitutionName(req.getEquipmentSharing().getInstitution().getName());
                }
            }
            if (req.getRequestingInstitution() != null) {
                item.setRequestingInstitutionName(req.getRequestingInstitution().getName());
            }
            if (req.getRequestedBy() != null) {
                item.setRequestedByName(req.getRequestedBy().getFullName());
            }
            item.setPurpose(req.getPurpose());
            item.setStatus(req.getStatus() != null ? req.getStatus().name() : null);
            item.setRequestedAt(req.getRequestedAt());
            item.setReadOnly(true);
            results.add(item);
        }

        results.sort(Comparator.comparing(
                DepartmentSharingRequestSummaryDTO::getRequestedAt,
                Comparator.nullsLast(Comparator.reverseOrder())));
        return results;
    }

    private DashboardBookingItemDTO toBookingItem(Booking b) {
        DashboardBookingItemDTO item = new DashboardBookingItemDTO();
        item.setId(b.getId());
        if (b.getEquipment() != null) {
            item.setEquipmentId(b.getEquipment().getId());
            item.setEquipmentName(b.getEquipment().getName());
            item.setAssetTag(b.getEquipment().getAssetTag());
            if (b.getEquipment().getDepartment() != null) {
                item.setDepartmentName(b.getEquipment().getDepartment().getName());
            }
        }
        if (b.getUser() != null) {
            item.setUserId(b.getUser().getId());
            item.setUserName(b.getUser().getFullName());
        }
        item.setStartTime(toPlatform(b.getStartTime()));
        item.setEndTime(toPlatform(b.getEndTime()));
        item.setPurpose(b.getPurpose());
        item.setStatus(b.getStatus().name());
        item.setDisplayStatus(b.getStatus() == BookingStatus.PENDING ? "PENDING_APPROVAL" : b.getStatus().name());
        item.setUsageMode(b.getUsageMode() != null ? b.getUsageMode().name() : null);
        item.setRecurringSeriesId(b.getRecurringSeriesId());
        return item;
    }

    private Map<String, Long> defaultOpenWoMap() {
        Map<String, Long> map = new LinkedHashMap<>();
        for (WorkOrderStatus st : ACTIVE_WO_STATUSES) {
            map.put(st.name(), 0L);
        }
        return map;
    }

    private LocalDateTime toPlatform(LocalDateTime utcTime) {
        if (utcTime == null) {
            return null;
        }
        return utcTime.atZone(ZoneOffset.UTC)
                .withZoneSameInstant(platformTimeZone)
                .toLocalDateTime();
    }

    private Department resolveAndAuthorizeDepartmentScope(
            User user,
            Long institutionId,
            Long requestedDepartmentId) {

        if (user.getRole() == Role.DEPARTMENT_HEAD) {
            Department ownDept = user.getDepartment();
            if (ownDept == null) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "Department Head is not assigned to a department");
            }
            if (requestedDepartmentId != null && !requestedDepartmentId.equals(ownDept.getId())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "Department Heads can only access their own department dashboard");
            }
            return ownDept;
        }

        if (requestedDepartmentId == null) {
            return null;
        }

        Department dept = departmentRepository.findById(requestedDepartmentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Department not found"));
        if (dept.getInstitution() == null || !dept.getInstitution().getId().equals(institutionId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "You cannot access a department outside your institution");
        }
        return dept;
    }

    private User requireAuthorizedUser(String email) {
        if (email == null || email.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));
        if (!user.isActive()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Your account has been deactivated");
        }
        if (user.getRole() != Role.LAB_MANAGER && user.getRole() != Role.DEPARTMENT_HEAD) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Only Lab Managers and Department Heads can access this dashboard");
        }
        if (user.getInstitution() == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "User must belong to an institution");
        }
        return user;
    }
}
