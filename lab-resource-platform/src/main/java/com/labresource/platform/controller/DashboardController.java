package com.labresource.platform.controller;

import com.labresource.platform.dto.*;
import com.labresource.platform.entity.EquipmentStatus;
import com.labresource.platform.service.InstitutionDashboardService;
import com.labresource.platform.service.ManagerDashboardService;
import com.labresource.platform.service.ResearcherDashboardService;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.Map;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final ResearcherDashboardService researcherDashboardService;
    private final ManagerDashboardService managerDashboardService;
    private final InstitutionDashboardService institutionDashboardService;

    public DashboardController(
            ResearcherDashboardService researcherDashboardService,
            ManagerDashboardService managerDashboardService,
            InstitutionDashboardService institutionDashboardService) {
        this.researcherDashboardService = researcherDashboardService;
        this.managerDashboardService = managerDashboardService;
        this.institutionDashboardService = institutionDashboardService;
    }

    @GetMapping("/researcher")
    public ResponseEntity<ResearcherDashboardDTO> getResearcherDashboard(Authentication authentication) {
        return ResponseEntity.ok(researcherDashboardService.getDashboard(authentication.getName()));
    }

    @GetMapping("/manager")
    public ResponseEntity<ManagerDashboardDTO> getManagerDashboard(
            @RequestParam(required = false) Long departmentId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            Authentication authentication) {
        return ResponseEntity.ok(managerDashboardService.getDashboard(
                authentication.getName(), departmentId, fromDate, toDate));
    }

    @GetMapping("/institution")
    public ResponseEntity<InstitutionDashboardDTO> getInstitutionDashboard(
            @RequestParam(required = false) Long institutionId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) Integer fiscalYear,
            Authentication authentication) {
        return ResponseEntity.ok(institutionDashboardService.getDashboard(
                authentication.getName(), institutionId, fromDate, toDate, fiscalYear));
    }

    @GetMapping("/institution/procurement")
    public ResponseEntity<ProcurementRecommendationsResponseDTO> getProcurementRecommendations(
            @RequestParam(required = false) Long institutionId,
            Authentication authentication) {
        return ResponseEntity.ok(institutionDashboardService.getProcurementRecommendations(
                authentication.getName(), institutionId));
    }

    @GetMapping("/institution/lifecycle")
    public ResponseEntity<Page<EquipmentLifecycleDTO>> getEquipmentLifecycle(
            @RequestParam(required = false) Long institutionId,
            @RequestParam(required = false) Long departmentId,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) EquipmentStatus status,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "equipmentName") String sortBy,
            @RequestParam(defaultValue = "asc") String sortDir,
            Authentication authentication) {
        return ResponseEntity.ok(institutionDashboardService.getEquipmentLifecycle(
                authentication.getName(),
                institutionId,
                departmentId,
                categoryId,
                status,
                search,
                page,
                size,
                sortBy,
                sortDir
        ));
    }

    @GetMapping("/institution/system")
    public ResponseEntity<SystemMonitoringDTO> getSystemMonitoring(
            @RequestParam(required = false) Long institutionId,
            Authentication authentication) {
        return ResponseEntity.ok(institutionDashboardService.getSystemMonitoring(
                authentication.getName(), institutionId));
    }

    @RequestMapping(
            value = "/institution/system/department-heads/{requestId}/approve",
            method = {RequestMethod.PATCH, RequestMethod.PUT}
    )
    public ResponseEntity<RoleRequestResponse> approveDepartmentHead(
            @PathVariable Long requestId,
            Authentication authentication) {
        return ResponseEntity.ok(institutionDashboardService.approveDepartmentHeadRequest(
                authentication.getName(), requestId));
    }

    @RequestMapping(
            value = "/institution/system/department-heads/{requestId}/reject",
            method = {RequestMethod.PATCH, RequestMethod.PUT}
    )
    public ResponseEntity<RoleRequestResponse> rejectDepartmentHead(
            @PathVariable Long requestId,
            @RequestBody(required = false) Map<String, String> body,
            Authentication authentication) {
        String reason = body != null ? body.get("reason") : null;
        return ResponseEntity.ok(institutionDashboardService.rejectDepartmentHeadRequest(
                authentication.getName(), requestId, reason));
    }

    @RequestMapping(
            value = "/institution/system/users/{userId}/deactivate",
            method = {RequestMethod.PATCH, RequestMethod.PUT}
    )
    public ResponseEntity<SystemMonitoringDTO.InstitutionUserStatusDTO> deactivateUser(
            @PathVariable Long userId,
            Authentication authentication) {
        return ResponseEntity.ok(institutionDashboardService.deactivateUser(
                authentication.getName(), userId));
    }
}
