package com.labresource.platform.service;

import com.labresource.platform.dto.TechnicianTaskDTO;
import com.labresource.platform.dto.TechnicianTasksSummaryDTO;
import com.labresource.platform.dto.TechnicianWorkloadDTO;
import com.labresource.platform.entity.*;
import com.labresource.platform.repository.UserRepository;
import com.labresource.platform.repository.WorkOrderRepository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
@Transactional(readOnly = true)
public class TechnicianTaskService {

    private static final List<WorkOrderStatus> ACTIVE_STATUSES = List.of(
            WorkOrderStatus.OPEN,
            WorkOrderStatus.ASSIGNED,
            WorkOrderStatus.IN_PROGRESS
    );

    private final WorkOrderRepository workOrderRepository;
    private final UserRepository userRepository;
    private final ZoneId platformTimeZone;

    public TechnicianTaskService(
            WorkOrderRepository workOrderRepository,
            UserRepository userRepository,
            ZoneId platformTimeZone) {
        this.workOrderRepository = workOrderRepository;
        this.userRepository = userRepository;
        this.platformTimeZone = platformTimeZone;
    }

    public Page<TechnicianTaskDTO> getMyTasks(
            Long technicianId,
            TechnicianTaskBucket bucket,
            WorkOrderStatus status,
            WorkOrderType type,
            MaintenancePriority priority,
            String search,
            int page,
            int size) {

        if (page < 0 || size < 1 || size > 100) {
            throw new IllegalArgumentException("Page must be >= 0 and size between 1 and 100");
        }

        User technician = getUser(technicianId);
        if (technician.getRole() != Role.LAB_TECHNICIAN) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only Lab Technicians can access My Tasks");
        }

        LocalDate today = LocalDate.now(platformTimeZone);
        String query = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);

        List<WorkOrder> allAssigned = workOrderRepository
                .findByAssignedTechnician_IdOrderByCreatedAtDesc(technicianId);

        List<TechnicianTaskDTO> filtered = allAssigned.stream()
                .filter(wo -> {
                    if (status != null) {
                        return wo.getStatus() == status;
                    }
                    // By default show active tasks unless COMPLETED/CANCELLED explicitly filtered
                    return ACTIVE_STATUSES.contains(wo.getStatus());
                })
                .filter(wo -> type == null || wo.getType() == type)
                .filter(wo -> priority == null || wo.getPriority() == priority)
                .map(wo -> toTaskDTO(wo, today))
                .filter(dto -> bucket == null
                        || bucket == TechnicianTaskBucket.ALL
                        || dto.getDueBucket() == bucket)
                .filter(dto -> query.isEmpty() || matchesSearch(dto, query))
                .sorted(priorityAndDueComparator())
                .toList();

        int fromIndex = Math.min(page * size, filtered.size());
        int toIndex = Math.min(fromIndex + size, filtered.size());

        return new PageImpl<>(
                filtered.subList(fromIndex, toIndex),
                PageRequest.of(page, size),
                filtered.size()
        );
    }

    public TechnicianTasksSummaryDTO getMyTasksSummary(Long technicianId) {
        User technician = getUser(technicianId);
        if (technician.getRole() != Role.LAB_TECHNICIAN) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only Lab Technicians can access My Tasks summary");
        }

        LocalDate today = LocalDate.now(platformTimeZone);
        List<Long> techIds = List.of(technicianId);

        // Grouped status counts via DB query
        List<Object[]> groupedStatus =
                workOrderRepository.countGroupedByTechnicianAndStatus(techIds);
        long assignedCount = 0;
        long inProgressCount = 0;
        long completedCount = 0;
        LocalDate nextDueDate = null;

        for (Object[] row : groupedStatus) {
            WorkOrderStatus st = (WorkOrderStatus) row[1];
            long count = ((Number) row[2]).longValue();
            LocalDate minDate = (LocalDate) row[3];
            if (st == WorkOrderStatus.ASSIGNED) {
                assignedCount = count;
            } else if (st == WorkOrderStatus.IN_PROGRESS) {
                inProgressCount = count;
            } else if (st == WorkOrderStatus.COMPLETED) {
                completedCount = count;
            }
            if (ACTIVE_STATUSES.contains(st) && minDate != null) {
                if (nextDueDate == null || minDate.isBefore(nextDueDate)) {
                    nextDueDate = minDate;
                }
            }
        }

        List<WorkOrder> activeTasks = workOrderRepository
                .findByAssignedTechnician_IdInAndStatusInOrderByScheduledDateAscCreatedAtDesc(
                        techIds, ACTIVE_STATUSES);

        long overdue = 0;
        long dueToday = 0;
        long dueThisWeek = 0;
        long later = 0;

        for (WorkOrder wo : activeTasks) {
            LocalDate dueDate = resolveEffectiveDueDate(wo);
            TechnicianTaskBucket bucket = classifyBucket(dueDate, today);
            switch (bucket) {
                case OVERDUE -> overdue++;
                case TODAY -> dueToday++;
                case THIS_WEEK -> dueThisWeek++;
                default -> later++;
            }
            if (dueDate != null && (nextDueDate == null || dueDate.isBefore(nextDueDate))) {
                nextDueDate = dueDate;
            }
        }

        TechnicianTasksSummaryDTO summary = new TechnicianTasksSummaryDTO();
        summary.setTotalActive(activeTasks.size());
        summary.setAssignedCount(assignedCount);
        summary.setInProgressCount(inProgressCount);
        summary.setCompletedCount(completedCount);
        summary.setOverdueCount(overdue);
        summary.setDueTodayCount(dueToday);
        summary.setDueThisWeekCount(dueThisWeek);
        summary.setLaterCount(later);
        summary.setNextDueDate(nextDueDate);
        return summary;
    }

    public List<TechnicianWorkloadDTO> getInstitutionTechnicianWorkload(Long userId) {
        User requester = getUser(userId);
        if (requester.getRole() != Role.LAB_MANAGER
                && requester.getRole() != Role.INSTITUTION_ADMINISTRATOR) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only Lab Managers and Institution Administrators can view technician workload");
        }
        if (requester.getInstitution() == null) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Institution information is missing");
        }

        Long institutionId = requester.getInstitution().getId();
        List<User> technicians = userRepository.findByRoleAndInstitution_Id(
                Role.LAB_TECHNICIAN, institutionId);

        if (technicians.isEmpty()) {
            return List.of();
        }

        List<Long> techIds = technicians.stream().map(User::getId).toList();
        LocalDate today = LocalDate.now(platformTimeZone);

        // Grouped queries to avoid N+1
        Map<Long, Map<WorkOrderStatus, Long>> countsByTech = new HashMap<>();
        Map<Long, LocalDate> minDueByTech = new HashMap<>();

        for (Object[] row : workOrderRepository.countGroupedByTechnicianAndStatus(techIds)) {
            Long techId = ((Number) row[0]).longValue();
            WorkOrderStatus st = (WorkOrderStatus) row[1];
            long count = ((Number) row[2]).longValue();
            LocalDate minDate = (LocalDate) row[3];

            countsByTech.computeIfAbsent(techId, k -> new EnumMap<>(WorkOrderStatus.class))
                    .put(st, count);
            if (ACTIVE_STATUSES.contains(st) && minDate != null) {
                minDueByTech.merge(techId, minDate,
                        (a, b) -> a.isBefore(b) ? a : b);
            }
        }

        Map<Long, Long> overdueByTech = new HashMap<>();
        for (Object[] row : workOrderRepository.countOverdueGroupedByTechnician(
                techIds, ACTIVE_STATUSES, today)) {
            Long techId = ((Number) row[0]).longValue();
            long overdueCount = ((Number) row[1]).longValue();
            overdueByTech.put(techId, overdueCount);
        }

        Map<Long, List<TechnicianTaskDTO>> activeTasksByTech = new HashMap<>();
        for (WorkOrder wo : workOrderRepository
                .findByAssignedTechnician_IdInAndStatusInOrderByScheduledDateAscCreatedAtDesc(
                        techIds, ACTIVE_STATUSES)) {
            Long techId = wo.getAssignedTechnician().getId();
            activeTasksByTech.computeIfAbsent(techId, k -> new ArrayList<>())
                    .add(toTaskDTO(wo, today));
        }

        List<TechnicianWorkloadDTO> result = new ArrayList<>(technicians.size());
        for (User tech : technicians) {
            Map<WorkOrderStatus, Long> statusCounts =
                    countsByTech.getOrDefault(tech.getId(), Map.of());

            long assigned = statusCounts.getOrDefault(WorkOrderStatus.ASSIGNED, 0L);
            long inProgress = statusCounts.getOrDefault(WorkOrderStatus.IN_PROGRESS, 0L);
            long completed = statusCounts.getOrDefault(WorkOrderStatus.COMPLETED, 0L);
            long activeTotal = assigned + inProgress;
            long overdue = overdueByTech.getOrDefault(tech.getId(), 0L);

            TechnicianWorkloadDTO dto = new TechnicianWorkloadDTO();
            dto.setTechnicianId(tech.getId());
            dto.setFullName(tech.getFullName());
            dto.setEmail(tech.getEmail());
            if (tech.getDepartment() != null) {
                dto.setDepartmentId(tech.getDepartment().getId());
                dto.setDepartmentName(tech.getDepartment().getName());
            }
            dto.setAssignedCount(assigned);
            dto.setInProgressCount(inProgress);
            dto.setActiveTaskCount(activeTotal);
            dto.setCompletedCount(completed);
            dto.setOverdueCount(overdue);
            dto.setNextDueDate(minDueByTech.get(tech.getId()));
            dto.setAvailabilityStatus(
                    activeTotal == 0 ? "AVAILABLE"
                            : activeTotal <= 2 ? "BUSY"
                            : "HIGH_LOAD"
            );
            dto.setAssignedTasks(
                    activeTasksByTech.getOrDefault(tech.getId(), List.of())
            );
            result.add(dto);
        }

        result.sort(Comparator.comparingLong(TechnicianWorkloadDTO::getActiveTaskCount)
                .thenComparing(TechnicianWorkloadDTO::getFullName, String.CASE_INSENSITIVE_ORDER));
        return result;
    }

    private TechnicianTaskDTO toTaskDTO(WorkOrder wo, LocalDate today) {
        TechnicianTaskDTO dto = new TechnicianTaskDTO();
        dto.setWorkOrderId(wo.getId());
        dto.setWorkOrderNumber(wo.getWorkOrderNumber());
        dto.setTitle(wo.getTitle());
        dto.setDescription(wo.getDescription());
        dto.setType(wo.getType());
        dto.setStatus(wo.getStatus());
        dto.setPriority(wo.getPriority());

        Equipment eq = wo.getEquipment();
        if (eq != null) {
            dto.setEquipmentId(eq.getId());
            dto.setEquipmentName(eq.getName());
            dto.setAssetTag(eq.getAssetTag());
            dto.setEquipmentStatus(eq.getStatus() != null ? eq.getStatus().name() : null);
            if (eq.getDepartment() != null) {
                dto.setDepartmentName(eq.getDepartment().getName());
            }
        }

        LocalDate dueDate = resolveEffectiveDueDate(wo);
        dto.setScheduledDate(wo.getScheduledDate());
        dto.setEffectiveDueDate(dueDate);
        dto.setExpectedStartAt(toPlatformTime(wo.getExpectedStartAt()));
        dto.setExpectedEndAt(toPlatformTime(wo.getExpectedEndAt()));
        dto.setActualStartAt(toPlatformTime(wo.getActualStartAt()));
        dto.setActualEndAt(toPlatformTime(wo.getActualEndAt()));
        dto.setCreatedAt(wo.getCreatedAt());

        dto.setDueBucket(classifyBucket(dueDate, today));
        if (dueDate != null) {
            dto.setDaysUntilDue(ChronoUnit.DAYS.between(today, dueDate));
        }
        return dto;
    }

    private LocalDate resolveEffectiveDueDate(WorkOrder wo) {
        if (wo.getScheduledDate() != null) {
            return wo.getScheduledDate();
        }
        if (wo.getExpectedEndAt() != null) {
            return toPlatformTime(wo.getExpectedEndAt()).toLocalDate();
        }
        return null;
    }

    private TechnicianTaskBucket classifyBucket(LocalDate dueDate, LocalDate today) {
        if (dueDate == null) {
            return TechnicianTaskBucket.LATER;
        }
        if (dueDate.isBefore(today)) {
            return TechnicianTaskBucket.OVERDUE;
        }
        if (dueDate.isEqual(today)) {
            return TechnicianTaskBucket.TODAY;
        }
        if (!dueDate.isAfter(today.plusDays(7))) {
            return TechnicianTaskBucket.THIS_WEEK;
        }
        return TechnicianTaskBucket.LATER;
    }

    private Comparator<TechnicianTaskDTO> priorityAndDueComparator() {
        return Comparator
                .comparingInt((TechnicianTaskDTO dto) -> priorityRank(dto.getPriority()))
                .thenComparing(TechnicianTaskDTO::getEffectiveDueDate,
                        Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(TechnicianTaskDTO::getCreatedAt,
                        Comparator.nullsLast(Comparator.reverseOrder()));
    }

    private int priorityRank(MaintenancePriority p) {
        if (p == null) return 4;
        return switch (p) {
            case CRITICAL -> 0;
            case HIGH -> 1;
            case MEDIUM -> 2;
            case LOW -> 3;
        };
    }

    private boolean matchesSearch(TechnicianTaskDTO dto, String query) {
        return contains(dto.getWorkOrderNumber(), query)
                || contains(dto.getTitle(), query)
                || contains(dto.getDescription(), query)
                || contains(dto.getEquipmentName(), query)
                || contains(dto.getAssetTag(), query)
                || contains(dto.getDepartmentName(), query);
    }

    private boolean contains(String val, String query) {
        return val != null && val.toLowerCase(Locale.ROOT).contains(query);
    }

    private LocalDateTime toPlatformTime(LocalDateTime utcTime) {
        if (utcTime == null) return null;
        return utcTime.atZone(ZoneOffset.UTC)
                .withZoneSameInstant(platformTimeZone)
                .toLocalDateTime();
    }

    private User getUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "User not found"));
    }
}
