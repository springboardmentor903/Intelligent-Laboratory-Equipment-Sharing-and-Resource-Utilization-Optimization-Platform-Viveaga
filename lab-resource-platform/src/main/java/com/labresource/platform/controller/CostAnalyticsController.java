package com.labresource.platform.controller;

import com.labresource.platform.dto.DepartmentAllocationResponseDTO;
import com.labresource.platform.dto.EquipmentCostDTO;
import com.labresource.platform.dto.EquipmentCostSummaryDTO;
import com.labresource.platform.entity.ChargeType;
import com.labresource.platform.entity.User;
import com.labresource.platform.repository.UserRepository;
import com.labresource.platform.service.CostAnalyticsService;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/costs")
public class CostAnalyticsController {

    private final CostAnalyticsService costAnalyticsService;
    private final UserRepository userRepository;

    public CostAnalyticsController(
            CostAnalyticsService costAnalyticsService,
            UserRepository userRepository) {
        this.costAnalyticsService = costAnalyticsService;
        this.userRepository = userRepository;
    }

    @GetMapping("/equipment")
    public Page<EquipmentCostDTO> getEquipmentCosts(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) Long departmentId,
            @RequestParam(required = false) Long equipmentId,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "totalUsageCost") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir,
            Authentication authentication) {

        User user = getAuthenticatedUser(authentication);
        return costAnalyticsService.getEquipmentCosts(
                user, fromDate, toDate, departmentId, equipmentId, search, page, size, sortBy, sortDir);
    }

    @GetMapping("/equipment/summary")
    public EquipmentCostSummaryDTO getEquipmentCostSummary(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) Long departmentId,
            @RequestParam(required = false) Long equipmentId,
            @RequestParam(required = false) String search,
            Authentication authentication) {

        User user = getAuthenticatedUser(authentication);
        return costAnalyticsService.getEquipmentCostSummary(
                user, fromDate, toDate, departmentId, equipmentId, search);
    }

    @GetMapping("/department-allocation")
    public DepartmentAllocationResponseDTO getDepartmentAllocation(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) Long departmentId,
            @RequestParam(required = false) ChargeType chargeType,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            Authentication authentication) {

        User user = getAuthenticatedUser(authentication);
        return costAnalyticsService.getDepartmentAllocation(
                user, fromDate, toDate, departmentId, chargeType, page, size);
    }

    private User getAuthenticatedUser(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User is not authenticated");
        }
        return userRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Authenticated user not found"));
    }
}
