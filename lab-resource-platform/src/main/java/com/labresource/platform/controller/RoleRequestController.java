
package com.labresource.platform.controller;

import com.labresource.platform.dto.RoleRequestResponse;
import com.labresource.platform.entity.Role;
import com.labresource.platform.service.RoleRequestService;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/role-requests")
public class RoleRequestController {

    private final RoleRequestService roleRequestService;

    public RoleRequestController(
            RoleRequestService roleRequestService) {

        this.roleRequestService = roleRequestService;
    }

    // Create role request
    @PostMapping
    public RoleRequestResponse createRequest(
            Authentication authentication,
            @RequestBody Map<String, String> body) {

        String roleValue = body.get("requestedRole");

        if (roleValue == null || roleValue.isBlank()) {
            throw new IllegalArgumentException(
                    "Requested role is required");
        }

        Role requestedRole;

        try {
            requestedRole = Role.valueOf(roleValue);
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException(
                    "Invalid requested role");
        }

        return roleRequestService.createRequest(
                authentication.getName(),
                requestedRole
        );
    }

    // Get pending requests
    @GetMapping("/pending")
    public List<RoleRequestResponse> getPendingRequests(
            Authentication authentication) {

        return roleRequestService.getPendingRequests(
                authentication.getName()
        );
    }

    // Approve or reject request
    @PutMapping("/{id}/review")
    public RoleRequestResponse reviewRequest(
            Authentication authentication,
            @PathVariable Long id,
            @RequestBody Map<String, Object> body) {

        Object approvedRaw = body.get("approved");
        if (!(approvedRaw instanceof Boolean approved)) {
            throw new IllegalArgumentException(
                    "The approved field must be true or false");
        }

        Object reasonRaw = body.get("reason");
        String reason = reasonRaw != null ? reasonRaw.toString() : null;

        return roleRequestService.reviewRequest(
                authentication.getName(),
                id,
                approved,
                reason
        );
    }
}
