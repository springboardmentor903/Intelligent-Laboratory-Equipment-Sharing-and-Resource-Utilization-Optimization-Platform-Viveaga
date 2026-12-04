
package com.labresource.platform.service;

import com.labresource.platform.dto.MaintenanceHistoryDTO;
import com.labresource.platform.dto.MaintenanceDowntimeSummaryDTO;
import com.labresource.platform.dto.MaintenanceDowntimeEquipmentDTO;
import com.labresource.platform.entity.*;
import com.labresource.platform.repository.WorkOrderRepository;
import com.labresource.platform.repository.UserRepository;
import com.labresource.platform.repository.EquipmentOperatingHoursRepository;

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
public class MaintenanceAnalyticsService {

    private static final LocalTime DEFAULT_OPEN =
            LocalTime.of(9, 0);

    private static final LocalTime DEFAULT_CLOSE =
            LocalTime.of(17, 0);

    private final WorkOrderRepository workOrderRepository;
    private final UserRepository userRepository;
    private final EquipmentOperatingHoursRepository operatingHoursRepository;
    private final ZoneId platformTimeZone;

    public MaintenanceAnalyticsService(
            WorkOrderRepository workOrderRepository,
            UserRepository userRepository,
            EquipmentOperatingHoursRepository operatingHoursRepository,
            ZoneId platformTimeZone) {

        this.workOrderRepository = workOrderRepository;
        this.userRepository = userRepository;
        this.operatingHoursRepository = operatingHoursRepository;
        this.platformTimeZone = platformTimeZone;
    }

    private LocalDateTime toPlatformTime(LocalDateTime utcTime) {
        if (utcTime == null) {
            return null;
        }
        return utcTime.atZone(ZoneOffset.UTC)
                .withZoneSameInstant(platformTimeZone)
                .toLocalDateTime();
    }

    // --------------------------------------------------
    // MAINTENANCE HISTORY
    // --------------------------------------------------

    public List<MaintenanceHistoryDTO> getMaintenanceHistory(
            Long userId,
            Long equipmentId,
            Long departmentId,
            Long technicianId,
            WorkOrderStatus status,
            boolean completedOnly,
            LocalDate fromDate,
            LocalDate toDate) {

        User user = getUser(userId);
        validateHistoryAccess(user);

        LocalDate[] range = resolveDateRange(fromDate, toDate);

        Long effectiveTechnicianId = user.getRole() == Role.LAB_TECHNICIAN
                ? user.getId()
                : technicianId;

        Long effectiveDepartmentId = resolveScopedDepartmentId(user, departmentId);

        List<WorkOrder> workOrders =
                getInstitutionWorkOrders(user.getInstitution().getId());

        return workOrders.stream()
                .filter(wo -> equipmentId == null
                        || wo.getEquipment().getId().equals(equipmentId))
                .filter(wo -> effectiveDepartmentId == null
                        || (wo.getEquipment().getDepartment() != null
                        && wo.getEquipment().getDepartment().getId().equals(effectiveDepartmentId)))
                .filter(wo -> effectiveTechnicianId == null
                        || (wo.getAssignedTechnician() != null
                        && wo.getAssignedTechnician().getId().equals(effectiveTechnicianId)))
                .filter(wo -> {
                    if (status != null) {
                        return wo.getStatus() == status;
                    }
                    return !completedOnly || wo.getStatus() == WorkOrderStatus.COMPLETED;
                })
                .filter(wo -> isWithinDateRange(
                        wo, range[0], range[1]))
                .sorted(Comparator.comparing(
                        (WorkOrder wo) -> wo.getActualEndAt() != null
                                ? wo.getActualEndAt()
                                : wo.getCreatedAt(),
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .map(this::toHistoryDTO)
                .collect(Collectors.toList());
    }

    private MaintenanceHistoryDTO toHistoryDTO(WorkOrder wo) {

        MaintenanceHistoryDTO dto = new MaintenanceHistoryDTO();

        dto.setWorkOrderId(wo.getId());
        dto.setWorkOrderNumber(wo.getWorkOrderNumber());

        Equipment eq = wo.getEquipment();
        dto.setEquipmentId(eq.getId());
        dto.setEquipmentName(eq.getName());
        dto.setAssetTag(eq.getAssetTag());
        if (eq.getDepartment() != null) {
            dto.setDepartmentId(eq.getDepartment().getId());
            dto.setDepartmentName(eq.getDepartment().getName());
        }

        dto.setType(wo.getType());
        dto.setStatus(wo.getStatus());
        dto.setPriority(wo.getPriority());
        dto.setTitle(wo.getTitle());

        if (wo.getAssignedTechnician() != null) {
            dto.setTechnicianId(wo.getAssignedTechnician().getId());
            dto.setTechnicianName(
                    wo.getAssignedTechnician().getFullName());
        }

        dto.setScheduledDate(wo.getScheduledDate());
        dto.setActualStartAt(toPlatformTime(wo.getActualStartAt()));
        dto.setActualEndAt(toPlatformTime(wo.getActualEndAt()));

        long downtimeMinutes = calculateDowntimeMinutes(wo);
        dto.setDowntimeMinutes(downtimeMinutes);
        dto.setDowntimeHours(
                BigDecimal.valueOf(downtimeMinutes)
                        .divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP)
        );

        dto.setActualCost(wo.getActualCost());
        dto.setResolutionNotes(wo.getResolutionNotes());

        return dto;
    }

    // --------------------------------------------------
    // OVERALL DOWNTIME SUMMARY
    // --------------------------------------------------

    public MaintenanceDowntimeSummaryDTO getDowntimeSummary(
            Long userId,
            Long equipmentId,
            Long departmentId,
            LocalDate fromDate,
            LocalDate toDate) {

        User user = getUser(userId);
        validateAnalyticsAccess(user);

        LocalDate[] range = resolveDateRange(fromDate, toDate);
        Long effectiveDepartmentId = resolveScopedDepartmentId(user, departmentId);

        List<WorkOrder> workOrders =
                getInstitutionWorkOrders(user.getInstitution().getId())
                        .stream()
                        .filter(wo -> equipmentId == null
                                || wo.getEquipment().getId().equals(equipmentId))
                        .filter(wo -> effectiveDepartmentId == null
                                || (wo.getEquipment().getDepartment() != null
                                && wo.getEquipment().getDepartment().getId().equals(effectiveDepartmentId)))
                        .filter(wo -> isWithinDateRange(
                                wo, range[0], range[1]))
                        .collect(Collectors.toList());

        long totalWorkOrders = workOrders.size();

        long completedWorkOrders = workOrders.stream()
                .filter(wo -> wo.getStatus() == WorkOrderStatus.COMPLETED)
                .count();

        long totalDowntime = workOrders.stream()
                .mapToLong(this::calculateDowntimeMinutes)
                .sum();

        long openHoursDowntime = workOrders.stream()
                .mapToLong(wo -> calculateOpenHoursDowntimeMinutes(
                        wo, range[0], range[1]))
                .sum();

        long totalOpenMinutes = calculateTotalOpenMinutes(
                workOrders, range[0], range[1]);

        BigDecimal totalCost = workOrders.stream()
                .map(WorkOrder::getActualCost)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal averageDowntime = totalWorkOrders == 0
                ? BigDecimal.ZERO
                : BigDecimal.valueOf(totalDowntime)
                .divide(BigDecimal.valueOf(totalWorkOrders),
                        2, RoundingMode.HALF_UP);

        BigDecimal lostPercentage = totalOpenMinutes == 0
                ? BigDecimal.ZERO
                : BigDecimal.valueOf(openHoursDowntime)
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(totalOpenMinutes),
                        2, RoundingMode.HALF_UP);

        MaintenanceDowntimeSummaryDTO dto =
                new MaintenanceDowntimeSummaryDTO();

        dto.setTotalWorkOrders(totalWorkOrders);
        dto.setCompletedWorkOrders(completedWorkOrders);
        dto.setTotalDowntimeMinutes(totalDowntime);
        dto.setDowntimeDuringOpenHoursMinutes(openHoursDowntime);
        dto.setAverageDowntimePerWorkOrderMinutes(averageDowntime);
        dto.setOpenHoursLostPercentage(lostPercentage);
        dto.setTotalMaintenanceCost(totalCost);

        return dto;
    }

    // --------------------------------------------------
    // EQUIPMENT-WISE DOWNTIME
    // --------------------------------------------------

    public List<MaintenanceDowntimeEquipmentDTO>
    getEquipmentDowntime(
            Long userId,
            Long equipmentId,
            Long departmentId,
            LocalDate fromDate,
            LocalDate toDate) {

        User user = getUser(userId);
        validateAnalyticsAccess(user);

        LocalDate[] range = resolveDateRange(fromDate, toDate);
        Long effectiveDepartmentId = resolveScopedDepartmentId(user, departmentId);

        List<WorkOrder> workOrders =
                getInstitutionWorkOrders(user.getInstitution().getId())
                        .stream()
                        .filter(wo -> equipmentId == null
                                || wo.getEquipment().getId().equals(equipmentId))
                        .filter(wo -> effectiveDepartmentId == null
                                || (wo.getEquipment().getDepartment() != null
                                && wo.getEquipment().getDepartment().getId().equals(effectiveDepartmentId)))
                        .filter(wo -> isWithinDateRange(
                                wo, range[0], range[1]))
                        .collect(Collectors.toList());

        Map<Long, List<WorkOrder>> grouped =
                workOrders.stream().collect(Collectors.groupingBy(
                        wo -> wo.getEquipment().getId()));

        List<MaintenanceDowntimeEquipmentDTO> result =
                new ArrayList<>();

        for (Map.Entry<Long, List<WorkOrder>> entry
                : grouped.entrySet()) {

            List<WorkOrder> equipmentWorkOrders = entry.getValue();

            Equipment equipment =
                    equipmentWorkOrders.get(0).getEquipment();

            long total = equipmentWorkOrders.size();

            long completed = equipmentWorkOrders.stream()
                    .filter(wo -> wo.getStatus()
                            == WorkOrderStatus.COMPLETED)
                    .count();

            long downtime = equipmentWorkOrders.stream()
                    .mapToLong(this::calculateDowntimeMinutes)
                    .sum();

            long openDowntime = equipmentWorkOrders.stream()
                    .mapToLong(wo -> calculateOpenHoursDowntimeMinutes(
                            wo, range[0], range[1]))
                    .sum();

            long openMinutes = calculateTotalOpenMinutes(
                    equipmentWorkOrders, range[0], range[1]);

            BigDecimal totalCost = equipmentWorkOrders.stream()
                    .map(WorkOrder::getActualCost)
                    .filter(Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            BigDecimal average = total == 0
                    ? BigDecimal.ZERO
                    : BigDecimal.valueOf(downtime)
                    .divide(BigDecimal.valueOf(total),
                            2, RoundingMode.HALF_UP);

            BigDecimal lostPercentage = openMinutes == 0
                    ? BigDecimal.ZERO
                    : BigDecimal.valueOf(openDowntime)
                    .multiply(BigDecimal.valueOf(100))
                    .divide(BigDecimal.valueOf(openMinutes),
                            2, RoundingMode.HALF_UP);

            MaintenanceDowntimeEquipmentDTO dto =
                    new MaintenanceDowntimeEquipmentDTO();

            dto.setEquipmentId(equipment.getId());
            dto.setEquipmentName(equipment.getName());
            dto.setAssetTag(equipment.getAssetTag());
            if (equipment.getDepartment() != null) {
                dto.setDepartmentId(equipment.getDepartment().getId());
                dto.setDepartmentName(equipment.getDepartment().getName());
            }
            if (equipment.getCategory() != null) {
                dto.setCategoryName(equipment.getCategory().getName());
            }
            dto.setEquipmentStatus(equipment.getStatus() != null ? equipment.getStatus().name() : null);

            dto.setTotalWorkOrders(total);
            dto.setCompletedWorkOrders(completed);
            dto.setTotalDowntimeMinutes(downtime);
            dto.setDowntimeDuringOpenHoursMinutes(openDowntime);
            dto.setAverageDowntimePerWorkOrderMinutes(average);
            dto.setOpenHoursLostPercentage(lostPercentage);
            dto.setTotalMaintenanceCost(totalCost);

            result.add(dto);
        }

        return result.stream()
                .sorted(Comparator.comparing(
                        MaintenanceDowntimeEquipmentDTO::getTotalDowntimeMinutes,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .collect(Collectors.toList());
    }

    // --------------------------------------------------
    // DOWNTIME CALCULATIONS
    // --------------------------------------------------

    private long calculateDowntimeMinutes(WorkOrder wo) {

        LocalDateTime start = wo.getDowntimeStartAt();
        LocalDateTime end = wo.getDowntimeEndAt();

        if (start == null) {
            return 0;
        }

        if (end == null) {
            end = LocalDateTime.now(ZoneOffset.UTC);
        }

        if (!end.isAfter(start)) {
            return 0;
        }

        return Duration.between(start, end).toMinutes();
    }

    private long calculateOpenHoursDowntimeMinutes(
            WorkOrder wo,
            LocalDate fromDate,
            LocalDate toDate) {

        LocalDateTime start = wo.getDowntimeStartAt();
        LocalDateTime end = wo.getDowntimeEndAt();

        if (start == null) {
            return 0;
        }

        if (end == null) {
            end = LocalDateTime.now(ZoneOffset.UTC);
        }

        LocalDateTime rangeStart = fromDate.atStartOfDay()
                .atZone(platformTimeZone)
                .withZoneSameInstant(ZoneOffset.UTC)
                .toLocalDateTime();

        LocalDateTime rangeEnd = toDate.plusDays(1)
                .atStartOfDay()
                .atZone(platformTimeZone)
                .withZoneSameInstant(ZoneOffset.UTC)
                .toLocalDateTime();

        start = start.isAfter(rangeStart) ? start : rangeStart;
        end = end.isBefore(rangeEnd) ? end : rangeEnd;

        if (!end.isAfter(start)) {
            return 0;
        }

        Equipment equipment = wo.getEquipment();

        List<EquipmentOperatingHours> configuredHours =
                operatingHoursRepository
                        .findByEquipment_IdOrderByDayOfWeekAsc(
                                equipment.getId());

        Map<Integer, EquipmentOperatingHours> hoursByDay =
                configuredHours.stream().collect(Collectors.toMap(
                        EquipmentOperatingHours::getDayOfWeek,
                        h -> h));

        long minutes = 0;

        LocalDate day = start.atZone(ZoneOffset.UTC)
                .withZoneSameInstant(platformTimeZone)
                .toLocalDate();

        LocalDate endLocalDate = end.atZone(ZoneOffset.UTC)
                .withZoneSameInstant(platformTimeZone)
                .toLocalDate();

        while (!day.isAfter(endLocalDate)) {

            int dayNumber = day.getDayOfWeek().getValue();

            LocalTime open;
            LocalTime close;

            if (!configuredHours.isEmpty()) {

                EquipmentOperatingHours configured =
                        hoursByDay.get(dayNumber);

                // If schedules are configured, missing days are closed.
                if (configured == null) {
                    day = day.plusDays(1);
                    continue;
                }

                open = configured.getOpenTime();
                close = configured.getCloseTime();

            } else {

                // Default hours: Monday-Friday, 09:00-17:00.
                if (dayNumber >= 6) {
                    day = day.plusDays(1);
                    continue;
                }

                open = DEFAULT_OPEN;
                close = DEFAULT_CLOSE;
            }

            LocalDateTime openUtc = day.atTime(open)
                    .atZone(platformTimeZone)
                    .withZoneSameInstant(ZoneOffset.UTC)
                    .toLocalDateTime();

            LocalDateTime closeUtc = day.atTime(close)
                    .atZone(platformTimeZone)
                    .withZoneSameInstant(ZoneOffset.UTC)
                    .toLocalDateTime();

            LocalDateTime overlapStart =
                    start.isAfter(openUtc) ? start : openUtc;

            LocalDateTime overlapEnd =
                    end.isBefore(closeUtc) ? end : closeUtc;

            if (overlapEnd.isAfter(overlapStart)) {
                minutes += Duration.between(
                        overlapStart, overlapEnd).toMinutes();
            }

            day = day.plusDays(1);
        }

        return minutes;
    }

    // --------------------------------------------------
    // TOTAL EQUIPMENT OPEN MINUTES
    // --------------------------------------------------

    private long calculateTotalOpenMinutes(
            List<WorkOrder> workOrders,
            LocalDate fromDate,
            LocalDate toDate) {

        Set<Long> equipmentIds = workOrders.stream()
                .map(wo -> wo.getEquipment().getId())
                .collect(Collectors.toSet());

        if (equipmentIds.isEmpty()) {
            return 0;
        }

        Map<Long, List<EquipmentOperatingHours>> schedules =
                operatingHoursRepository
                        .findAllByEquipment_IdIn(equipmentIds)
                        .stream()
                        .collect(Collectors.groupingBy(
                                h -> h.getEquipment().getId()));

        long totalMinutes = 0;

        // Count operating hours ONCE per distinct equipment.
        for (Long equipmentId : equipmentIds) {

            List<EquipmentOperatingHours> configured =
                    schedules.getOrDefault(
                            equipmentId,
                            Collections.emptyList());

            Map<Integer, EquipmentOperatingHours> hoursByDay =
                    configured.stream().collect(Collectors.toMap(
                            EquipmentOperatingHours::getDayOfWeek,
                            h -> h));

            LocalDate day = fromDate;

            while (!day.isAfter(toDate)) {

                int dayNumber = day.getDayOfWeek().getValue();

                LocalTime open;
                LocalTime close;

                if (!configured.isEmpty()) {

                    EquipmentOperatingHours schedule =
                            hoursByDay.get(dayNumber);

                    // Configured schedule: missing days are closed.
                    if (schedule == null) {
                        day = day.plusDays(1);
                        continue;
                    }

                    open = schedule.getOpenTime();
                    close = schedule.getCloseTime();

                } else {

                    // Default schedule: Monday-Friday, 09:00-17:00.
                    if (dayNumber >= 6) {
                        day = day.plusDays(1);
                        continue;
                    }

                    open = DEFAULT_OPEN;
                    close = DEFAULT_CLOSE;
                }

                totalMinutes += Duration.between(open, close)
                        .toMinutes();

                day = day.plusDays(1);
            }
        }

        return totalMinutes;
    }
    // --------------------------------------------------
    // FILTERS / HELPERS
    // --------------------------------------------------

    private boolean isWithinDateRange(
            WorkOrder wo,
            LocalDate fromDate,
            LocalDate toDate) {

        LocalDateTime reference = wo.getDowntimeStartAt() != null
                ? wo.getDowntimeStartAt()
                : wo.getCreatedAt();

        if (reference == null) {
            return false;
        }

        LocalDate localDate = reference
                .atZone(ZoneOffset.UTC)
                .withZoneSameInstant(platformTimeZone)
                .toLocalDate();

        return !localDate.isBefore(fromDate)
                && !localDate.isAfter(toDate);
    }

    private List<WorkOrder> getInstitutionWorkOrders(
            Long institutionId) {

        return workOrderRepository
                .findByEquipment_Department_Institution_IdOrderByCreatedAtDesc(
                        institutionId);
    }

    private User getUser(Long userId) {

        return userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "User not found"));
    }

    private void validateHistoryAccess(User user) {
        Role role = user.getRole();
        if (role != Role.LAB_MANAGER
                && role != Role.INSTITUTION_ADMINISTRATOR
                && role != Role.DEPARTMENT_HEAD
                && role != Role.LAB_TECHNICIAN) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You are not authorized to view maintenance history");
        }
        if (user.getInstitution() == null) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "User institution not found");
        }
    }

    private void validateAnalyticsAccess(User user) {

        Role role = user.getRole();

        if (role != Role.LAB_MANAGER
                && role != Role.INSTITUTION_ADMINISTRATOR
                && role != Role.DEPARTMENT_HEAD) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You are not authorized to view maintenance analytics");
        }

        if (user.getInstitution() == null) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "User institution not found");
        }
    }

    private Long resolveScopedDepartmentId(User user, Long requestedDepartmentId) {
        if (user.getRole() == Role.DEPARTMENT_HEAD) {
            if (user.getDepartment() == null) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Department Head account is not associated with a department");
            }
            return user.getDepartment().getId();
        }
        return requestedDepartmentId;
    }

    private LocalDate[] resolveDateRange(
            LocalDate fromDate,
            LocalDate toDate) {

        LocalDate end = toDate != null
                ? toDate
                : LocalDate.now(platformTimeZone);

        LocalDate start = fromDate != null
                ? fromDate
                : end.minusDays(29);

        if (start.isAfter(end)) {
            throw new IllegalArgumentException(
                    "From date cannot be after To date");
        }

        return new LocalDate[]{start, end};
    }
}
