package com.labresource.platform.controller;

import com.labresource.platform.dto.UsageChargeDTO;
import com.labresource.platform.dto.UsageChargeSummaryDTO;
import com.labresource.platform.entity.ChargeStatus;
import com.labresource.platform.entity.ChargeType;
import com.labresource.platform.entity.User;
import com.labresource.platform.repository.UserRepository;
import com.labresource.platform.service.UsageChargeService;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/usage-charges")
public class UsageChargeController {

    private final UsageChargeService usageChargeService;
    private final UserRepository userRepository;

    public UsageChargeController(
            UsageChargeService usageChargeService,
            UserRepository userRepository) {
        this.usageChargeService = usageChargeService;
        this.userRepository = userRepository;
    }

    @GetMapping("/my")
    public Page<UsageChargeDTO> getMyCharges(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) Long equipmentId,
            @RequestParam(required = false) ChargeType chargeType,
            @RequestParam(required = false) ChargeStatus chargeStatus,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir,
            Authentication authentication) {

        User user = getAuthenticatedUser(authentication);
        if ("SYSTEM_ADMINISTRATOR".equals(user.getRole().name())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "System Administrators do not have personal equipment usage charges");
        }
        return usageChargeService.searchUserCharges(
                user.getId(), fromDate, toDate, equipmentId, chargeType, chargeStatus,
                search, page, size, sortBy, sortDir
        );
    }

    @GetMapping("/my/summary")
    public UsageChargeSummaryDTO getMyChargesSummary(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) Long equipmentId,
            @RequestParam(required = false) ChargeType chargeType,
            @RequestParam(required = false) ChargeStatus chargeStatus,
            @RequestParam(required = false) String search,
            Authentication authentication) {

        User user = getAuthenticatedUser(authentication);
        if ("SYSTEM_ADMINISTRATOR".equals(user.getRole().name())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "System Administrators do not have personal equipment usage charges");
        }
        return usageChargeService.getUserChargesSummary(
                user.getId(), fromDate, toDate, equipmentId, chargeType, chargeStatus, search
        );
    }

    @GetMapping("/institution")
    public Page<UsageChargeDTO> getInstitutionCharges(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) Long equipmentId,
            @RequestParam(required = false) Long departmentId,
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) ChargeType chargeType,
            @RequestParam(required = false) ChargeStatus chargeStatus,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir,
            Authentication authentication) {

        User actor = requireInstitutionChargeViewer(authentication);
        return usageChargeService.searchInstitutionCharges(
                actor.getInstitution().getId(),
                fromDate, toDate, equipmentId, departmentId, userId,
                chargeType, chargeStatus, search, page, size, sortBy, sortDir
        );
    }

    @GetMapping("/institution/summary")
    public UsageChargeSummaryDTO getInstitutionChargesSummary(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) Long equipmentId,
            @RequestParam(required = false) Long departmentId,
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) ChargeType chargeType,
            @RequestParam(required = false) ChargeStatus chargeStatus,
            @RequestParam(required = false) String search,
            Authentication authentication) {

        User actor = requireInstitutionChargeViewer(authentication);
        return usageChargeService.getInstitutionChargesSummary(
                actor.getInstitution().getId(),
                fromDate, toDate, equipmentId, departmentId, userId,
                chargeType, chargeStatus, search
        );
    }

    private User requireInstitutionChargeViewer(Authentication authentication) {
        User user = getAuthenticatedUser(authentication);
        String role = user.getRole().name();
        if (!role.equals("INSTITUTION_ADMINISTRATOR")) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only Institution Administrators can view institutional usage charges"
            );
        }
        if (user.getInstitution() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "User is not associated with an institution"
            );
        }
        return user;
    }

    private User getAuthenticatedUser(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "User is not authenticated"
            );
        }
        return userRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Authenticated user not found"
                ));
    }
}
