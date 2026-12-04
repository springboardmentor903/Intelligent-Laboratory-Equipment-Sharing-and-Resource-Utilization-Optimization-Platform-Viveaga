
package com.labresource.platform.controller;

import com.labresource.platform.dto.*;
import com.labresource.platform.entity.*;
import com.labresource.platform.repository.CalibrationRecordRepository;
import com.labresource.platform.repository.UserRepository;
import com.labresource.platform.service.WorkOrderService;

import jakarta.validation.Valid;

import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;

@RestController
@RequestMapping("/api/maintenance/work-orders")
@Transactional
public class WorkOrderController {

    private final WorkOrderService workOrderService;
    private final UserRepository userRepository;
    private final CalibrationRecordRepository calibrationRecordRepository;
    private final ZoneId platformTimeZone;

    public WorkOrderController(
            WorkOrderService workOrderService,
            UserRepository userRepository,
            CalibrationRecordRepository calibrationRecordRepository,
            ZoneId platformTimeZone) {

        this.workOrderService = workOrderService;
        this.userRepository = userRepository;
        this.calibrationRecordRepository = calibrationRecordRepository;
        this.platformTimeZone = platformTimeZone;
    }

    // CREATE MANUAL WORK ORDER
    @PostMapping
    public ResponseEntity<WorkOrderResponseDTO> createWorkOrder(
            @Valid @RequestBody WorkOrderCreateDTO dto,
            Authentication authentication) {

        User user = getAuthenticatedUser(authentication);

        WorkOrder workOrder =
                workOrderService.createWorkOrder(dto, user.getId());

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(toResponseDTO(workOrder));
    }

    // GET WORK ORDERS WITH FILTERS, SORTING, AND PAGINATION
    @GetMapping
    public ResponseEntity<Page<WorkOrderResponseDTO>> getWorkOrders(
            @RequestParam(required = false) WorkOrderStatus status,
            @RequestParam(required = false) WorkOrderType type,
            @RequestParam(required = false) MaintenancePriority priority,
            @RequestParam(required = false) Long equipmentId,
            @RequestParam(required = false) Long technicianId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "false") boolean assignedToMe,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir,
            Authentication authentication) {

        User user = getAuthenticatedUser(authentication);

        Page<WorkOrderResponseDTO> response =
                workOrderService.searchWorkOrders(
                        user.getId(),
                        status,
                        type,
                        priority,
                        equipmentId,
                        technicianId,
                        fromDate,
                        toDate,
                        search,
                        assignedToMe,
                        page,
                        size,
                        sortBy,
                        sortDir
                ).map(this::toResponseDTO);

        return ResponseEntity.ok(response);
    }

    // GET WORK ORDER BY ID
    @GetMapping("/{workOrderId}")
    public ResponseEntity<WorkOrderResponseDTO> getWorkOrderById(
            @PathVariable Long workOrderId,
            Authentication authentication) {

        User user = getAuthenticatedUser(authentication);

        WorkOrder workOrder =
                workOrderService.getWorkOrderById(workOrderId, user.getId());

        return ResponseEntity.ok(toResponseDTO(workOrder));
    }

    // GET WORK ORDERS BY EQUIPMENT
    @GetMapping("/equipment/{equipmentId}")
    public ResponseEntity<List<WorkOrderResponseDTO>> getByEquipment(
            @PathVariable Long equipmentId,
            Authentication authentication) {

        User user = getAuthenticatedUser(authentication);

        List<WorkOrderResponseDTO> response =
                workOrderService.getWorkOrdersByEquipment(equipmentId, user.getId())
                        .stream()
                        .map(this::toResponseDTO)
                        .toList();

        return ResponseEntity.ok(response);
    }

    // GET WORK ORDERS ASSIGNED TO LOGGED-IN TECHNICIAN
    @GetMapping("/assigned-to-me")
    public ResponseEntity<List<WorkOrderResponseDTO>> getAssignedToMe(
            Authentication authentication) {

        User user = getAuthenticatedUser(authentication);

        List<WorkOrderResponseDTO> response =
                workOrderService
                        .getWorkOrdersAssignedToTechnician(user.getId())
                        .stream()
                        .map(this::toResponseDTO)
                        .toList();

        return ResponseEntity.ok(response);
    }

    // FILTER WORK ORDERS BY STATUS
    @GetMapping("/status/{status}")
    public ResponseEntity<List<WorkOrderResponseDTO>> getByStatus(
            @PathVariable WorkOrderStatus status,
            Authentication authentication) {

        User user = getAuthenticatedUser(authentication);

        List<WorkOrderResponseDTO> response =
                workOrderService.getWorkOrdersByStatus(status, user.getId())
                        .stream()
                        .map(this::toResponseDTO)
                        .toList();

        return ResponseEntity.ok(response);
    }

    // PREVIEW IMPACT BEFORE STARTING MAINTENANCE
    @GetMapping("/{workOrderId}/preview-start")
    public ResponseEntity<MaintenanceImpactPreviewDTO> previewStart(
            @PathVariable Long workOrderId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime expectedEndAt,
            Authentication authentication) {

        User user = getAuthenticatedUser(authentication);

        return ResponseEntity.ok(
                workOrderService.previewStartImpact(workOrderId, expectedEndAt, user.getId())
        );
    }

    // PREVIEW IMPACT BEFORE EXTENDING MAINTENANCE
    @GetMapping("/{workOrderId}/preview-extend")
    public ResponseEntity<MaintenanceImpactPreviewDTO> previewExtend(
            @PathVariable Long workOrderId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime expectedEndAt,
            Authentication authentication) {

        User user = getAuthenticatedUser(authentication);

        return ResponseEntity.ok(
                workOrderService.previewExtendImpact(workOrderId, expectedEndAt, user.getId())
        );
    }

    // ASSIGN / REASSIGN TECHNICIAN
    @PatchMapping("/{workOrderId}/assign")
    public ResponseEntity<WorkOrderResponseDTO> assignTechnician(
            @PathVariable Long workOrderId,
            @Valid @RequestBody WorkOrderAssignDTO dto,
            Authentication authentication) {

        User manager = getAuthenticatedUser(authentication);

        WorkOrder workOrder =
                workOrderService.assignTechnician(
                        workOrderId,
                        dto,
                        manager.getId()
                );

        return ResponseEntity.ok(toResponseDTO(workOrder));
    }

    // START MAINTENANCE
    @PatchMapping("/{workOrderId}/start")
    public ResponseEntity<WorkOrderResponseDTO> startWorkOrder(
            @PathVariable Long workOrderId,
            @Valid @RequestBody WorkOrderActionDTO dto,
            Authentication authentication) {

        User technician = getAuthenticatedUser(authentication);

        WorkOrder workOrder =
                workOrderService.startWorkOrder(
                        workOrderId,
                        dto,
                        technician.getId()
                );

        return ResponseEntity.ok(toResponseDTO(workOrder));
    }

    // COMPLETE MAINTENANCE
    @PatchMapping("/{workOrderId}/complete")
    public ResponseEntity<WorkOrderResponseDTO> completeWorkOrder(
            @PathVariable Long workOrderId,
            @Valid @RequestBody WorkOrderActionDTO dto,
            Authentication authentication) {

        User technician = getAuthenticatedUser(authentication);

        WorkOrder workOrder =
                workOrderService.completeWorkOrder(
                        workOrderId,
                        dto,
                        technician.getId()
                );

        return ResponseEntity.ok(toResponseDTO(workOrder));
    }

    // CANCEL WORK ORDER
    @PatchMapping("/{workOrderId}/cancel")
    public ResponseEntity<WorkOrderResponseDTO> cancelWorkOrder(
            @PathVariable Long workOrderId,
            @RequestBody(required = false) WorkOrderActionDTO dto,
            Authentication authentication) {

        User manager = getAuthenticatedUser(authentication);

        String notes = dto == null ? null : dto.getNotes();

        WorkOrder workOrder =
                workOrderService.cancelWorkOrder(
                        workOrderId,
                        manager.getId(),
                        notes
                );

        return ResponseEntity.ok(toResponseDTO(workOrder));
    }

    // EXTEND MAINTENANCE PERIOD
    @PatchMapping("/{workOrderId}/extend")
    public ResponseEntity<WorkOrderResponseDTO> extendMaintenance(
            @PathVariable Long workOrderId,
            @Valid @RequestBody WorkOrderActionDTO dto,
            Authentication authentication) {

        User technician = getAuthenticatedUser(authentication);

        WorkOrder workOrder =
                workOrderService.extendMaintenance(
                        workOrderId,
                        dto,
                        technician.getId()
                );

        return ResponseEntity.ok(toResponseDTO(workOrder));
    }

    // ADD SERVICE LOG NOTE
    @PostMapping("/{workOrderId}/service-logs")
    public ResponseEntity<ServiceLogResponseDTO> addServiceLog(
            @PathVariable Long workOrderId,
            @Valid @RequestBody ServiceLogCreateDTO dto,
            Authentication authentication) {

        User user = getAuthenticatedUser(authentication);

        ServiceLog log =
                workOrderService.addServiceLog(
                        workOrderId,
                        dto,
                        user.getId()
                );

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(toServiceLogResponseDTO(log));
    }

    // GET SERVICE LOG TIMELINE
    @GetMapping("/{workOrderId}/service-logs")
    public ResponseEntity<List<ServiceLogResponseDTO>> getServiceLogs(
            @PathVariable Long workOrderId,
            Authentication authentication) {

        User user = getAuthenticatedUser(authentication);

        List<ServiceLogResponseDTO> response =
                workOrderService.getServiceLogs(workOrderId, user.getId())
                        .stream()
                        .map(this::toServiceLogResponseDTO)
                        .toList();

        return ResponseEntity.ok(response);
    }

    // --------------------------------------------------
    // WORK ORDER RESPONSE DTO MAPPING
    // --------------------------------------------------

    private LocalDateTime toPlatformTime(LocalDateTime utcTime) {
        if (utcTime == null) {
            return null;
        }
        return utcTime.atZone(ZoneOffset.UTC)
                .withZoneSameInstant(platformTimeZone)
                .toLocalDateTime();
    }

    private WorkOrderResponseDTO toResponseDTO(WorkOrder workOrder) {

        WorkOrderResponseDTO dto = new WorkOrderResponseDTO();

        dto.setId(workOrder.getId());
        dto.setWorkOrderNumber(workOrder.getWorkOrderNumber());

        Equipment equipment = workOrder.getEquipment();
        if (equipment != null) {
            dto.setEquipmentId(equipment.getId());
            dto.setEquipmentName(equipment.getName());
            dto.setAssetTag(equipment.getAssetTag());
            dto.setEquipmentStatus(equipment.getStatus() != null ? equipment.getStatus().name() : null);
            if (equipment.getDepartment() != null) {
                dto.setDepartmentId(equipment.getDepartment().getId());
                dto.setDepartmentName(equipment.getDepartment().getName());
            }
        }

        if (workOrder.getMaintenanceRequest() != null) {
            dto.setMaintenanceRequestId(
                    workOrder.getMaintenanceRequest().getId()
            );
        }

        if (workOrder.getPreventiveSchedule() != null) {
            dto.setPreventiveScheduleId(
                    workOrder.getPreventiveSchedule().getId()
            );
        }

        if (workOrder.getAssignedTechnician() != null) {
            dto.setAssignedTechnicianId(
                    workOrder.getAssignedTechnician().getId()
            );

            dto.setAssignedTechnicianName(
                    workOrder.getAssignedTechnician().getFullName()
            );
        }

        if (workOrder.getCreatedBy() != null) {
            dto.setCreatedById(workOrder.getCreatedBy().getId());

            dto.setCreatedByName(
                    workOrder.getCreatedBy().getFullName()
            );
        }

        dto.setType(workOrder.getType());
        dto.setStatus(workOrder.getStatus());
        dto.setPriority(workOrder.getPriority());

        dto.setTitle(workOrder.getTitle());
        dto.setDescription(workOrder.getDescription());

        dto.setScheduledDate(workOrder.getScheduledDate());

        dto.setExpectedStartAt(toPlatformTime(workOrder.getExpectedStartAt()));
        dto.setExpectedEndAt(toPlatformTime(workOrder.getExpectedEndAt()));

        dto.setActualStartAt(toPlatformTime(workOrder.getActualStartAt()));
        dto.setActualEndAt(toPlatformTime(workOrder.getActualEndAt()));

        dto.setDowntimeStartAt(toPlatformTime(workOrder.getDowntimeStartAt()));
        dto.setDowntimeEndAt(toPlatformTime(workOrder.getDowntimeEndAt()));

        if (workOrder.getDowntimeStartAt() != null) {
            LocalDateTime end = workOrder.getDowntimeEndAt() != null
                    ? workOrder.getDowntimeEndAt()
                    : LocalDateTime.now(ZoneOffset.UTC);
            long minutes = end.isAfter(workOrder.getDowntimeStartAt())
                    ? Duration.between(workOrder.getDowntimeStartAt(), end).toMinutes()
                    : 0L;
            dto.setDowntimeMinutes(minutes);
            dto.setDowntimeHours(
                    BigDecimal.valueOf(minutes)
                            .divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP)
            );
        } else {
            dto.setDowntimeMinutes(0L);
            dto.setDowntimeHours(BigDecimal.ZERO);
        }

        dto.setActualCost(workOrder.getActualCost());
        dto.setResolutionNotes(workOrder.getResolutionNotes());
        if (workOrder.getType() == WorkOrderType.CALIBRATION) {
            calibrationRecordRepository.findFirstByWorkOrder_Id(workOrder.getId())
                    .ifPresent(cal -> dto.setCalibrationRecordId(cal.getId()));
        }

        dto.setCreatedAt(workOrder.getCreatedAt());
        dto.setUpdatedAt(workOrder.getUpdatedAt());

        return dto;
    }

    // --------------------------------------------------
    // SERVICE LOG RESPONSE DTO MAPPING
    // --------------------------------------------------

    private ServiceLogResponseDTO toServiceLogResponseDTO(
            ServiceLog log) {

        ServiceLogResponseDTO dto = new ServiceLogResponseDTO();

        dto.setId(log.getId());

        dto.setWorkOrderId(
                log.getWorkOrder().getId()
        );

        dto.setPerformedById(
                log.getPerformedBy().getId()
        );

        dto.setPerformedByName(
                log.getPerformedBy().getFullName()
        );

        dto.setAction(log.getAction());

        dto.setPreviousStatus(
                log.getPreviousStatus() != null
                        ? log.getPreviousStatus().name()
                        : null
        );

        dto.setNewStatus(
                log.getNewStatus() != null
                        ? log.getNewStatus().name()
                        : null
        );

        dto.setNotes(log.getNotes());
        dto.setCreatedAt(log.getCreatedAt());

        return dto;
    }

    // --------------------------------------------------
    // AUTHENTICATED USER
    // --------------------------------------------------

    private User getAuthenticatedUser(
            Authentication authentication) {

        if (authentication == null
                || !authentication.isAuthenticated()) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "User is not authenticated"
            );
        }

        return userRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Authenticated user not found"
                ));
    }
}
