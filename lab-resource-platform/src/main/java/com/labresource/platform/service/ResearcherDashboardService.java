package com.labresource.platform.service;

import com.labresource.platform.config.FinanceProperties;
import com.labresource.platform.dto.EquipmentUtilizationDTO;
import com.labresource.platform.dto.NotificationResponseDTO;
import com.labresource.platform.dto.ResearcherDashboardDTO;
import com.labresource.platform.dto.ResearcherDashboardDTO.*;
import com.labresource.platform.dto.WaitlistResponseDTO;
import com.labresource.platform.entity.*;
import com.labresource.platform.repository.*;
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
@Transactional(readOnly = true)
public class ResearcherDashboardService {

    private final UserRepository userRepository;
    private final BookingRepository bookingRepository;
    private final EquipmentRepository equipmentRepository;
    private final EquipmentAccessGrantRepository accessGrantRepository;
    private final UsageLogRepository usageLogRepository;
    private final UsageChargeRepository usageChargeRepository;
    private final WaitlistRepository waitlistRepository;
    private final NotificationService notificationService;
    private final UtilizationService utilizationService;
    private final FinanceProperties financeProperties;
    private final ZoneId platformTimeZone;

    public ResearcherDashboardService(
            UserRepository userRepository,
            BookingRepository bookingRepository,
            EquipmentRepository equipmentRepository,
            EquipmentAccessGrantRepository accessGrantRepository,
            UsageLogRepository usageLogRepository,
            UsageChargeRepository usageChargeRepository,
            WaitlistRepository waitlistRepository,
            NotificationService notificationService,
            UtilizationService utilizationService,
            FinanceProperties financeProperties,
            ZoneId platformTimeZone) {
        this.userRepository = userRepository;
        this.bookingRepository = bookingRepository;
        this.equipmentRepository = equipmentRepository;
        this.accessGrantRepository = accessGrantRepository;
        this.usageLogRepository = usageLogRepository;
        this.usageChargeRepository = usageChargeRepository;
        this.waitlistRepository = waitlistRepository;
        this.notificationService = notificationService;
        this.utilizationService = utilizationService;
        this.financeProperties = financeProperties;
        this.platformTimeZone = platformTimeZone;
    }

    public ResearcherDashboardDTO getDashboard(String email) {
        User user = requireResearcher(email);
        Long userId = user.getId();
        Long institutionId = user.getInstitution().getId();

        LocalDate today = LocalDate.now(platformTimeZone);
        LocalDateTime nowUtc = LocalDateTime.now(ZoneOffset.UTC);

        ResearcherDashboardDTO dto = new ResearcherDashboardDTO();
        dto.setUserId(userId);
        dto.setFullName(user.getFullName());
        dto.setInstitutionId(institutionId);
        dto.setInstitutionName(user.getInstitution().getName());
        if (user.getDepartment() != null) {
            dto.setDepartmentId(user.getDepartment().getId());
            dto.setDepartmentName(user.getDepartment().getName());
        }

        // 1. Next five bookings with PENDING_APPROVAL (PENDING), CONFIRMED (APPROVED), or IN_USE
        List<Booking> nextBookings = bookingRepository.findNextActiveOrUpcomingBookingsForUser(
                userId,
                List.of(BookingStatus.PENDING, BookingStatus.APPROVED),
                nowUtc,
                PageRequest.of(0, 5)
        );
        dto.setNextBookings(nextBookings.stream().map(this::toBookingItem).toList());

        // 2. Bookable equipment availability overview grouped by status
        List<Long> grantedIds = accessGrantRepository
                .findActiveGrantedEquipmentIdsForInstitution(institutionId, today);
        dto.setEquipmentAvailabilityOverview(buildAvailabilityOverview(institutionId, grantedIds));

        // 3. Last 90 days usage summary
        dto.setUsageSummaryLast90Days(buildUsageSummaryLast90Days(userId, today, nowUtc));

        // 4. Waitlist counts (WAITING and OFFERED) & active offer details
        Map<String, Long> waitlistCounts = new LinkedHashMap<>();
        waitlistCounts.put("WAITING", 0L);
        waitlistCounts.put("OFFERED", 0L);
        for (Object[] row : waitlistRepository.countGroupedByStatusForUser(userId)) {
            WaitlistStatus st = (WaitlistStatus) row[0];
            long count = ((Number) row[1]).longValue();
            if (st == WaitlistStatus.WAITING) {
                waitlistCounts.put("WAITING", count);
            } else if (st == WaitlistStatus.NOTIFIED) {
                waitlistCounts.put("OFFERED", count);
            }
        }
        dto.setWaitlistCounts(waitlistCounts);
        dto.setWaitingCount(waitlistCounts.get("WAITING"));
        dto.setOfferedCount(waitlistCounts.get("OFFERED"));

        List<WaitlistResponseDTO> offers = waitlistRepository
                .findActiveOffersForUser(userId, nowUtc)
                .stream()
                .map(WaitlistResponseDTO::new)
                .toList();
        dto.setWaitlistOffers(offers);

        // 5. Notifications (unread count + latest 3)
        dto.setUnreadNotificationCount(notificationService.getUnreadCount(user.getEmail()).getUnreadCount());
        List<NotificationResponseDTO> latestNotifications = notificationService
                .getMyNotifications(user.getEmail(), false, null, 0, 3)
                .getContent();
        dto.setLatestNotifications(latestNotifications);

        // 6. Five rule-based recommended equipment suggestions
        dto.setRecommendedEquipment(buildRecommendations(userId, institutionId, grantedIds, today));

        return dto;
    }

    private EquipmentAvailabilityOverviewDTO buildAvailabilityOverview(
            Long institutionId,
            List<Long> grantedIds) {

        List<Object[]> groupedRows = grantedIds.isEmpty()
                ? equipmentRepository.countGroupedByStatusForInstitution(institutionId)
                : equipmentRepository.countGroupedByStatusForAccessibleEquipment(institutionId, grantedIds);

        Map<String, Long> byStatus = new LinkedHashMap<>();
        for (EquipmentStatus st : EquipmentStatus.values()) {
            byStatus.put(st.name(), 0L);
        }

        long total = 0L;
        for (Object[] row : groupedRows) {
            EquipmentStatus st = (EquipmentStatus) row[0];
            long count = ((Number) row[1]).longValue();
            byStatus.put(st.name(), count);
            total += count;
        }

        EquipmentAvailabilityOverviewDTO overview = new EquipmentAvailabilityOverviewDTO();
        overview.setTotalEquipment(total);
        overview.setByStatus(byStatus);
        overview.setAvailableCount(byStatus.getOrDefault(EquipmentStatus.AVAILABLE.name(), 0L));
        overview.setBookedCount(byStatus.getOrDefault(EquipmentStatus.BOOKED.name(), 0L));
        overview.setUnderMaintenanceCount(byStatus.getOrDefault(EquipmentStatus.UNDER_MAINTENANCE.name(), 0L));
        return overview;
    }

    private ResearcherUsageSummaryDTO buildUsageSummaryLast90Days(
            Long userId,
            LocalDate today,
            LocalDateTime nowUtc) {

        LocalDate startDate = today.minusDays(89);
        LocalDateTime startUtc = startDate.atStartOfDay(platformTimeZone)
                .withZoneSameInstant(ZoneOffset.UTC)
                .toLocalDateTime();
        LocalDateTime endUtc = today.plusDays(1).atStartOfDay(platformTimeZone)
                .withZoneSameInstant(ZoneOffset.UTC)
                .toLocalDateTime();

        Map<String, Long> byStatus = new LinkedHashMap<>();
        for (BookingStatus st : BookingStatus.values()) {
            byStatus.put(st.name(), 0L);
        }

        long totalBookings = 0L;
        for (Object[] row : bookingRepository.countUserBookingsGroupedByStatusInWindow(userId, startUtc, endUtc)) {
            BookingStatus st = (BookingStatus) row[0];
            long count = ((Number) row[1]).longValue();
            byStatus.put(st.name(), count);
            totalBookings += count;
        }

        List<UsageLog> logs = usageLogRepository.findByUserOverlappingWindow(userId, startUtc, endUtc);
        long totalSeconds = 0L;
        for (UsageLog log : logs) {
            if (log.getActualStartTime() == null) {
                continue;
            }
            LocalDateTime s = log.getActualStartTime().isBefore(startUtc) ? startUtc : log.getActualStartTime();
            LocalDateTime rawEnd = log.getActualEndTime() != null ? log.getActualEndTime() : nowUtc;
            LocalDateTime cappedEnd = rawEnd.isAfter(endUtc) ? endUtc : rawEnd;
            if (cappedEnd.isAfter(nowUtc)) {
                cappedEnd = nowUtc;
            }
            if (cappedEnd.isAfter(s)) {
                totalSeconds += ChronoUnit.SECONDS.between(s, cappedEnd);
            }
        }
        BigDecimal actualHours = BigDecimal.valueOf(totalSeconds)
                .divide(BigDecimal.valueOf(3600), 2, RoundingMode.HALF_UP);

        BigDecimal usageCost = usageChargeRepository.sumUserChargesInWindow(
                userId, startUtc, endUtc, ChargeStatus.CANCELLED);

        ResearcherUsageSummaryDTO summary = new ResearcherUsageSummaryDTO();
        summary.setPeriodStart(startDate);
        summary.setPeriodEnd(today);
        summary.setTotalBookings(totalBookings);
        summary.setBookingsByStatus(byStatus);
        summary.setActualHours(actualHours);
        summary.setNoShowCount(byStatus.getOrDefault(BookingStatus.NO_SHOW.name(), 0L));
        summary.setUsageCost((usageCost != null ? usageCost : BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP));
        summary.setCurrency(financeProperties.getCurrency());
        return summary;
    }

    private List<RecommendedEquipmentDTO> buildRecommendations(
            Long userId,
            Long institutionId,
            List<Long> grantedIds,
            LocalDate today) {

        LocalDate utilStart = today.minusDays(29);
        LocalDate history180Start = today.minusDays(179);
        LocalDateTime history180StartUtc = history180Start.atStartOfDay(platformTimeZone)
                .withZoneSameInstant(ZoneOffset.UTC)
                .toLocalDateTime();

        List<BookingStatus> excludedStatuses = List.of(BookingStatus.CANCELLED, BookingStatus.REJECTED);

        List<Object[]> userCategories = bookingRepository.countUserCategoryBookingsSince(
                userId, history180StartUtc, excludedStatuses);

        Set<Long> everBookedEquipmentIds = new HashSet<>(
                bookingRepository.findDistinctEquipmentIdsBookedByUser(userId));

        if (!userCategories.isEmpty()) {
            Map<Long, Long> categoryCountMap = new LinkedHashMap<>();
            for (Object[] row : userCategories) {
                Long categoryId = ((Number) row[0]).longValue();
                long count = ((Number) row[2]).longValue();
                categoryCountMap.put(categoryId, count);
            }

            List<Long> queryGrantedIds = grantedIds.isEmpty() ? List.of(-1L) : grantedIds;
            List<Equipment> candidates = equipmentRepository.findAvailableBookableByCategoryIds(
                    institutionId, queryGrantedIds, categoryCountMap.keySet())
                    .stream()
                    .filter(eq -> !everBookedEquipmentIds.contains(eq.getId()))
                    .toList();

            if (!candidates.isEmpty()) {
                Map<Long, EquipmentUtilizationDTO> utilMap = computeUtilizationMap(candidates, utilStart, today);
                Set<Long> grantedSet = new HashSet<>(grantedIds);

                return candidates.stream()
                        .sorted(Comparator
                                .comparing((Equipment eq) -> {
                                    EquipmentUtilizationDTO u = utilMap.get(eq.getId());
                                    return u != null && u.getUtilizationPercentage() != null
                                            ? u.getUtilizationPercentage()
                                            : BigDecimal.ZERO;
                                })
                                .thenComparing(
                                        (Equipment eq) -> categoryCountMap.getOrDefault(eq.getCategory().getId(), 0L),
                                        Comparator.reverseOrder()
                                )
                                .thenComparing(Equipment::getName, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)))
                        .limit(5)
                        .map(eq -> toRecommendedDTO(
                                eq,
                                utilMap.get(eq.getId()),
                                grantedSet.contains(eq.getId()) && isExternal(eq, institutionId),
                                categoryCountMap.getOrDefault(eq.getCategory().getId(), 0L),
                                0L,
                                "CATEGORY_AFFINITY_LOW_UTILIZATION",
                                String.format("Matches your frequently booked category '%s' (%d bookings in 180 days) with low recent utilization (%s%%).",
                                        eq.getCategory().getName(),
                                        categoryCountMap.getOrDefault(eq.getCategory().getId(), 0L),
                                        formatPct(utilMap.get(eq.getId())))
                        ))
                        .toList();
            }
        }

        // Fallback: Institution's most-booked available and bookable equipment in the last 90 days
        LocalDate start90 = today.minusDays(89);
        LocalDateTime start90Utc = start90.atStartOfDay(platformTimeZone)
                .withZoneSameInstant(ZoneOffset.UTC)
                .toLocalDateTime();

        List<Object[]> instBookingCounts = bookingRepository.countBookingsByEquipmentForInstitutionSince(
                institutionId, start90Utc, excludedStatuses);
        Map<Long, Long> instCountMap = new LinkedHashMap<>();
        for (Object[] row : instBookingCounts) {
            instCountMap.put(((Number) row[0]).longValue(), ((Number) row[1]).longValue());
        }

        List<Equipment> instAvailable = equipmentRepository
                .findByDepartment_Institution_IdAndStatusOrderByNameAsc(institutionId, EquipmentStatus.AVAILABLE);
        Map<Long, Equipment> availableMap = new LinkedHashMap<>();
        for (Equipment eq : instAvailable) {
            availableMap.put(eq.getId(), eq);
        }
        if (!grantedIds.isEmpty()) {
            for (Equipment extEq : accessGrantRepository.findActiveGrantedEquipmentForInstitution(institutionId, today)) {
                if (extEq.getStatus() == EquipmentStatus.AVAILABLE) {
                    availableMap.putIfAbsent(extEq.getId(), extEq);
                }
            }
        }

        List<Equipment> fallbackCandidates = availableMap.values().stream()
                .filter(eq -> !everBookedEquipmentIds.contains(eq.getId()))
                .toList();
        if (fallbackCandidates.isEmpty()) {
            return List.of();
        }

        Map<Long, EquipmentUtilizationDTO> utilMap = computeUtilizationMap(fallbackCandidates, utilStart, today);
        Set<Long> grantedSet = new HashSet<>(grantedIds);

        return fallbackCandidates.stream()
                .sorted(Comparator
                        .comparing((Equipment eq) -> instCountMap.getOrDefault(eq.getId(), 0L), Comparator.reverseOrder())
                        .thenComparing(eq -> {
                            EquipmentUtilizationDTO u = utilMap.get(eq.getId());
                            return u != null && u.getUtilizationPercentage() != null
                                    ? u.getUtilizationPercentage()
                                    : BigDecimal.ZERO;
                        })
                        .thenComparing(Equipment::getName, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)))
                .limit(5)
                .map(eq -> {
                    long count90 = instCountMap.getOrDefault(eq.getId(), 0L);
                    String reason = count90 > 0
                            ? String.format("Popular in your institution (%d bookings in last 90 days; %s%% recent utilization).",
                                    count90, formatPct(utilMap.get(eq.getId())))
                            : String.format("Available bookable equipment with %s%% recent utilization.",
                                    formatPct(utilMap.get(eq.getId())));
                    return toRecommendedDTO(
                            eq,
                            utilMap.get(eq.getId()),
                            grantedSet.contains(eq.getId()) && isExternal(eq, institutionId),
                            0L,
                            count90,
                            "INSTITUTION_POPULAR_LAST_90_DAYS",
                            reason
                    );
                })
                .toList();
    }

    private Map<Long, EquipmentUtilizationDTO> computeUtilizationMap(
            List<Equipment> equipmentList,
            LocalDate startDate,
            LocalDate endDate) {
        return utilizationService.calculateEquipmentUtilizationForEquipment(equipmentList, startDate, endDate)
                .stream()
                .collect(Collectors.toMap(EquipmentUtilizationDTO::getEquipmentId, u -> u));
    }

    private RecommendedEquipmentDTO toRecommendedDTO(
            Equipment eq,
            EquipmentUtilizationDTO util,
            boolean externalShared,
            long userCategoryCount,
            long institution90Count,
            String reasonCode,
            String reason) {

        RecommendedEquipmentDTO dto = new RecommendedEquipmentDTO();
        dto.setEquipmentId(eq.getId());
        dto.setEquipmentName(eq.getName());
        dto.setAssetTag(eq.getAssetTag());
        dto.setModel(eq.getModel());
        dto.setManufacturer(eq.getManufacturer());
        if (eq.getCategory() != null) {
            dto.setCategoryId(eq.getCategory().getId());
            dto.setCategoryName(eq.getCategory().getName());
        }
        if (eq.getDepartment() != null) {
            dto.setDepartmentId(eq.getDepartment().getId());
            dto.setDepartmentName(eq.getDepartment().getName());
        }
        dto.setStatus(eq.getStatus());
        dto.setHourlyCost(eq.getHourlyCost());
        dto.setExternalShared(externalShared);
        if (util != null) {
            dto.setUtilizationPercentage(util.getUtilizationPercentage());
            dto.setActualUsageHours(util.getActualUsageHours());
            dto.setAvailableHours(util.getAvailableHours());
            dto.setIdleHours(util.getIdleHours());
        } else {
            dto.setUtilizationPercentage(BigDecimal.ZERO);
            dto.setActualUsageHours(BigDecimal.ZERO);
            dto.setAvailableHours(BigDecimal.ZERO);
            dto.setIdleHours(BigDecimal.ZERO);
        }
        dto.setUserCategoryBookingCount(userCategoryCount);
        dto.setInstitutionBookingCountLast90Days(institution90Count);
        dto.setReasonCode(reasonCode);
        dto.setReason(reason);
        return dto;
    }

    private boolean isExternal(Equipment eq, Long userInstitutionId) {
        return eq.getDepartment() != null
                && eq.getDepartment().getInstitution() != null
                && !Objects.equals(eq.getDepartment().getInstitution().getId(), userInstitutionId);
    }

    private String formatPct(EquipmentUtilizationDTO u) {
        if (u == null || u.getUtilizationPercentage() == null) {
            return "0.00";
        }
        return u.getUtilizationPercentage().setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private DashboardBookingItemDTO toBookingItem(Booking b) {
        DashboardBookingItemDTO item = new DashboardBookingItemDTO();
        item.setId(b.getId());
        if (b.getEquipment() != null) {
            item.setEquipmentId(b.getEquipment().getId());
            item.setEquipmentName(b.getEquipment().getName());
            item.setAssetTag(b.getEquipment().getAssetTag());
            if (b.getEquipment().getCategory() != null) {
                item.setCategoryName(b.getEquipment().getCategory().getName());
            }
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
        item.setDisplayStatus(mapDisplayStatus(b.getStatus()));
        item.setUsageMode(b.getUsageMode() != null ? b.getUsageMode().name() : null);
        item.setRecurringSeriesId(b.getRecurringSeriesId());
        return item;
    }

    private String mapDisplayStatus(BookingStatus status) {
        if (status == BookingStatus.PENDING) {
            return "PENDING_APPROVAL";
        }
        if (status == BookingStatus.APPROVED) {
            return "CONFIRMED";
        }
        return status.name();
    }

    private LocalDateTime toPlatform(LocalDateTime utcTime) {
        if (utcTime == null) {
            return null;
        }
        return utcTime.atZone(ZoneOffset.UTC)
                .withZoneSameInstant(platformTimeZone)
                .toLocalDateTime();
    }

    private User requireResearcher(String email) {
        if (email == null || email.isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));
        if (!user.isActive()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Your account has been deactivated");
        }
        if (user.getRole() != Role.RESEARCHER_STUDENT) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Only Researchers and Students can access the researcher dashboard");
        }
        if (user.getInstitution() == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "User must belong to an institution");
        }
        return user;
    }
}
