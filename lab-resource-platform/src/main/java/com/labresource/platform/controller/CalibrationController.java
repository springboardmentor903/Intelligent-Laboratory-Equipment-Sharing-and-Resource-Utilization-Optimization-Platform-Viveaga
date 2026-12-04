package com.labresource.platform.controller;

import com.labresource.platform.dto.CalibrationOverviewDTO;
import com.labresource.platform.dto.WorkOrderResponseDTO;
import com.labresource.platform.entity.CalibrationStatus;
import com.labresource.platform.entity.User;
import com.labresource.platform.entity.WorkOrder;
import com.labresource.platform.repository.UserRepository;
import com.labresource.platform.service.CalibrationService;

import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;

@RestController
@RequestMapping("/api/calibration")
public class CalibrationController {

    private final CalibrationService calibrationService;
    private final UserRepository userRepository;
    private final ZoneId platformTimeZone;

    public CalibrationController(
            CalibrationService calibrationService,
            UserRepository userRepository,
            ZoneId platformTimeZone) {
        this.calibrationService = calibrationService;
        this.userRepository = userRepository;
        this.platformTimeZone = platformTimeZone;
    }

    @GetMapping("/overview")
    public ResponseEntity<Page<CalibrationOverviewDTO>> getOverview(
            @RequestParam(required = false) Long departmentId,
            @RequestParam(required = false) CalibrationStatus status,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "daysUntilDue") String sortBy,
            @RequestParam(defaultValue = "asc") String sortDir,
            Authentication authentication) {

        User user = getAuthenticatedUser(authentication);
        return ResponseEntity.ok(
                calibrationService.getInstitutionCalibrationOverview(
                        user.getId(),
                        departmentId,
                        status,
                        keyword,
                        page,
                        size,
                        sortBy,
                        sortDir
                )
        );
    }

    @GetMapping("/reminders")
    public ResponseEntity<List<CalibrationOverviewDTO>> getRenewalReminders(
            @RequestParam(required = false) Long departmentId,
            Authentication authentication) {

        User user = getAuthenticatedUser(authentication);
        return ResponseEntity.ok(
                calibrationService.getRenewalReminders(user.getId(), departmentId)
        );
    }

    @PostMapping("/work-orders/{equipmentId}")
    public ResponseEntity<WorkOrderResponseDTO> createCalibrationWorkOrder(
            @PathVariable Long equipmentId,
            Authentication authentication) {

        User manager = getAuthenticatedUser(authentication);
        WorkOrder wo = calibrationService.createCalibrationWorkOrder(equipmentId, manager.getId());
        return ResponseEntity.status(HttpStatus.CREATED).body(toWorkOrderDTO(wo));
    }

    private WorkOrderResponseDTO toWorkOrderDTO(WorkOrder wo) {
        WorkOrderResponseDTO dto = new WorkOrderResponseDTO();
        dto.setId(wo.getId());
        dto.setWorkOrderNumber(wo.getWorkOrderNumber());
        if (wo.getEquipment() != null) {
            dto.setEquipmentId(wo.getEquipment().getId());
            dto.setEquipmentName(wo.getEquipment().getName());
            dto.setAssetTag(wo.getEquipment().getAssetTag());
            dto.setEquipmentStatus(wo.getEquipment().getStatus() != null
                    ? wo.getEquipment().getStatus().name() : null);
            if (wo.getEquipment().getDepartment() != null) {
                dto.setDepartmentId(wo.getEquipment().getDepartment().getId());
                dto.setDepartmentName(wo.getEquipment().getDepartment().getName());
            }
        }
        if (wo.getCreatedBy() != null) {
            dto.setCreatedById(wo.getCreatedBy().getId());
            dto.setCreatedByName(wo.getCreatedBy().getFullName());
        }
        dto.setType(wo.getType());
        dto.setStatus(wo.getStatus());
        dto.setPriority(wo.getPriority());
        dto.setTitle(wo.getTitle());
        dto.setDescription(wo.getDescription());
        dto.setScheduledDate(wo.getScheduledDate());
        dto.setCreatedAt(wo.getCreatedAt());
        dto.setUpdatedAt(wo.getUpdatedAt());
        return dto;
    }

    private User getAuthenticatedUser(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED, "User is not authenticated");
        }
        return userRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "Authenticated user not found"));
    }
}
