package com.labresource.platform.service;

import com.labresource.platform.dto.*;
import com.labresource.platform.entity.*;
import com.labresource.platform.repository.*;

import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Service
public class WorkOrderService {

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "createdAt", "updatedAt", "scheduledDate", "priority", "status", "workOrderNumber", "type"
    );

    private final WorkOrderRepository workOrderRepository;
    private final EquipmentRepository equipmentRepository;
    private final UserRepository userRepository;
    private final ServiceLogRepository serviceLogRepository;
    private final PreventiveMaintenanceScheduleRepository scheduleRepository;
    private final BookingRepository bookingRepository;
    private final WaitlistRepository waitlistRepository;
    private final MaintenanceRecordRepository maintenanceRecordRepository;
    private final CalibrationRecordRepository calibrationRecordRepository;
    private final StoredFileRepository storedFileRepository;
    private final BookingService bookingService;
    private final WaitlistService waitlistService;
    private final LiveEquipmentWebSocketService liveEquipmentWebSocketService;
    private final WorkOrderNumberService workOrderNumberService;
    private final ZoneId platformTimeZone;

    public WorkOrderService(
            WorkOrderRepository workOrderRepository,
            EquipmentRepository equipmentRepository,
            UserRepository userRepository,
            ServiceLogRepository serviceLogRepository,
            PreventiveMaintenanceScheduleRepository scheduleRepository,
            BookingRepository bookingRepository,
            WaitlistRepository waitlistRepository,
            MaintenanceRecordRepository maintenanceRecordRepository,
            CalibrationRecordRepository calibrationRecordRepository,
            StoredFileRepository storedFileRepository,
            BookingService bookingService,
            WaitlistService waitlistService,
            LiveEquipmentWebSocketService liveEquipmentWebSocketService,
            WorkOrderNumberService workOrderNumberService,
            ZoneId platformTimeZone) {

        this.workOrderRepository = workOrderRepository;
        this.equipmentRepository = equipmentRepository;
        this.userRepository = userRepository;
        this.serviceLogRepository = serviceLogRepository;
        this.scheduleRepository = scheduleRepository;
        this.bookingRepository = bookingRepository;
        this.waitlistRepository = waitlistRepository;
        this.maintenanceRecordRepository = maintenanceRecordRepository;
        this.calibrationRecordRepository = calibrationRecordRepository;
        this.storedFileRepository = storedFileRepository;
        this.bookingService = bookingService;
        this.waitlistService = waitlistService;
        this.liveEquipmentWebSocketService = liveEquipmentWebSocketService;
        this.workOrderNumberService = workOrderNumberService;
        this.platformTimeZone = platformTimeZone;
    }

    // =========================
    // TIME HELPERS
    // =========================

    private LocalDateTime toUtc(LocalDateTime platformTime) {
        return platformTime.atZone(platformTimeZone)
                .withZoneSameInstant(ZoneOffset.UTC)
                .toLocalDateTime();
    }

    private LocalDateTime toPlatformTime(LocalDateTime utcTime) {
        if (utcTime == null) {
            return null;
        }
        return utcTime.atZone(ZoneOffset.UTC)
                .withZoneSameInstant(platformTimeZone)
                .toLocalDateTime();
    }

    private LocalDateTime nowUtc() {
        return LocalDateTime.now(ZoneOffset.UTC);
    }

    // =========================
    // COMMON HELPERS
    // =========================

    private WorkOrder getWorkOrder(Long id) {
        return workOrderRepository.findById(id)
                .orElseThrow(() ->
                        new IllegalArgumentException("Work order not found"));
    }

    private WorkOrder getDetailedWorkOrder(Long id) {
        return workOrderRepository.findDetailedById(id)
                .orElseThrow(() ->
                        new IllegalArgumentException("Work order not found"));
    }

    private User getUser(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() ->
                        new IllegalArgumentException("User not found"));
    }

    private void requireLabManager(User user) {
        if (user.getRole() != Role.LAB_MANAGER) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only Lab Managers can perform this action");
        }
    }

    private void requireMaintenanceViewer(User user) {
        if (user.getRole() != Role.LAB_MANAGER
                && user.getRole() != Role.INSTITUTION_ADMINISTRATOR
                && user.getRole() != Role.LAB_TECHNICIAN) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You are not authorized to access work orders");
        }
        if (user.getInstitution() == null) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Institution information is missing");
        }
    }

    private void validateWorkOrderReadAccess(User user, WorkOrder workOrder) {
        requireMaintenanceViewer(user);
        validateSameInstitution(user, workOrder.getEquipment());

        if (user.getRole() == Role.LAB_TECHNICIAN) {
            if (workOrder.getAssignedTechnician() == null
                    || !workOrder.getAssignedTechnician().getId().equals(user.getId())) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "You can only access work orders assigned to you");
            }
        }
    }

    private void validateAssignedTechnicianOrManager(User user, WorkOrder workOrder) {
        validateSameInstitution(user, workOrder.getEquipment());
        if (user.getRole() == Role.LAB_MANAGER) {
            return;
        }
        if (user.getRole() == Role.LAB_TECHNICIAN
                && workOrder.getAssignedTechnician() != null
                && workOrder.getAssignedTechnician().getId().equals(user.getId())) {
            return;
        }
        throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "Only the assigned technician or a Lab Manager can perform this action");
    }

    private void validateSameInstitution(User user, Equipment equipment) {
        if (user.getInstitution() == null
                || equipment.getDepartment() == null
                || equipment.getDepartment().getInstitution() == null) {

            throw new IllegalArgumentException(
                    "Institution information is missing");
        }

        Long userInstitutionId = user.getInstitution().getId();

        Long equipmentInstitutionId = equipment.getDepartment()
                .getInstitution()
                .getId();

        if (!userInstitutionId.equals(equipmentInstitutionId)) {
            throw new IllegalArgumentException(
                    "You can only manage equipment belonging to your institution");
        }
    }

    private void validateAssignedTechnician(
            User technician,
            WorkOrder workOrder) {

        if (technician.getRole() != Role.LAB_TECHNICIAN) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only Lab Technicians can perform this action");
        }

        if (workOrder.getAssignedTechnician() == null
                || !workOrder.getAssignedTechnician().getId()
                .equals(technician.getId())) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only the assigned technician can perform this action");
        }

        validateSameInstitution(technician, workOrder.getEquipment());
    }

    private void addLog(
            WorkOrder workOrder,
            User performedBy,
            String action,
            WorkOrderStatus previousStatus,
            WorkOrderStatus newStatus,
            String notes) {

        ServiceLog log = new ServiceLog();

        log.setWorkOrder(workOrder);
        log.setPerformedBy(performedBy);
        log.setAction(action);
        log.setPreviousStatus(previousStatus);
        log.setNewStatus(newStatus);
        log.setNotes(notes);

        serviceLogRepository.save(log);
    }

    private String generateWorkOrderNumber() {
        return workOrderNumberService.generateWorkOrderNumber();
    }

    /**
     * Checks whether an IN_USE booking overlaps the given time interval.
     */
    private boolean hasActiveBooking(
            Long equipmentId,
            LocalDateTime start,
            LocalDateTime end) {

        return bookingRepository.existsOverlappingBooking(
                equipmentId,
                start,
                end,
                List.of(BookingStatus.IN_USE)
        );
    }

    /**
     * Checks for an IN_USE booking at a specific instant.
     *
     * A one-nanosecond interval is used so the repository's overlap
     * condition can identify a booking active at the current instant.
     */
    private boolean hasBookingAtInstant(
            Long equipmentId,
            LocalDateTime instant) {

        return hasActiveBooking(
                equipmentId,
                instant,
                instant.plusNanos(1)
        );
    }

    /**
     * Restores equipment after maintenance only if the equipment is still
     * marked UNDER_MAINTENANCE and no other Work Order is in progress.
     */
    private void restoreEquipmentAfterMaintenance(
            Equipment equipment,
            Long currentWorkOrderId) {

        if (equipment.getStatus() != EquipmentStatus.UNDER_MAINTENANCE) {
            return;
        }

        boolean anotherWorkOrderActive =
                workOrderRepository
                        .existsByEquipment_IdAndStatusAndIdNot(
                                equipment.getId(),
                                WorkOrderStatus.IN_PROGRESS,
                                currentWorkOrderId
                        );

        boolean legacyMaintenanceActive =
                maintenanceRecordRepository.existsByEquipmentIdAndStatusIn(
                        equipment.getId(),
                        List.of(MaintenanceStatus.IN_PROGRESS)
                );

        if (anotherWorkOrderActive || legacyMaintenanceActive) {
            return;
        }

        LocalDateTime now = nowUtc();

        if (hasBookingAtInstant(equipment.getId(), now)) {
            equipment.setStatus(EquipmentStatus.BOOKED);
        } else {
            equipment.setStatus(EquipmentStatus.AVAILABLE);
        }

        equipmentRepository.save(equipment);
    }

    // =========================
    // CREATE WORK ORDER
    // =========================

    @Transactional
    public WorkOrder createWorkOrder(
            WorkOrderCreateDTO dto,
            Long creatorId) {

        if (dto == null) {
            throw new IllegalArgumentException(
                    "Work order details are required");
        }

        User creator = getUser(creatorId);
        requireLabManager(creator);

        Equipment equipment = equipmentRepository.findById(
                dto.getEquipmentId()
        ).orElseThrow(() ->
                new IllegalArgumentException("Equipment not found"));

        validateSameInstitution(creator, equipment);

        if (dto.getType() == null || dto.getPriority() == null) {
            throw new IllegalArgumentException(
                    "Work order type and priority are required");
        }

        if (dto.getTitle() == null || dto.getTitle().isBlank()) {
            throw new IllegalArgumentException(
                    "Work order title is required");
        }

        // Expected start and end must either both be present or both absent.
        if ((dto.getExpectedStartAt() == null)
                != (dto.getExpectedEndAt() == null)) {

            throw new IllegalArgumentException(
                    "Expected start time and end time must both be provided");
        }

        if (dto.getExpectedStartAt() != null
                && !dto.getExpectedEndAt()
                .isAfter(dto.getExpectedStartAt())) {

            throw new IllegalArgumentException(
                    "Expected end time must be after expected start time");
        }

        if (dto.getExpectedStartAt() != null
                && dto.getExpectedStartAt()
                .isBefore(LocalDateTime.now(platformTimeZone))) {

            throw new IllegalArgumentException(
                    "Expected maintenance start time cannot be in the past");
        }

        WorkOrder workOrder = new WorkOrder();

        workOrder.setWorkOrderNumber(generateWorkOrderNumber());
        workOrder.setEquipment(equipment);
        workOrder.setCreatedBy(creator);
        workOrder.setType(dto.getType());
        workOrder.setPriority(dto.getPriority());
        workOrder.setTitle(dto.getTitle().trim());
        workOrder.setDescription(dto.getDescription());
        workOrder.setScheduledDate(dto.getScheduledDate());

        workOrder.setExpectedStartAt(
                dto.getExpectedStartAt() == null
                        ? null
                        : toUtc(dto.getExpectedStartAt()));

        workOrder.setExpectedEndAt(
                dto.getExpectedEndAt() == null
                        ? null
                        : toUtc(dto.getExpectedEndAt()));

        workOrder.setStatus(WorkOrderStatus.OPEN);

        WorkOrder saved = workOrderRepository.save(workOrder);

        addLog(
                saved,
                creator,
                "CREATED",
                null,
                WorkOrderStatus.OPEN,
                "Work order created"
        );

        return getDetailedWorkOrder(saved.getId());
    }

    // =========================
    // RETRIEVE WORK ORDERS
    // =========================

    @Transactional(readOnly = true)
    public Page<WorkOrder> searchWorkOrders(
            Long userId,
            WorkOrderStatus status,
            WorkOrderType type,
            MaintenancePriority priority,
            Long equipmentId,
            Long technicianId,
            LocalDate fromDate,
            LocalDate toDate,
            String search,
            boolean assignedToMe,
            int page,
            int size,
            String sortBy,
            String sortDir) {

        User user = getUser(userId);
        requireMaintenanceViewer(user);

        if (page < 0 || size < 1 || size > 100) {
            throw new IllegalArgumentException("Page must be >= 0 and size between 1 and 100");
        }

        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw new IllegalArgumentException("From date cannot be after To date");
        }

        Long institutionId = user.getInstitution().getId();
        boolean isTechnician = user.getRole() == Role.LAB_TECHNICIAN;

        Specification<WorkOrder> spec = (root, query, cb) -> {
            Join<WorkOrder, Equipment> equipmentJoin = root.join("equipment", JoinType.INNER);
            Join<Equipment, Department> departmentJoin = equipmentJoin.join("department", JoinType.INNER);
            Join<WorkOrder, User> techJoin = root.join("assignedTechnician", JoinType.LEFT);

            List<Predicate> predicates = new ArrayList<>();

            predicates.add(cb.equal(departmentJoin.get("institution").get("id"), institutionId));

            if (isTechnician || assignedToMe) {
                predicates.add(cb.equal(techJoin.get("id"), userId));
            } else if (technicianId != null) {
                predicates.add(cb.equal(techJoin.get("id"), technicianId));
            }

            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }

            if (type != null) {
                predicates.add(cb.equal(root.get("type"), type));
            }

            if (priority != null) {
                predicates.add(cb.equal(root.get("priority"), priority));
            }

            if (equipmentId != null) {
                predicates.add(cb.equal(equipmentJoin.get("id"), equipmentId));
            }

            if (fromDate != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), fromDate.atStartOfDay()));
            }

            if (toDate != null) {
                predicates.add(cb.lessThan(root.get("createdAt"), toDate.plusDays(1).atStartOfDay()));
            }

            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase() + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("workOrderNumber")), pattern),
                        cb.like(cb.lower(root.get("title")), pattern),
                        cb.like(cb.lower(cb.coalesce(root.get("description"), "")), pattern),
                        cb.like(cb.lower(equipmentJoin.get("name")), pattern),
                        cb.like(cb.lower(cb.coalesce(equipmentJoin.get("assetTag"), "")), pattern),
                        cb.like(cb.lower(cb.coalesce(techJoin.get("fullName"), "")), pattern)
                ));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };

        String sortField = (sortBy != null && ALLOWED_SORT_FIELDS.contains(sortBy))
                ? sortBy
                : "createdAt";
        Sort.Direction direction = "asc".equalsIgnoreCase(sortDir)
                ? Sort.Direction.ASC
                : Sort.Direction.DESC;

        Pageable pageable = PageRequest.of(page, size, Sort.by(direction, sortField));
        return workOrderRepository.findAll(spec, pageable);
    }

    @Transactional(readOnly = true)
    public WorkOrder getWorkOrderById(Long id, Long userId) {
        User user = getUser(userId);
        WorkOrder workOrder = getDetailedWorkOrder(id);
        validateWorkOrderReadAccess(user, workOrder);
        return workOrder;
    }

    @Transactional(readOnly = true)
    public List<WorkOrder> getWorkOrdersByEquipment(Long equipmentId, Long userId) {
        User user = getUser(userId);
        requireMaintenanceViewer(user);

        Equipment equipment = equipmentRepository.findById(equipmentId)
                .orElseThrow(() -> new IllegalArgumentException("Equipment not found"));
        validateSameInstitution(user, equipment);

        List<WorkOrder> list = workOrderRepository
                .findByEquipment_IdOrderByCreatedAtDesc(equipmentId);

        if (user.getRole() == Role.LAB_TECHNICIAN) {
            return list.stream()
                    .filter(wo -> wo.getAssignedTechnician() != null
                            && wo.getAssignedTechnician().getId().equals(userId))
                    .toList();
        }
        return list;
    }

    @Transactional(readOnly = true)
    public List<WorkOrder> getWorkOrdersAssignedToTechnician(
            Long technicianId) {

        User tech = getUser(technicianId);
        if (tech.getRole() != Role.LAB_TECHNICIAN) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only Lab Technicians have assigned work orders");
        }

        return workOrderRepository
                .findByAssignedTechnician_IdOrderByCreatedAtDesc(technicianId);
    }

    @Transactional(readOnly = true)
    public List<WorkOrder> getWorkOrdersByStatus(WorkOrderStatus status, Long userId) {

        if (status == null) {
            throw new IllegalArgumentException(
                    "Work order status is required");
        }

        User user = getUser(userId);
        requireMaintenanceViewer(user);
        Long institutionId = user.getInstitution().getId();

        return workOrderRepository
                .findByStatusOrderByCreatedAtDesc(status)
                .stream()
                .filter(wo -> wo.getEquipment() != null
                        && wo.getEquipment().getDepartment() != null
                        && wo.getEquipment().getDepartment().getInstitution() != null
                        && wo.getEquipment().getDepartment().getInstitution().getId().equals(institutionId))
                .filter(wo -> user.getRole() != Role.LAB_TECHNICIAN
                        || (wo.getAssignedTechnician() != null
                        && wo.getAssignedTechnician().getId().equals(userId)))
                .toList();
    }

    // =========================
    // ASSIGN / REASSIGN TECHNICIAN
    // =========================

    @Transactional
    public WorkOrder assignTechnician(
            Long workOrderId,
            WorkOrderAssignDTO dto,
            Long managerId) {

        if (dto == null || dto.getTechnicianId() == null) {
            throw new IllegalArgumentException(
                    "Technician ID is required");
        }

        User manager = getUser(managerId);
        requireLabManager(manager);

        WorkOrder workOrder = getWorkOrder(workOrderId);

        validateSameInstitution(manager, workOrder.getEquipment());

        if (workOrder.getStatus() == WorkOrderStatus.COMPLETED
                || workOrder.getStatus() == WorkOrderStatus.CANCELLED
                || workOrder.getStatus() == WorkOrderStatus.IN_PROGRESS) {

            throw new IllegalArgumentException(
                    "Technician cannot be assigned in the current work order status");
        }

        User technician = getUser(dto.getTechnicianId());

        if (technician.getRole() != Role.LAB_TECHNICIAN) {
            throw new IllegalArgumentException(
                    "Selected user is not a Lab Technician");
        }

        validateSameInstitution(technician, workOrder.getEquipment());

        WorkOrderStatus previousStatus = workOrder.getStatus();
        User previousTechnician = workOrder.getAssignedTechnician();
        boolean isReassignment = previousTechnician != null;

        workOrder.setAssignedTechnician(technician);
        workOrder.setStatus(WorkOrderStatus.ASSIGNED);

        WorkOrder saved = workOrderRepository.save(workOrder);

        String action = isReassignment ? "REASSIGNED" : "ASSIGNED";
        String note = isReassignment
                ? "Reassigned from " + previousTechnician.getFullName() + " to " + technician.getFullName()
                : "Assigned to technician: " + technician.getFullName();

        addLog(
                saved,
                manager,
                action,
                previousStatus,
                WorkOrderStatus.ASSIGNED,
                note
        );

        return getDetailedWorkOrder(saved.getId());
    }

    // =========================
    // PREVIEW MAINTENANCE IMPACT
    // =========================

    @Transactional(readOnly = true)
    public MaintenanceImpactPreviewDTO previewStartImpact(
            Long workOrderId,
            LocalDateTime expectedEndAtPlatform,
            Long userId) {

        if (expectedEndAtPlatform == null) {
            throw new IllegalArgumentException(
                    "Expected maintenance end time is required");
        }

        User user = getUser(userId);
        WorkOrder workOrder = getWorkOrder(workOrderId);
        validateAssignedTechnicianOrManager(user, workOrder);

        if (workOrder.getStatus() != WorkOrderStatus.ASSIGNED) {
            throw new IllegalArgumentException(
                    "Only assigned work orders can be started");
        }

        LocalDateTime startUtc = nowUtc();
        LocalDateTime endUtc = toUtc(expectedEndAtPlatform);

        if (!endUtc.isAfter(startUtc)) {
            throw new IllegalArgumentException(
                    "Expected end time must be in the future");
        }

        return buildImpactPreview(workOrder, startUtc, endUtc);
    }

    @Transactional(readOnly = true)
    public MaintenanceImpactPreviewDTO previewExtendImpact(
            Long workOrderId,
            LocalDateTime newExpectedEndAtPlatform,
            Long userId) {

        if (newExpectedEndAtPlatform == null) {
            throw new IllegalArgumentException(
                    "New expected end time is required");
        }

        User user = getUser(userId);
        WorkOrder workOrder = getWorkOrder(workOrderId);
        validateAssignedTechnicianOrManager(user, workOrder);

        if (workOrder.getStatus() != WorkOrderStatus.IN_PROGRESS) {
            throw new IllegalArgumentException(
                    "Only in-progress work orders can be extended");
        }

        LocalDateTime oldEndUtc = workOrder.getExpectedEndAt();
        LocalDateTime newEndUtc = toUtc(newExpectedEndAtPlatform);
        LocalDateTime now = nowUtc();

        if (oldEndUtc == null || !newEndUtc.isAfter(oldEndUtc)) {
            throw new IllegalArgumentException(
                    "New expected end time must be later than the current expected end time");
        }

        if (!newEndUtc.isAfter(now)) {
            throw new IllegalArgumentException(
                    "New expected end time must be in the future");
        }

        return buildImpactPreview(workOrder, oldEndUtc, newEndUtc);
    }

    private MaintenanceImpactPreviewDTO buildImpactPreview(
            WorkOrder workOrder,
            LocalDateTime windowStartUtc,
            LocalDateTime windowEndUtc) {

        Equipment equipment = workOrder.getEquipment();

        List<Booking> activeBookings = bookingRepository.findOverlappingBookings(
                equipment.getId(),
                windowStartUtc,
                windowEndUtc,
                List.of(BookingStatus.IN_USE)
        );

        List<Booking> cancellableBookings = bookingRepository.findOverlappingBookings(
                equipment.getId(),
                windowStartUtc,
                windowEndUtc,
                List.of(BookingStatus.PENDING, BookingStatus.APPROVED)
        );

        List<MaintenanceAffectedBookingDTO> affectedDtos = cancellableBookings.stream()
                .map(b -> {
                    MaintenanceAffectedBookingDTO dto = new MaintenanceAffectedBookingDTO();
                    dto.setBookingId(b.getId());
                    if (b.getUser() != null) {
                        dto.setUserId(b.getUser().getId());
                        dto.setUserName(b.getUser().getFullName());
                    }
                    dto.setEquipmentId(equipment.getId());
                    dto.setEquipmentName(equipment.getName());
                    dto.setStartTime(toPlatformTime(b.getStartTime()));
                    dto.setEndTime(toPlatformTime(b.getEndTime()));
                    dto.setCurrentStatus(b.getStatus());
                    dto.setCancellationReason("Equipment under maintenance");
                    return dto;
                })
                .toList();

        List<Waitlist> notifiedOffers = waitlistRepository
                .findByEquipment_IdAndStatusOrderByCreatedAtAsc(
                        equipment.getId(),
                        WaitlistStatus.NOTIFIED
                );

        List<WaitlistResponseDTO> affectedWaitlist = notifiedOffers.stream()
                .filter(w -> w.getOfferedStartTime() != null
                        && w.getOfferedEndTime() != null
                        && windowStartUtc.isBefore(w.getOfferedEndTime())
                        && windowEndUtc.isAfter(w.getOfferedStartTime()))
                .map(WaitlistResponseDTO::new)
                .toList();

        MaintenanceImpactPreviewDTO preview = new MaintenanceImpactPreviewDTO();
        preview.setWorkOrderId(workOrder.getId());
        preview.setEquipmentId(equipment.getId());
        preview.setEquipmentName(equipment.getName());
        preview.setStartAt(toPlatformTime(windowStartUtc));
        preview.setExpectedEndAt(toPlatformTime(windowEndUtc));
        preview.setHasActiveBookingConflict(!activeBookings.isEmpty());
        preview.setActiveBookingConflictCount(activeBookings.size());
        preview.setAffectedBookings(affectedDtos);
        preview.setAffectedWaitlistOffersCount(affectedWaitlist.size());
        preview.setAffectedWaitlistOffers(affectedWaitlist);
        return preview;
    }

    // =========================
    // START WORK ORDER
    // =========================

    @Transactional
    public WorkOrder startWorkOrder(
            Long workOrderId,
            WorkOrderActionDTO dto,
            Long technicianId) {

        if (dto == null || dto.getExpectedEndAt() == null) {
            throw new IllegalArgumentException(
                    "Expected maintenance end time is required");
        }

        User technician = getUser(technicianId);
        WorkOrder workOrder = getWorkOrder(workOrderId);

        validateAssignedTechnician(technician, workOrder);

        if (workOrder.getStatus() != WorkOrderStatus.ASSIGNED) {
            throw new IllegalArgumentException(
                    "Only assigned work orders can be started");
        }

        LocalDateTime start = nowUtc();
        LocalDateTime expectedEnd = toUtc(dto.getExpectedEndAt());

        if (!expectedEnd.isAfter(start)) {
            throw new IllegalArgumentException(
                    "Expected end time must be in the future");
        }

        Equipment equipment = workOrder.getEquipment();

        if (equipment.getStatus() == EquipmentStatus.RETIRED
                || equipment.getStatus() == EquipmentStatus.OUT_OF_SERVICE) {

            throw new IllegalArgumentException(
                    "This equipment cannot enter maintenance");
        }

        if (equipment.getStatus() == EquipmentStatus.UNDER_MAINTENANCE) {
            throw new IllegalArgumentException(
                    "This equipment is already under maintenance");
        }

        // Prevent maintenance from interrupting an active booking.
        if (hasActiveBooking(equipment.getId(), start, expectedEnd)) {
            throw new IllegalArgumentException(
                    "Maintenance cannot start because this equipment has an active booking during the maintenance period");
        }

        WorkOrderStatus previousStatus = workOrder.getStatus();

        workOrder.setStatus(WorkOrderStatus.IN_PROGRESS);
        workOrder.setActualStartAt(start);
        workOrder.setDowntimeStartAt(start);
        workOrder.setExpectedEndAt(expectedEnd);

        equipment.setStatus(EquipmentStatus.UNDER_MAINTENANCE);

        equipmentRepository.save(equipment);
        WorkOrder saved = workOrderRepository.save(workOrder);

        // Cancel future PENDING/APPROVED bookings overlapping maintenance.
        bookingService.cancelBookingsForMaintenance(
                equipment.getId(),
                start,
                expectedEnd
        );

        waitlistService.expireOffersForMaintenance(
                equipment.getId(),
                start,
                expectedEnd
        );

        addLog(
                saved,
                technician,
                "STARTED",
                previousStatus,
                WorkOrderStatus.IN_PROGRESS,
                dto.getNotes() == null
                        ? "Maintenance work started"
                        : dto.getNotes()
        );

        liveEquipmentWebSocketService.broadcastEquipmentStatus();

        return getDetailedWorkOrder(saved.getId());
    }

    // =========================
    // COMPLETE WORK ORDER
    // =========================

    @Transactional
    public WorkOrder completeWorkOrder(
            Long workOrderId,
            WorkOrderActionDTO dto,
            Long technicianId) {

        if (dto == null) {
            throw new IllegalArgumentException(
                    "Completion details are required");
        }

        User technician = getUser(technicianId);
        WorkOrder workOrder = getWorkOrder(workOrderId);

        validateAssignedTechnician(technician, workOrder);

        if (workOrder.getStatus() != WorkOrderStatus.IN_PROGRESS) {
            throw new IllegalArgumentException(
                    "Only in-progress work orders can be completed");
        }

        LocalDateTime end = nowUtc();

        if (workOrder.getActualStartAt() != null
                && end.isBefore(workOrder.getActualStartAt())) {

            throw new IllegalArgumentException(
                    "Completion time cannot be before start time");
        }

        WorkOrderStatus previousStatus = workOrder.getStatus();

        workOrder.setStatus(WorkOrderStatus.COMPLETED);
        workOrder.setActualEndAt(end);
        workOrder.setDowntimeEndAt(end);
        workOrder.setResolutionNotes(dto.getResolutionNotes());
        workOrder.setActualCost(dto.getActualCost());

        Equipment equipment = workOrder.getEquipment();

        // Restore only when no other maintenance Work Order is active.
        restoreEquipmentAfterMaintenance(
                equipment,
                workOrder.getId()
        );

        PreventiveMaintenanceSchedule schedule =
                workOrder.getPreventiveSchedule();

        if (workOrder.getType() == WorkOrderType.PREVENTIVE
                && schedule != null) {

            LocalDate completedDate =
                    LocalDate.now(platformTimeZone);

            schedule.setLastCompletedDate(completedDate);

            schedule.setNextDueDate(
                    completedDate.plusDays(
                            schedule.getRepeatIntervalDays()
                    )
            );

            scheduleRepository.save(schedule);
        }

        WorkOrder saved = workOrderRepository.save(workOrder);

        String completionLogNotes = dto.getNotes() == null
                ? "Maintenance work completed"
                : dto.getNotes();

        if (workOrder.getType() == WorkOrderType.CALIBRATION) {
            CalibrationRecord calRecord = createCalibrationRecordForWorkOrder(
                    saved, equipment, technician, dto);
            completionLogNotes = "Calibration completed (Certificate: "
                    + calRecord.getCertificateNumber()
                    + ", Next due: " + calRecord.getNextDueDate() + ")";
        }

        addLog(
                saved,
                technician,
                "COMPLETED",
                previousStatus,
                WorkOrderStatus.COMPLETED,
                completionLogNotes
        );

        liveEquipmentWebSocketService.broadcastEquipmentStatus();

        return getDetailedWorkOrder(saved.getId());
    }

    private CalibrationRecord createCalibrationRecordForWorkOrder(
            WorkOrder workOrder,
            Equipment equipment,
            User technician,
            WorkOrderActionDTO dto) {

        if (dto.getCalibrationDate() == null
                || dto.getNextDueDate() == null
                || dto.getCalibrationResults() == null
                || dto.getCalibrationResults().isBlank()
                || dto.getCertificateNumber() == null
                || dto.getCertificateNumber().isBlank()) {
            throw new IllegalArgumentException(
                    "Calibration date, next due date, calibration results, and certificate number are required to complete a calibration work order");
        }

        if (dto.getNextDueDate().isBefore(dto.getCalibrationDate())) {
            throw new IllegalArgumentException(
                    "Next due date cannot be before calibration date");
        }

        CalibrationRecord record = new CalibrationRecord();
        record.setEquipment(equipment);
        record.setWorkOrder(workOrder);
        record.setCalibrationDate(dto.getCalibrationDate());
        record.setNextDueDate(dto.getNextDueDate());
        record.setResults(dto.getCalibrationResults().trim());
        record.setNotes(dto.getResolutionNotes() == null ? null : dto.getResolutionNotes().trim());
        record.setCertificateNumber(dto.getCertificateNumber().trim());
        record.setPerformedBy(
                dto.getPerformedBy() == null || dto.getPerformedBy().isBlank()
                        ? technician.getFullName()
                        : dto.getPerformedBy().trim()
        );

        StoredFile certFile = null;
        if (dto.getCertificateFileId() != null) {
            certFile = storedFileRepository.findDetailedById(dto.getCertificateFileId())
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND, "Certificate file not found"));
            if (!certFile.getInstitution().getId().equals(
                    equipment.getDepartment().getInstitution().getId())) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN, "Certificate file belongs to another institution");
            }
            record.setCertificateFile(certFile);
            record.setCertificateUrl("/api/files/" + certFile.getId() + "/download-link");
        }

        CalibrationRecord savedRecord = calibrationRecordRepository.save(record);

        if (certFile != null) {
            certFile.setCalibrationRecord(savedRecord);
            certFile.setWorkOrder(workOrder);
            certFile.setEquipment(equipment);
            storedFileRepository.save(certFile);
        }

        return savedRecord;
    }

    // =========================
    // CANCEL WORK ORDER
    // =========================

    @Transactional
    public WorkOrder cancelWorkOrder(
            Long workOrderId,
            Long managerId,
            String notes) {

        User manager = getUser(managerId);
        requireLabManager(manager);

        WorkOrder workOrder = getWorkOrder(workOrderId);

        validateSameInstitution(manager, workOrder.getEquipment());

        if (workOrder.getStatus() == WorkOrderStatus.COMPLETED
                || workOrder.getStatus() == WorkOrderStatus.CANCELLED) {

            throw new IllegalArgumentException(
                    "This work order cannot be cancelled");
        }

        WorkOrderStatus previousStatus = workOrder.getStatus();

        if (previousStatus == WorkOrderStatus.IN_PROGRESS) {

            LocalDateTime end = nowUtc();

            workOrder.setDowntimeEndAt(end);
            workOrder.setActualEndAt(end);

            restoreEquipmentAfterMaintenance(
                    workOrder.getEquipment(),
                    workOrder.getId()
            );
        }

        PreventiveMaintenanceSchedule schedule = workOrder.getPreventiveSchedule();
        if (workOrder.getType() == WorkOrderType.PREVENTIVE
                && schedule != null
                && schedule.getStatus() == PreventiveMaintenanceScheduleStatus.ACTIVE
                && schedule.getRepeatIntervalDays() != null
                && schedule.getRepeatIntervalDays() > 0) {

            LocalDate today = LocalDate.now(platformTimeZone);
            LocalDate currentDue = schedule.getNextDueDate();
            LocalDate woScheduled = workOrder.getScheduledDate();

            if (currentDue == null
                    || !currentDue.isAfter(today)
                    || (woScheduled != null && !currentDue.isAfter(woScheduled))) {
                LocalDate baseDate = (currentDue != null && currentDue.isAfter(today))
                        ? currentDue
                        : today;
                schedule.setNextDueDate(baseDate.plusDays(schedule.getRepeatIntervalDays()));
                schedule.setUpdatedAt(nowUtc());
                scheduleRepository.save(schedule);
            }
        }

        workOrder.setStatus(WorkOrderStatus.CANCELLED);

        WorkOrder saved = workOrderRepository.save(workOrder);

        addLog(
                saved,
                manager,
                "CANCELLED",
                previousStatus,
                WorkOrderStatus.CANCELLED,
                notes
        );

        liveEquipmentWebSocketService.broadcastEquipmentStatus();

        return getDetailedWorkOrder(saved.getId());
    }

    // =========================
    // EXTEND MAINTENANCE PERIOD
    // =========================

    @Transactional
    public WorkOrder extendMaintenance(
            Long workOrderId,
            WorkOrderActionDTO dto,
            Long userId) {

        if (dto == null || dto.getExpectedEndAt() == null) {
            throw new IllegalArgumentException(
                    "New expected end time is required");
        }

        User actor = getUser(userId);
        WorkOrder workOrder = getWorkOrder(workOrderId);

        validateAssignedTechnicianOrManager(actor, workOrder);

        if (workOrder.getStatus() != WorkOrderStatus.IN_PROGRESS) {
            throw new IllegalArgumentException(
                    "Only in-progress work orders can be extended");
        }

        LocalDateTime oldEnd = workOrder.getExpectedEndAt();
        LocalDateTime newEnd = toUtc(dto.getExpectedEndAt());
        LocalDateTime now = nowUtc();

        if (oldEnd == null || !newEnd.isAfter(oldEnd)) {
            throw new IllegalArgumentException(
                    "New expected end time must be later than the current expected end time");
        }

        if (!newEnd.isAfter(now)) {
            throw new IllegalArgumentException(
                    "New expected end time must be in the future");
        }

        Equipment equipment = workOrder.getEquipment();

        // Never extend maintenance over an active booking.
        if (hasActiveBooking(equipment.getId(), oldEnd, newEnd)) {
            throw new IllegalArgumentException(
                    "Maintenance cannot be extended because an active booking overlaps the extension period");
        }

        workOrder.setExpectedEndAt(newEnd);

        WorkOrder saved = workOrderRepository.save(workOrder);

        bookingService.cancelBookingsForMaintenance(
                equipment.getId(),
                oldEnd,
                newEnd
        );

        waitlistService.expireOffersForMaintenance(
                equipment.getId(),
                oldEnd,
                newEnd
        );

        addLog(
                saved,
                actor,
                "EXTENDED",
                WorkOrderStatus.IN_PROGRESS,
                WorkOrderStatus.IN_PROGRESS,
                dto.getNotes() == null || dto.getNotes().isBlank()
                        ? "Expected maintenance end time extended"
                        : dto.getNotes()
        );

        liveEquipmentWebSocketService.broadcastEquipmentStatus();

        return getDetailedWorkOrder(saved.getId());
    }

    // =========================
    // ADD SERVICE LOG NOTE
    // =========================

    @Transactional
    public ServiceLog addServiceLog(
            Long workOrderId,
            ServiceLogCreateDTO dto,
            Long userId) {

        if (dto == null || dto.getNotes() == null
                || dto.getNotes().isBlank()) {

            throw new IllegalArgumentException(
                    "Service log notes are required");
        }

        User user = getUser(userId);
        WorkOrder workOrder = getWorkOrder(workOrderId);

        boolean isManager =
                user.getRole() == Role.LAB_MANAGER;

        boolean isAssignedTechnician =
                user.getRole() == Role.LAB_TECHNICIAN
                        && workOrder.getAssignedTechnician() != null
                        && workOrder.getAssignedTechnician()
                        .getId().equals(userId);

        if (!isManager && !isAssignedTechnician) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You are not authorized to add service notes");
        }

        validateSameInstitution(user, workOrder.getEquipment());

        ServiceLog log = new ServiceLog();

        log.setWorkOrder(workOrder);
        log.setPerformedBy(user);
        log.setAction("NOTE");
        log.setPreviousStatus(workOrder.getStatus());
        log.setNewStatus(workOrder.getStatus());
        log.setNotes(dto.getNotes().trim());

        return serviceLogRepository.save(log);
    }

    // =========================
    // GET SERVICE LOGS
    // =========================

    @Transactional(readOnly = true)
    public List<ServiceLog> getServiceLogs(Long workOrderId, Long userId) {

        User user = getUser(userId);
        WorkOrder workOrder = getWorkOrder(workOrderId);
        validateWorkOrderReadAccess(user, workOrder);

        return serviceLogRepository
                .findServiceLogsWithDetails(workOrderId);
    }
}