package com.labresource.platform.controller;

import com.labresource.platform.dto.CalibrationCreateDTO;
import com.labresource.platform.dto.CalibrationRecordDTO;
import com.labresource.platform.entity.User;
import com.labresource.platform.repository.UserRepository;
import com.labresource.platform.service.CalibrationService;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/equipment/{equipmentId}/calibrations")
public class CalibrationRecordController {

    private final CalibrationService calibrationService;
    private final UserRepository userRepository;

    public CalibrationRecordController(
            CalibrationService calibrationService,
            UserRepository userRepository) {
        this.calibrationService = calibrationService;
        this.userRepository = userRepository;
    }

    @GetMapping
    public List<CalibrationRecordDTO> getCalibrations(
            @PathVariable Long equipmentId,
            Authentication authentication) {

        User user = getAuthenticatedUser(authentication);
        return calibrationService.getEquipmentCalibrations(equipmentId, user.getId());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CalibrationRecordDTO createCalibration(
            @PathVariable Long equipmentId,
            @Valid @RequestBody CalibrationCreateDTO calibration,
            Authentication authentication) {

        User user = getAuthenticatedUser(authentication);
        return calibrationService.recordCalibration(equipmentId, calibration, user.getId());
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
