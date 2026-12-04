package com.labresource.platform.service;

import com.labresource.platform.config.FinanceProperties;
import com.labresource.platform.dto.DepartmentAllocationDTO;
import com.labresource.platform.dto.DepartmentAllocationResponseDTO;
import com.labresource.platform.dto.EquipmentCostDTO;
import com.labresource.platform.dto.EquipmentCostSummaryDTO;
import com.labresource.platform.entity.*;
import com.labresource.platform.repository.EquipmentRepository;
import com.labresource.platform.repository.UsageChargeRepository;
import com.labresource.platform.repository.WorkOrderRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.*;

@Service
public class CostAnalyticsService {

    private final UsageChargeRepository usageChargeRepository;
    private final EquipmentRepository equipmentRepository;
    private final WorkOrderRepository workOrderRepository;
    private final FinanceProperties financeProperties;
    private final ZoneId platformTimeZone;

    public CostAnalyticsService(
            UsageChargeRepository usageChargeRepository,
            EquipmentRepository equipmentRepository,
            WorkOrderRepository workOrderRepository,
            FinanceProperties financeProperties,
            ZoneId platformTimeZone) {
        this.usageChargeRepository = usageChargeRepository;
        this.equipmentRepository = equipmentRepository;
        this.workOrderRepository = workOrderRepository;
        this.financeProperties = financeProperties;
        this.platformTimeZone = platformTimeZone;
    }

    @Transactional(readOnly = true)
    public Page<EquipmentCostDTO> getEquipmentCosts(
            User user,
            LocalDate fromDate,
            LocalDate toDate,
            Long departmentId,
            Long equipmentId,
            String search,
            int page,
            int size,
            String sortBy,
            String sortDir) {

        validateCostReadAccess(user);
        validateDateRange(fromDate, toDate);
        if (page < 0 || size < 1 || size > 100) {
            throw new IllegalArgumentException("Page must be >= 0 and size between 1 and 100");
        }

        List<EquipmentCostDTO> all = buildEquipmentCostList(
                user, fromDate, toDate, departmentId, equipmentId, search);
        all.sort(resolveEquipmentComparator(sortBy, sortDir));

        int fromIdx = Math.min(page * size, all.size());
        int toIdx = Math.min(fromIdx + size, all.size());
        return new PageImpl<>(all.subList(fromIdx, toIdx), PageRequest.of(page, size), all.size());
    }

    @Transactional(readOnly = true)
    public EquipmentCostSummaryDTO getEquipmentCostSummary(
            User user,
            LocalDate fromDate,
            LocalDate toDate,
            Long departmentId,
            Long equipmentId,
            String search) {

        validateCostReadAccess(user);
        validateDateRange(fromDate, toDate);

        List<EquipmentCostDTO> rows = buildEquipmentCostList(
                user, fromDate, toDate, departmentId, equipmentId, search);
        return summarizeEquipmentCosts(rows);
    }

    @Transactional(readOnly = true)
    public EquipmentCostSummaryDTO getEquipmentCostSummaryForInstitution(
            Long institutionId,
            LocalDate fromDate,
            LocalDate toDate) {
        validateDateRange(fromDate, toDate);
        List<EquipmentCostDTO> rows = buildEquipmentCostListForScope(
                institutionId, null, fromDate, toDate, null, null);
        return summarizeEquipmentCosts(rows);
    }

    private EquipmentCostSummaryDTO summarizeEquipmentCosts(List<EquipmentCostDTO> rows) {

        EquipmentCostSummaryDTO summary = new EquipmentCostSummaryDTO();
        summary.setCurrency(financeProperties.getCurrency());
        summary.setEquipmentCount(rows.size());

        long totalMins = 0L;
        BigDecimal internal = BigDecimal.ZERO;
        BigDecimal external = BigDecimal.ZERO;
        BigDecimal unassigned = BigDecimal.ZERO;
        BigDecimal totalUsage = BigDecimal.ZERO;
        BigDecimal totalMaint = BigDecimal.ZERO;

        for (EquipmentCostDTO row : rows) {
            totalMins += row.getTotalActualUsageMinutes();
            internal = internal.add(row.getInternalUsageCost());
            external = external.add(row.getExternalUsageCost());
            unassigned = unassigned.add(row.getUnassignedUsageCost());
            totalUsage = totalUsage.add(row.getTotalUsageCost());
            totalMaint = totalMaint.add(row.getMaintenanceCost());
        }

        summary.setTotalActualUsageMinutes(totalMins);
        summary.setTotalUsageHours(BigDecimal.valueOf(totalMins)
                .divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP));
        summary.setInternalUsageCost(internal.setScale(2, RoundingMode.HALF_UP));
        summary.setExternalUsageCost(external.setScale(2, RoundingMode.HALF_UP));
        summary.setUnassignedUsageCost(unassigned.setScale(2, RoundingMode.HALF_UP));
        summary.setTotalUsageCost(totalUsage.setScale(2, RoundingMode.HALF_UP));
        summary.setTotalMaintenanceCost(totalMaint.setScale(2, RoundingMode.HALF_UP));
        summary.setCombinedCost(totalUsage.add(totalMaint).setScale(2, RoundingMode.HALF_UP));
        return summary;
    }

    @Transactional(readOnly = true)
    public DepartmentAllocationResponseDTO getDepartmentAllocation(
            User user,
            LocalDate fromDate,
            LocalDate toDate,
            Long departmentId,
            ChargeType chargeType,
            int page,
            int size) {

        validateCostReadAccess(user);
        validateDateRange(fromDate, toDate);
        if (page < 0 || size < 1 || size > 100) {
            throw new IllegalArgumentException("Page must be >= 0 and size between 1 and 100");
        }

        Long institutionId = user.getInstitution().getId();
        Long scopedDepartmentId = resolveScopedDepartmentId(user, departmentId);

        List<UsageCharge> charges = usageChargeRepository.findAll((root, query, cb) -> {
            List<jakarta.persistence.criteria.Predicate> preds = new ArrayList<>();
            preds.add(cb.equal(root.get("institution").get("id"), institutionId));
            preds.add(cb.notEqual(root.get("chargeStatus"), ChargeStatus.CANCELLED));
            if (chargeType != null) {
                preds.add(cb.equal(root.get("chargeType"), chargeType));
            }
            addDateRangePredicates(preds, root.get("createdAt"), cb, fromDate, toDate);
            return cb.and(preds.toArray(new jakarta.persistence.criteria.Predicate[0]));
        });

        // Scope if requested or DEPARTMENT_HEAD
        List<UsageCharge> scopedCharges = charges.stream()
                .filter(c -> scopedDepartmentId == null
                        || (c.getDepartment() != null && scopedDepartmentId.equals(c.getDepartment().getId())))
                .toList();

        Map<Long, DeptAccum> deptMap = new LinkedHashMap<>();
        DeptAccum unallocated = new DeptAccum(null, "Unallocated Charges");

        BigDecimal totalInternal = BigDecimal.ZERO;
        BigDecimal totalExternal = BigDecimal.ZERO;
        BigDecimal grandTotal = BigDecimal.ZERO;
        long totalMinutes = 0L;
        long totalCount = 0L;

        for (UsageCharge uc : scopedCharges) {
            BigDecimal amt = uc.getAmount() != null ? uc.getAmount() : BigDecimal.ZERO;
            long mins = uc.getActualUsageMinutes() != null ? uc.getActualUsageMinutes() : 0L;
            DeptAccum target = (uc.getDepartment() != null)
                    ? deptMap.computeIfAbsent(uc.getDepartment().getId(),
                            id -> new DeptAccum(id, uc.getDepartment().getName()))
                    : unallocated;

            target.count++;
            target.minutes += mins;
            if (uc.getChargeType() == ChargeType.INTERNAL) {
                target.internal = target.internal.add(amt);
                totalInternal = totalInternal.add(amt);
            } else if (uc.getChargeType() == ChargeType.EXTERNAL) {
                target.external = target.external.add(amt);
                totalExternal = totalExternal.add(amt);
            } else {
                target.unassigned = target.unassigned.add(amt);
            }
            target.total = target.total.add(amt);
            grandTotal = grandTotal.add(amt);
            totalMinutes += mins;
            totalCount++;
        }

        final BigDecimal finalGrandTotal = grandTotal;
        List<DepartmentAllocationDTO> deptRows = deptMap.values().stream()
                .map(acc -> toAllocationDTO(acc, finalGrandTotal))
                .sorted(Comparator.comparing(DepartmentAllocationDTO::getTotalCost).reversed()
                        .thenComparing(DepartmentAllocationDTO::getDepartmentName,
                                Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)))
                .toList();

        int fromIdx = Math.min(page * size, deptRows.size());
        int toIdx = Math.min(fromIdx + size, deptRows.size());
        List<DepartmentAllocationDTO> pagedDepts = deptRows.subList(fromIdx, toIdx);

        DepartmentAllocationResponseDTO response = new DepartmentAllocationResponseDTO();
        response.setDepartments(pagedDepts);
        response.setUnallocatedCharges(scopedDepartmentId != null ? null : toAllocationDTO(unallocated, grandTotal));
        response.setTotalAllocatedCost(grandTotal.subtract(unallocated.total).setScale(2, RoundingMode.HALF_UP));
        response.setTotalUnallocatedCost(unallocated.total.setScale(2, RoundingMode.HALF_UP));
        response.setTotalInternalCost(totalInternal.setScale(2, RoundingMode.HALF_UP));
        response.setTotalExternalCost(totalExternal.setScale(2, RoundingMode.HALF_UP));
        response.setGrandTotalCost(grandTotal.setScale(2, RoundingMode.HALF_UP));
        response.setTotalCharges(totalCount);
        response.setTotalUsageHours(BigDecimal.valueOf(totalMinutes)
                .divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP));
        response.setCurrency(financeProperties.getCurrency());
        response.setPage(page);
        response.setSize(size);
        response.setTotalElements(deptRows.size());
        response.setTotalPages(deptRows.isEmpty() ? 0 : (int) Math.ceil((double) deptRows.size() / size));
        return response;
    }

    private DepartmentAllocationDTO toAllocationDTO(DeptAccum acc, BigDecimal denominator) {
        DepartmentAllocationDTO dto = new DepartmentAllocationDTO();
        dto.setDepartmentId(acc.deptId);
        dto.setDepartmentName(acc.deptName);
        dto.setInternalCost(acc.internal.setScale(2, RoundingMode.HALF_UP));
        dto.setExternalCost(acc.external.setScale(2, RoundingMode.HALF_UP));
        dto.setUnassignedCost(acc.unassigned.setScale(2, RoundingMode.HALF_UP));
        dto.setTotalCost(acc.total.setScale(2, RoundingMode.HALF_UP));
        dto.setNumberOfCharges(acc.count);
        dto.setTotalUsageMinutes(acc.minutes);
        dto.setTotalUsageHours(BigDecimal.valueOf(acc.minutes)
                .divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP));
        dto.setCurrency(financeProperties.getCurrency());
        if (denominator != null && denominator.compareTo(BigDecimal.ZERO) > 0) {
            dto.setPercentageShare(acc.total.multiply(BigDecimal.valueOf(100))
                    .divide(denominator, 2, RoundingMode.HALF_UP));
        } else {
            dto.setPercentageShare(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
        }
        return dto;
    }

    private List<EquipmentCostDTO> buildEquipmentCostList(
            User user,
            LocalDate fromDate,
            LocalDate toDate,
            Long departmentId,
            Long equipmentId,
            String search) {

        Long institutionId = user.getInstitution().getId();
        Long scopedDepartmentId = resolveScopedDepartmentId(user, departmentId);
        return buildEquipmentCostListForScope(
                institutionId, scopedDepartmentId, fromDate, toDate, equipmentId, search);
    }

    private List<EquipmentCostDTO> buildEquipmentCostListForScope(
            Long institutionId,
            Long scopedDepartmentId,
            LocalDate fromDate,
            LocalDate toDate,
            Long equipmentId,
            String search) {

        String q = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);

        List<Equipment> equipmentList = equipmentRepository
                .findByDepartment_Institution_IdOrderByNameAsc(institutionId)
                .stream()
                .filter(eq -> equipmentId == null || eq.getId().equals(equipmentId))
                .filter(eq -> scopedDepartmentId == null
                        || (eq.getDepartment() != null && scopedDepartmentId.equals(eq.getDepartment().getId())))
                .filter(eq -> q.isEmpty()
                        || (eq.getName() != null && eq.getName().toLowerCase(Locale.ROOT).contains(q))
                        || (eq.getAssetTag() != null && eq.getAssetTag().toLowerCase(Locale.ROOT).contains(q))
                        || (eq.getDepartment() != null && eq.getDepartment().getName() != null
                            && eq.getDepartment().getName().toLowerCase(Locale.ROOT).contains(q)))
                .toList();

        List<UsageCharge> charges = usageChargeRepository.findAll((root, query, cb) -> {
            List<jakarta.persistence.criteria.Predicate> preds = new ArrayList<>();
            preds.add(cb.equal(root.get("institution").get("id"), institutionId));
            preds.add(cb.notEqual(root.get("chargeStatus"), ChargeStatus.CANCELLED));
            if (equipmentId != null) {
                preds.add(cb.equal(root.get("equipment").get("id"), equipmentId));
            }
            addDateRangePredicates(preds, root.get("createdAt"), cb, fromDate, toDate);
            return cb.and(preds.toArray(new jakarta.persistence.criteria.Predicate[0]));
        });

        List<WorkOrder> workOrders = workOrderRepository
                .findByEquipment_Department_Institution_IdOrderByCreatedAtDesc(institutionId)
                .stream()
                .filter(wo -> wo.getStatus() == WorkOrderStatus.COMPLETED)
                .filter(wo -> isWorkOrderWithinRange(wo, fromDate, toDate))
                .toList();

        Map<Long, EqAccum> map = new LinkedHashMap<>();
        for (Equipment eq : equipmentList) {
            map.put(eq.getId(), new EqAccum(eq));
        }

        for (UsageCharge uc : charges) {
            if (uc.getEquipment() == null) continue;
            EqAccum acc = map.get(uc.getEquipment().getId());
            if (acc == null) continue;
            BigDecimal amt = uc.getAmount() != null ? uc.getAmount() : BigDecimal.ZERO;
            long mins = uc.getActualUsageMinutes() != null ? uc.getActualUsageMinutes() : 0L;
            acc.minutes += mins;
            acc.chargeCount++;
            if (uc.getChargeType() == ChargeType.INTERNAL) {
                acc.internal = acc.internal.add(amt);
            } else if (uc.getChargeType() == ChargeType.EXTERNAL) {
                acc.external = acc.external.add(amt);
            } else {
                acc.unassigned = acc.unassigned.add(amt);
            }
            acc.totalUsage = acc.totalUsage.add(amt);
        }

        for (WorkOrder wo : workOrders) {
            if (wo.getEquipment() == null) continue;
            EqAccum acc = map.get(wo.getEquipment().getId());
            if (acc == null) continue;
            acc.maintenanceCount++;
            if (wo.getActualCost() != null) {
                acc.maintenanceCost = acc.maintenanceCost.add(wo.getActualCost());
            }
        }

        List<EquipmentCostDTO> dtos = new ArrayList<>(map.size());
        for (EqAccum acc : map.values()) {
            EquipmentCostDTO dto = new EquipmentCostDTO();
            dto.setEquipmentId(acc.equipment.getId());
            dto.setEquipmentName(acc.equipment.getName());
            dto.setAssetTag(acc.equipment.getAssetTag());
            if (acc.equipment.getDepartment() != null) {
                dto.setDepartmentId(acc.equipment.getDepartment().getId());
                dto.setDepartmentName(acc.equipment.getDepartment().getName());
            }
            dto.setTotalActualUsageMinutes(acc.minutes);
            dto.setUsageHours(BigDecimal.valueOf(acc.minutes)
                    .divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP));
            dto.setInternalUsageCost(acc.internal.setScale(2, RoundingMode.HALF_UP));
            dto.setExternalUsageCost(acc.external.setScale(2, RoundingMode.HALF_UP));
            dto.setUnassignedUsageCost(acc.unassigned.setScale(2, RoundingMode.HALF_UP));
            dto.setTotalUsageCost(acc.totalUsage.setScale(2, RoundingMode.HALF_UP));
            dto.setMaintenanceCost(acc.maintenanceCost.setScale(2, RoundingMode.HALF_UP));
            dto.setCombinedCost(acc.totalUsage.add(acc.maintenanceCost).setScale(2, RoundingMode.HALF_UP));
            dto.setChargeCount(acc.chargeCount);
            dto.setCompletedMaintenanceCount(acc.maintenanceCount);
            dto.setCurrency(financeProperties.getCurrency());
            dtos.add(dto);
        }
        return dtos;
    }

    private boolean isWorkOrderWithinRange(WorkOrder wo, LocalDate fromDate, LocalDate toDate) {
        if (fromDate == null && toDate == null) return true;
        LocalDateTime ref = wo.getActualEndAt() != null ? wo.getActualEndAt() : wo.getCreatedAt();
        if (ref == null) return false;
        LocalDate d = ref.atZone(ZoneOffset.UTC).withZoneSameInstant(platformTimeZone).toLocalDate();
        if (fromDate != null && d.isBefore(fromDate)) return false;
        if (toDate != null && d.isAfter(toDate)) return false;
        return true;
    }

    private void addDateRangePredicates(
            List<jakarta.persistence.criteria.Predicate> preds,
            jakarta.persistence.criteria.Path<LocalDateTime> path,
            jakarta.persistence.criteria.CriteriaBuilder cb,
            LocalDate fromDate,
            LocalDate toDate) {
        if (fromDate != null) {
            preds.add(cb.greaterThanOrEqualTo(path,
                    fromDate.atStartOfDay(platformTimeZone).withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime()));
        }
        if (toDate != null) {
            preds.add(cb.lessThan(path,
                    toDate.plusDays(1).atStartOfDay(platformTimeZone).withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime()));
        }
    }

    private Comparator<EquipmentCostDTO> resolveEquipmentComparator(String sortBy, String sortDir) {
        boolean asc = "asc".equalsIgnoreCase(sortDir);
        Comparator<EquipmentCostDTO> cmp = switch (sortBy == null ? "totalUsageCost" : sortBy) {
            case "equipmentName" -> Comparator.comparing(EquipmentCostDTO::getEquipmentName,
                    Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER));
            case "usageHours" -> Comparator.comparing(EquipmentCostDTO::getTotalActualUsageMinutes);
            case "maintenanceCost" -> Comparator.comparing(EquipmentCostDTO::getMaintenanceCost);
            case "internalUsageCost" -> Comparator.comparing(EquipmentCostDTO::getInternalUsageCost);
            case "externalUsageCost" -> Comparator.comparing(EquipmentCostDTO::getExternalUsageCost);
            default -> Comparator.comparing(EquipmentCostDTO::getTotalUsageCost);
        };
        return asc ? cmp : cmp.reversed();
    }

    private void validateCostReadAccess(User user) {
        if (user == null || user.getRole() == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }
        Role r = user.getRole();
        if (r != Role.INSTITUTION_ADMINISTRATOR
                && r != Role.DEPARTMENT_HEAD
                && r != Role.LAB_MANAGER) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You are not authorized to view cost analytics");
        }
        if (user.getInstitution() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "User institution is missing");
        }
    }

    private Long resolveScopedDepartmentId(User user, Long requestedDepartmentId) {
        if (user.getRole() == Role.DEPARTMENT_HEAD) {
            if (user.getDepartment() == null) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Department Head is not assigned to a department");
            }
            if (requestedDepartmentId != null
                    && !requestedDepartmentId.equals(user.getDepartment().getId())) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Department Head cannot view cost analytics for another department");
            }
            return user.getDepartment().getId();
        }
        return requestedDepartmentId;
    }

    private void validateDateRange(LocalDate fromDate, LocalDate toDate) {
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw new IllegalArgumentException("fromDate cannot be after toDate");
        }
    }

    private static final class EqAccum {
        final Equipment equipment;
        long minutes;
        long chargeCount;
        long maintenanceCount;
        BigDecimal internal = BigDecimal.ZERO;
        BigDecimal external = BigDecimal.ZERO;
        BigDecimal unassigned = BigDecimal.ZERO;
        BigDecimal totalUsage = BigDecimal.ZERO;
        BigDecimal maintenanceCost = BigDecimal.ZERO;

        EqAccum(Equipment equipment) { this.equipment = equipment; }
    }

    private static final class DeptAccum {
        final Long deptId;
        final String deptName;
        long minutes;
        long count;
        BigDecimal internal = BigDecimal.ZERO;
        BigDecimal external = BigDecimal.ZERO;
        BigDecimal unassigned = BigDecimal.ZERO;
        BigDecimal total = BigDecimal.ZERO;

        DeptAccum(Long deptId, String deptName) {
            this.deptId = deptId;
            this.deptName = deptName;
        }
    }
}
