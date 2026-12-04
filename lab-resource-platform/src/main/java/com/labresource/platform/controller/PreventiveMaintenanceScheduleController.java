
package com.labresource.platform.controller;

import com.labresource.platform.dto.PreventiveScheduleCreateDTO;
import com.labresource.platform.dto.PreventiveScheduleResponseDTO;
import com.labresource.platform.entity.User;
import com.labresource.platform.repository.UserRepository;
import com.labresource.platform.service.PreventiveMaintenanceScheduleService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/maintenance/schedules")
public class PreventiveMaintenanceScheduleController {

    private final PreventiveMaintenanceScheduleService scheduleService;
    private final UserRepository userRepository;

    public PreventiveMaintenanceScheduleController(
            PreventiveMaintenanceScheduleService scheduleService,
            UserRepository userRepository) {
        this.scheduleService = scheduleService;
        this.userRepository = userRepository;
    }

    // CREATE SCHEDULE
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PreventiveScheduleResponseDTO createSchedule(
            @Valid @RequestBody PreventiveScheduleCreateDTO dto,
            Authentication authentication) {

        User user = getAuthenticatedUser(authentication);

        return scheduleService.createSchedule(dto, user.getId());
    }

    // GET SCHEDULE BY ID
    @GetMapping("/{scheduleId}")
    public PreventiveScheduleResponseDTO getScheduleById(
            @PathVariable Long scheduleId,
            Authentication authentication) {

        User user = getAuthenticatedUser(authentication);

        return scheduleService.getScheduleById(
                scheduleId, user.getId());
    }

    // GET SCHEDULES BY EQUIPMENT
    @GetMapping("/equipment/{equipmentId}")
    public List<PreventiveScheduleResponseDTO> getSchedulesByEquipment(
            @PathVariable Long equipmentId,
            Authentication authentication) {

        User user = getAuthenticatedUser(authentication);

        return scheduleService.getSchedulesByEquipment(
                equipmentId, user.getId());
    }

    // GET ALL SCHEDULES IN INSTITUTION
    @GetMapping
    public List<PreventiveScheduleResponseDTO> getInstitutionSchedules(
            Authentication authentication) {

        User user = getAuthenticatedUser(authentication);

        return scheduleService.getInstitutionSchedules(user.getId());
    }

    // UPDATE SCHEDULE
    @PutMapping("/{scheduleId}")
    public PreventiveScheduleResponseDTO updateSchedule(
            @PathVariable Long scheduleId,
            @Valid @RequestBody PreventiveScheduleCreateDTO dto,
            Authentication authentication) {

        User user = getAuthenticatedUser(authentication);

        return scheduleService.updateSchedule(
                scheduleId, dto, user.getId());
    }

    // ACTIVATE SCHEDULE
    @PatchMapping("/{scheduleId}/activate")
    public PreventiveScheduleResponseDTO activateSchedule(
            @PathVariable Long scheduleId,
            Authentication authentication) {

        User user = getAuthenticatedUser(authentication);

        return scheduleService.activateSchedule(
                scheduleId, user.getId());
    }

    // DEACTIVATE SCHEDULE
    @PatchMapping("/{scheduleId}/deactivate")
    public PreventiveScheduleResponseDTO deactivateSchedule(
            @PathVariable Long scheduleId,
            Authentication authentication) {

        User user = getAuthenticatedUser(authentication);

        return scheduleService.deactivateSchedule(
                scheduleId, user.getId());
    }

    // DELETE SCHEDULE
    @DeleteMapping("/{scheduleId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteSchedule(
            @PathVariable Long scheduleId,
            Authentication authentication) {

        User user = getAuthenticatedUser(authentication);
        scheduleService.deleteSchedule(scheduleId, user.getId());
    }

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
