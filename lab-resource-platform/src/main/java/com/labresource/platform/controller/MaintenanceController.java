package com.labresource.platform.controller;

import com.labresource.platform.dto.MaintenanceDTO;
import com.labresource.platform.dto.MaintenanceRequestDTO;
import com.labresource.platform.entity.MaintenanceStatus;
import com.labresource.platform.entity.MaintenanceType;
import com.labresource.platform.service.MaintenanceService;

import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/maintenance")
@CrossOrigin(origins = "*")
public class MaintenanceController {

    private final MaintenanceService maintenanceService;

    public MaintenanceController(MaintenanceService maintenanceService) {
        this.maintenanceService = maintenanceService;
    }

    // 1. Schedule maintenance
    @PostMapping("/schedule")
    public MaintenanceDTO scheduleMaintenance(
            @RequestBody MaintenanceRequestDTO request) {
        return maintenanceService.scheduleMaintenance(request);
    }

    // 2. Get all maintenance records
    @GetMapping
    public List<MaintenanceDTO> getAllMaintenance() {
        return maintenanceService.getAllMaintenance();
    }

    // 3. Get maintenance by ID
    @GetMapping("/{id}")
    public MaintenanceDTO getMaintenanceById(@PathVariable Long id) {
        return maintenanceService.getMaintenanceById(id);
    }

    // 4. Get maintenance by equipment
    @GetMapping("/equipment/{equipmentId}")
    public List<MaintenanceDTO> getMaintenanceByEquipment(
            @PathVariable Long equipmentId) {
        return maintenanceService.getMaintenanceByEquipment(equipmentId);
    }

    // 5. Get maintenance by status
    @GetMapping("/status/{status}")
    public List<MaintenanceDTO> getMaintenanceByStatus(
            @PathVariable MaintenanceStatus status) {
        return maintenanceService.getMaintenanceByStatus(status);
    }

    // 6. Get maintenance by type
    @GetMapping("/type/{type}")
    public List<MaintenanceDTO> getMaintenanceByType(
            @PathVariable MaintenanceType type) {
        return maintenanceService.getMaintenanceByType(type);
    }

    // 7. Upcoming maintenance
    @GetMapping("/upcoming")
    public List<MaintenanceDTO> getUpcomingMaintenance() {
        return maintenanceService.getUpcomingMaintenance();
    }

    // 8. Start maintenance
    @PutMapping("/{id}/start")
    public MaintenanceDTO startMaintenance(@PathVariable Long id) {
        return maintenanceService.startMaintenance(id);
    }

    // 9. Complete maintenance
    @PutMapping("/{id}/complete")
    public MaintenanceDTO completeMaintenance(@PathVariable Long id) {
        return maintenanceService.completeMaintenance(id);
    }

    // 10. Cancel maintenance
    @PutMapping("/{id}/cancel")
    public MaintenanceDTO cancelMaintenance(@PathVariable Long id) {
        return maintenanceService.cancelMaintenance(id);
    }
}