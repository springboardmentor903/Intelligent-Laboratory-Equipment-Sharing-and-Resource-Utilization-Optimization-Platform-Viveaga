package com.labresource.platform.controller;

import com.labresource.platform.dto.DepartmentBudgetDTO;
import com.labresource.platform.dto.DepartmentBudgetSummaryDTO;
import com.labresource.platform.entity.User;
import com.labresource.platform.repository.UserRepository;
import com.labresource.platform.service.DepartmentBudgetService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/department-budgets")
public class DepartmentBudgetController {

    private final DepartmentBudgetService departmentBudgetService;
    private final UserRepository userRepository;

    public DepartmentBudgetController(
            DepartmentBudgetService departmentBudgetService,
            UserRepository userRepository) {
        this.departmentBudgetService = departmentBudgetService;
        this.userRepository = userRepository;
    }

    @GetMapping("/institution")
    public List<DepartmentBudgetDTO> getInstitutionBudgets(
            @RequestParam Integer fiscalYear,
            Authentication authentication) {
        User user = getAuthenticatedUser(authentication);
        return departmentBudgetService.getInstitutionBudgets(user, fiscalYear);
    }

    @GetMapping("/institution/summary")
    public DepartmentBudgetSummaryDTO getInstitutionBudgetSummary(
            @RequestParam Integer fiscalYear,
            Authentication authentication) {
        User user = getAuthenticatedUser(authentication);
        return departmentBudgetService.getInstitutionBudgetSummary(user, fiscalYear);
    }

    @GetMapping("/my")
    public DepartmentBudgetDTO getMyDepartmentBudget(
            @RequestParam Integer fiscalYear,
            Authentication authentication) {
        User user = getAuthenticatedUser(authentication);
        return departmentBudgetService.getMyDepartmentBudget(user, fiscalYear);
    }

    @GetMapping("/{departmentId}")
    public DepartmentBudgetDTO getOneDepartmentBudget(
            @PathVariable Long departmentId,
            @RequestParam Integer fiscalYear,
            Authentication authentication) {
        User user = getAuthenticatedUser(authentication);
        return departmentBudgetService.getDepartmentBudget(user, departmentId, fiscalYear);
    }

    @PostMapping("/{departmentId}")
    @ResponseStatus(HttpStatus.OK)
    public DepartmentBudgetDTO setDepartmentBudget(
            @PathVariable Long departmentId,
            @RequestParam Integer fiscalYear,
            @RequestBody BudgetRequest request,
            Authentication authentication) {

        User user = getAuthenticatedUser(authentication);
        if (request == null || request.getTotalBudget() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Budget amount is required");
        }
        return departmentBudgetService.setDepartmentBudget(
                user, departmentId, fiscalYear, request.getTotalBudget());
    }

    @PutMapping("/{budgetId}")
    public DepartmentBudgetDTO updateBudget(
            @PathVariable Long budgetId,
            @RequestBody BudgetRequest request,
            Authentication authentication) {

        User user = getAuthenticatedUser(authentication);
        if (request == null || request.getTotalBudget() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Budget amount is required");
        }
        return departmentBudgetService.updateBudgetById(user, budgetId, request.getTotalBudget());
    }

    private User getAuthenticatedUser(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User is not authenticated");
        }
        return userRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Authenticated user not found"));
    }

    public static class BudgetRequest {
        private BigDecimal totalBudget;

        public BudgetRequest() {}

        public BigDecimal getTotalBudget() { return totalBudget; }
        public void setTotalBudget(BigDecimal totalBudget) { this.totalBudget = totalBudget; }
    }
}
