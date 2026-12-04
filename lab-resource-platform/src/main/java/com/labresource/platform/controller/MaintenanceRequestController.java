
package com.labresource.platform.controller;

import com.labresource.platform.dto.MaintenanceRequestCreateDTO;
import com.labresource.platform.dto.MaintenanceRequestReviewDTO;
import com.labresource.platform.dto.MaintenanceRequestResponseDTO;
import com.labresource.platform.entity.MaintenancePriority;
import com.labresource.platform.entity.MaintenanceRequestStatus;
import com.labresource.platform.entity.User;
import com.labresource.platform.repository.UserRepository;
import com.labresource.platform.service.MaintenanceRequestService;

import jakarta.validation.Valid;

import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/maintenance/requests")
public class MaintenanceRequestController {

    private final MaintenanceRequestService maintenanceRequestService;
    private final UserRepository userRepository;

    public MaintenanceRequestController(
            MaintenanceRequestService maintenanceRequestService,
            UserRepository userRepository) {
        this.maintenanceRequestService = maintenanceRequestService;
        this.userRepository = userRepository;
    }

    // Submit a maintenance request
    @PostMapping
    public ResponseEntity<MaintenanceRequestResponseDTO> createRequest(
            @Valid @RequestBody MaintenanceRequestCreateDTO request,
            Authentication authentication) {

        User user = getAuthenticatedUser(authentication);

        MaintenanceRequestResponseDTO response =
                maintenanceRequestService.createRequest(user.getId(), request);

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    // View my maintenance requests
    @GetMapping("/my")
    public ResponseEntity<List<MaintenanceRequestResponseDTO>> getMyRequests(
            Authentication authentication) {

        User user = getAuthenticatedUser(authentication);

        return ResponseEntity.ok(
                maintenanceRequestService.getMyRequests(user.getId()));
    }

    // View my maintenance requests with filters, sorting, and pagination
    @GetMapping("/my/paged")
    public ResponseEntity<Page<MaintenanceRequestResponseDTO>> getMyRequestsPaged(
            @RequestParam(required = false) MaintenanceRequestStatus status,
            @RequestParam(required = false) MaintenancePriority priority,
            @RequestParam(required = false) Long equipmentId,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir,
            Authentication authentication) {

        User user = getAuthenticatedUser(authentication);

        return ResponseEntity.ok(
                maintenanceRequestService.getMyRequestsPaged(
                        user.getId(),
                        status,
                        priority,
                        equipmentId,
                        search,
                        page,
                        size,
                        sortBy,
                        sortDir));
    }

    // Lab Manager / Institution Admin: view maintenance request queue
    @GetMapping("/manager")
    public ResponseEntity<Page<MaintenanceRequestResponseDTO>> getManagerQueue(
            @RequestParam(required = false) MaintenanceRequestStatus status,
            @RequestParam(required = false) MaintenancePriority priority,
            @RequestParam(required = false) Long equipmentId,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir,
            Authentication authentication) {

        User manager = getAuthenticatedUser(authentication);

        return ResponseEntity.ok(
                maintenanceRequestService.getManagerQueue(
                        manager.getId(),
                        status,
                        priority,
                        equipmentId,
                        search,
                        page,
                        size,
                        sortBy,
                        sortDir));
    }

    // Lab Manager: approve a maintenance request
    @PatchMapping("/{requestId}/approve")
    public ResponseEntity<MaintenanceRequestResponseDTO> approveRequest(
            @PathVariable Long requestId,
            @Valid @RequestBody(required = false) MaintenanceRequestReviewDTO review,
            Authentication authentication) {

        User manager = getAuthenticatedUser(authentication);

        String remarks = review == null ? null : review.getRemarks();

        return ResponseEntity.ok(
                maintenanceRequestService.approveRequest(
                        requestId,
                        manager.getId(),
                        remarks));
    }

    // Lab Manager: reject a maintenance request
    @PatchMapping("/{requestId}/reject")
    public ResponseEntity<MaintenanceRequestResponseDTO> rejectRequest(
            @PathVariable Long requestId,
            @Valid @RequestBody MaintenanceRequestReviewDTO review,
            Authentication authentication) {

        User manager = getAuthenticatedUser(authentication);

        return ResponseEntity.ok(
                maintenanceRequestService.rejectRequest(
                        requestId,
                        manager.getId(),
                        review.getRemarks()));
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
