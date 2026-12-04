package com.labresource.platform.controller;

import com.labresource.platform.dto.TechnicianOptionDTO;
import com.labresource.platform.dto.TechnicianWorkloadDTO;
import com.labresource.platform.entity.Role;
import com.labresource.platform.entity.User;
import com.labresource.platform.repository.UserRepository;
import com.labresource.platform.service.TechnicianTaskService;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/maintenance/technicians")
public class TechnicianController {

    private final UserRepository userRepository;
    private final TechnicianTaskService technicianTaskService;

    public TechnicianController(
            UserRepository userRepository,
            TechnicianTaskService technicianTaskService) {
        this.userRepository = userRepository;
        this.technicianTaskService = technicianTaskService;
    }

    @GetMapping
    public List<TechnicianOptionDTO> getTechnicians(
            Authentication authentication) {

        if (authentication == null || !authentication.isAuthenticated()) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED, "User is not authenticated");
        }

        User manager = userRepository.findByEmail(authentication.getName())
                .orElseThrow(() ->
                        new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));

        if (manager.getInstitution() == null) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Institution information is missing");
        }

        return userRepository
                .findByRoleAndInstitution_Id(
                        Role.LAB_TECHNICIAN,
                        manager.getInstitution().getId()
                )
                .stream()
                .map(user -> new TechnicianOptionDTO(
                        user.getId(),
                        user.getFullName(),
                        user.getEmail()
                ))
                .toList();
    }

    @GetMapping("/workload")
    public List<TechnicianWorkloadDTO> getTechnicianWorkload(
            Authentication authentication) {

        if (authentication == null || !authentication.isAuthenticated()) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED, "User is not authenticated");
        }

        User user = userRepository.findByEmail(authentication.getName())
                .orElseThrow(() ->
                        new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));

        return technicianTaskService.getInstitutionTechnicianWorkload(user.getId());
    }
}