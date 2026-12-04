package com.labresource.platform.controller;

import com.labresource.platform.dto.TechnicianTaskDTO;
import com.labresource.platform.dto.TechnicianTasksSummaryDTO;
import com.labresource.platform.entity.MaintenancePriority;
import com.labresource.platform.entity.TechnicianTaskBucket;
import com.labresource.platform.entity.User;
import com.labresource.platform.entity.WorkOrderStatus;
import com.labresource.platform.entity.WorkOrderType;
import com.labresource.platform.repository.UserRepository;
import com.labresource.platform.service.TechnicianTaskService;

import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/technician/tasks")
public class TechnicianTaskController {

    private final TechnicianTaskService technicianTaskService;
    private final UserRepository userRepository;

    public TechnicianTaskController(
            TechnicianTaskService technicianTaskService,
            UserRepository userRepository) {
        this.technicianTaskService = technicianTaskService;
        this.userRepository = userRepository;
    }

    @GetMapping
    public ResponseEntity<Page<TechnicianTaskDTO>> getMyTasks(
            @RequestParam(required = false) TechnicianTaskBucket bucket,
            @RequestParam(required = false) WorkOrderStatus status,
            @RequestParam(required = false) WorkOrderType type,
            @RequestParam(required = false) MaintenancePriority priority,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            Authentication authentication) {

        User user = getAuthenticatedUser(authentication);
        return ResponseEntity.ok(
                technicianTaskService.getMyTasks(
                        user.getId(), bucket, status, type, priority, search, page, size)
        );
    }

    @GetMapping("/summary")
    public ResponseEntity<TechnicianTasksSummaryDTO> getMyTasksSummary(
            Authentication authentication) {

        User user = getAuthenticatedUser(authentication);
        return ResponseEntity.ok(
                technicianTaskService.getMyTasksSummary(user.getId())
        );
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
