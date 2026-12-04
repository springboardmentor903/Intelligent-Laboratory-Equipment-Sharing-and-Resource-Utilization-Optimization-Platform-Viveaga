
package com.labresource.platform.controller;

import com.labresource.platform.dto.MaintenanceHistoryDTO;
import com.labresource.platform.dto.MaintenanceDowntimeSummaryDTO;
import com.labresource.platform.dto.MaintenanceDowntimeEquipmentDTO;
import com.labresource.platform.entity.User;
import com.labresource.platform.entity.WorkOrderStatus;
import com.labresource.platform.repository.UserRepository;
import com.labresource.platform.service.MaintenanceAnalyticsService;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/maintenance/analytics")
public class MaintenanceAnalyticsController {

    private final MaintenanceAnalyticsService maintenanceAnalyticsService;
    private final UserRepository userRepository;

    public MaintenanceAnalyticsController(
            MaintenanceAnalyticsService maintenanceAnalyticsService,
            UserRepository userRepository) {

        this.maintenanceAnalyticsService = maintenanceAnalyticsService;
        this.userRepository = userRepository;
    }

    // ---------------------------------------------
    // MAINTENANCE HISTORY
    // ---------------------------------------------

    @GetMapping("/history")
    public ResponseEntity<List<MaintenanceHistoryDTO>> getMaintenanceHistory(
            @RequestParam(required = false) Long equipmentId,
            @RequestParam(required = false) Long departmentId,
            @RequestParam(required = false) Long technicianId,
            @RequestParam(required = false) WorkOrderStatus status,
            @RequestParam(defaultValue = "true") boolean completedOnly,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate fromDate,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate toDate,

            Authentication authentication) {

        User user = getAuthenticatedUser(authentication);

        return ResponseEntity.ok(
                maintenanceAnalyticsService.getMaintenanceHistory(
                        user.getId(),
                        equipmentId,
                        departmentId,
                        technicianId,
                        status,
                        completedOnly,
                        fromDate,
                        toDate));
    }

    // ---------------------------------------------
    // OVERALL DOWNTIME SUMMARY
    // ---------------------------------------------

    @GetMapping("/downtime/summary")
    public ResponseEntity<MaintenanceDowntimeSummaryDTO>
    getDowntimeSummary(
            @RequestParam(required = false) Long equipmentId,
            @RequestParam(required = false) Long departmentId,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate fromDate,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate toDate,

            Authentication authentication) {

        User user = getAuthenticatedUser(authentication);

        return ResponseEntity.ok(
                maintenanceAnalyticsService.getDowntimeSummary(
                        user.getId(),
                        equipmentId,
                        departmentId,
                        fromDate,
                        toDate));
    }

    // ---------------------------------------------
    // EQUIPMENT-WISE DOWNTIME
    // ---------------------------------------------

    @GetMapping("/downtime/equipment")
    public ResponseEntity<List<MaintenanceDowntimeEquipmentDTO>>
    getEquipmentDowntime(
            @RequestParam(required = false) Long equipmentId,
            @RequestParam(required = false) Long departmentId,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate fromDate,

            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate toDate,

            Authentication authentication) {

        User user = getAuthenticatedUser(authentication);

        return ResponseEntity.ok(
                maintenanceAnalyticsService.getEquipmentDowntime(
                        user.getId(),
                        equipmentId,
                        departmentId,
                        fromDate,
                        toDate));
    }

    // ---------------------------------------------
    // AUTHENTICATION
    // ---------------------------------------------

    private User getAuthenticatedUser(Authentication authentication) {

        if (authentication == null || !authentication.isAuthenticated()) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "User is not authenticated");
        }

        return userRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Authenticated user not found"));
    }
}
