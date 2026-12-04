package com.labresource.platform.service;

import com.labresource.platform.config.FinanceProperties;
import com.labresource.platform.dto.DepartmentBudgetDTO;
import com.labresource.platform.dto.DepartmentBudgetSummaryDTO;
import com.labresource.platform.entity.ChargeStatus;
import com.labresource.platform.entity.ChargeType;
import com.labresource.platform.entity.Department;
import com.labresource.platform.entity.DepartmentBudget;
import com.labresource.platform.entity.UsageCharge;
import com.labresource.platform.entity.User;
import com.labresource.platform.repository.DepartmentBudgetRepository;
import com.labresource.platform.repository.DepartmentRepository;
import com.labresource.platform.repository.UsageChargeRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;

@Service
@Transactional
public class DepartmentBudgetService {

    private static final String SPEND_RULE =
            "Actual spend sums all non-cancelled usage charges (PENDING, INVOICED, PAID) within the configured fiscal year boundaries without double counting.";

    private final DepartmentBudgetRepository budgetRepository;
    private final DepartmentRepository departmentRepository;
    private final UsageChargeRepository usageChargeRepository;
    private final FinanceProperties financeProperties;
    private final ZoneId platformTimeZone;

    public DepartmentBudgetService(
            DepartmentBudgetRepository budgetRepository,
            DepartmentRepository departmentRepository,
            UsageChargeRepository usageChargeRepository,
            FinanceProperties financeProperties,
            ZoneId platformTimeZone) {
        this.budgetRepository = budgetRepository;
        this.departmentRepository = departmentRepository;
        this.usageChargeRepository = usageChargeRepository;
        this.financeProperties = financeProperties;
        this.platformTimeZone = platformTimeZone;
    }

    @Transactional(readOnly = true)
    public List<DepartmentBudgetDTO> getInstitutionBudgets(User user, Integer fiscalYear) {
        requireInstitutionAdmin(user);
        validateFiscalYear(fiscalYear);

        Long institutionId = user.getInstitution().getId();
        return getInstitutionBudgetsForInstitution(institutionId, fiscalYear);
    }

    @Transactional(readOnly = true)
    public List<DepartmentBudgetDTO> getInstitutionBudgetsForInstitution(Long institutionId, Integer fiscalYear) {
        validateFiscalYear(fiscalYear);
        List<Department> departments = departmentRepository.findByInstitution_Id(institutionId);

        return departments.stream()
                .map(department -> buildBudgetDTO(department, fiscalYear))
                .toList();
    }

    @Transactional(readOnly = true)
    public DepartmentBudgetSummaryDTO getInstitutionBudgetSummary(User user, Integer fiscalYear) {
        requireInstitutionAdmin(user);
        validateFiscalYear(fiscalYear);
        return getInstitutionBudgetSummaryForInstitution(user.getInstitution().getId(), fiscalYear);
    }

    @Transactional(readOnly = true)
    public DepartmentBudgetSummaryDTO getInstitutionBudgetSummaryForInstitution(Long institutionId, Integer fiscalYear) {
        validateFiscalYear(fiscalYear);

        FinanceProperties.FiscalYearRange range =
                financeProperties.resolveFiscalYearRange(fiscalYear, platformTimeZone);
        List<DepartmentBudgetDTO> budgets = getInstitutionBudgetsForInstitution(institutionId, fiscalYear);

        DepartmentBudgetSummaryDTO summary = new DepartmentBudgetSummaryDTO();
        summary.setInstitutionId(institutionId);
        summary.setFiscalYear(fiscalYear);
        summary.setFiscalYearLabel(range.label());
        summary.setCurrency(financeProperties.getCurrency());
        summary.setTotalDepartments(budgets.size());
        summary.setSpendCalculationRule(SPEND_RULE);

        BigDecimal totalAllocated = BigDecimal.ZERO;
        BigDecimal totalSpent = BigDecimal.ZERO;
        int withBudget = 0, ok = 0, warning = 0, exceeded = 0, noBudget = 0;

        for (DepartmentBudgetDTO dto : budgets) {
            totalAllocated = totalAllocated.add(dto.getTotalBudget() != null ? dto.getTotalBudget() : BigDecimal.ZERO);
            totalSpent = totalSpent.add(dto.getTotalSpent() != null ? dto.getTotalSpent() : BigDecimal.ZERO);
            switch (dto.getStatus()) {
                case "OK" -> { withBudget++; ok++; }
                case "WARNING" -> { withBudget++; warning++; }
                case "EXCEEDED" -> { withBudget++; exceeded++; }
                default -> noBudget++;
            }
        }

        summary.setDepartmentsWithBudget(withBudget);
        summary.setOkCount(ok);
        summary.setWarningCount(warning);
        summary.setExceededCount(exceeded);
        summary.setNoBudgetCount(noBudget);
        summary.setTotalAllocated(totalAllocated.setScale(2, RoundingMode.HALF_UP));
        summary.setTotalSpent(totalSpent.setScale(2, RoundingMode.HALF_UP));
        summary.setTotalRemaining(totalAllocated.subtract(totalSpent).setScale(2, RoundingMode.HALF_UP));
        if (totalAllocated.compareTo(BigDecimal.ZERO) > 0) {
            summary.setOverallUtilizationPercentage(
                    totalSpent.multiply(BigDecimal.valueOf(100))
                            .divide(totalAllocated, 2, RoundingMode.HALF_UP));
        }
        return summary;
    }

    @Transactional(readOnly = true)
    public DepartmentBudgetDTO getDepartmentBudget(User user, Long departmentId, Integer fiscalYear) {
        validateFiscalYear(fiscalYear);
        if (departmentId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Department ID is required");
        }
        Department department = departmentRepository.findById(departmentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Department not found"));

        if (user == null || user.getRole() == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }

        String role = user.getRole().name();
        if ("INSTITUTION_ADMINISTRATOR".equals(role)) {
            requireSameInstitution(user, department);
        } else if ("DEPARTMENT_HEAD".equals(role)) {
            requireDepartmentHead(user);
            if (!user.getDepartment().getId().equals(departmentId)) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Department Heads can only view their own department's budget");
            }
        } else {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You are not authorized to view department budgets");
        }

        return buildBudgetDTO(department, fiscalYear);
    }

    @Transactional(readOnly = true)
    public DepartmentBudgetDTO getMyDepartmentBudget(User user, Integer fiscalYear) {
        requireDepartmentHead(user);
        validateFiscalYear(fiscalYear);
        return buildBudgetDTO(user.getDepartment(), fiscalYear);
    }

    public DepartmentBudgetDTO setDepartmentBudget(
            User user,
            Long departmentId,
            Integer fiscalYear,
            BigDecimal totalBudget) {

        requireInstitutionAdmin(user);
        validateFiscalYear(fiscalYear);

        if (departmentId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Department ID is required");
        }
        if (totalBudget == null || totalBudget.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Budget amount must be greater than zero");
        }

        Department department = departmentRepository.findById(departmentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Department not found"));
        requireSameInstitution(user, department);

        DepartmentBudget budget = budgetRepository
                .findByDepartment_IdAndFiscalYear(departmentId, fiscalYear)
                .orElseGet(() -> {
                    DepartmentBudget newBudget = new DepartmentBudget();
                    newBudget.setInstitution(department.getInstitution());
                    newBudget.setDepartment(department);
                    newBudget.setFiscalYear(fiscalYear);
                    newBudget.setCurrency(financeProperties.getCurrency());
                    newBudget.setCreatedBy(user);
                    return newBudget;
                });

        if (budget.getInstitution() == null) {
            budget.setInstitution(department.getInstitution());
        }
        if (budget.getCurrency() == null || budget.getCurrency().isBlank()) {
            budget.setCurrency(financeProperties.getCurrency());
        }
        if (budget.getCreatedBy() == null) {
            budget.setCreatedBy(user);
        }
        budget.setUpdatedBy(user);
        budget.setTotalBudget(totalBudget.setScale(2, RoundingMode.HALF_UP));

        DepartmentBudget savedBudget = budgetRepository.save(budget);
        return buildBudgetDTO(savedBudget.getDepartment(), savedBudget.getFiscalYear());
    }

    public DepartmentBudgetDTO updateBudgetById(User user, Long budgetId, BigDecimal totalBudget) {
        requireInstitutionAdmin(user);
        if (totalBudget == null || totalBudget.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Budget amount must be greater than zero");
        }

        DepartmentBudget budget = budgetRepository.findById(budgetId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Budget not found"));
        requireSameInstitution(user, budget.getDepartment());

        budget.setTotalBudget(totalBudget.setScale(2, RoundingMode.HALF_UP));
        budget.setUpdatedBy(user);
        DepartmentBudget saved = budgetRepository.save(budget);
        return buildBudgetDTO(saved.getDepartment(), saved.getFiscalYear());
    }

    private DepartmentBudgetDTO buildBudgetDTO(Department department, Integer fiscalYear) {
        FinanceProperties.FiscalYearRange range =
                financeProperties.resolveFiscalYearRange(fiscalYear, platformTimeZone);

        DepartmentBudget budget = budgetRepository
                .findByDepartment_IdAndFiscalYear(department.getId(), fiscalYear)
                .orElse(null);

        BigDecimal totalBudget = (budget != null && budget.getTotalBudget() != null)
                ? budget.getTotalBudget().setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        BigDecimal totalSpent = calculateDepartmentSpending(department.getId(), range)
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal remainingBudget = totalBudget.subtract(totalSpent).setScale(2, RoundingMode.HALF_UP);

        BigDecimal utilizationPercentage = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        if (totalBudget.compareTo(BigDecimal.ZERO) > 0) {
            utilizationPercentage = totalSpent
                    .multiply(BigDecimal.valueOf(100))
                    .divide(totalBudget, 2, RoundingMode.HALF_UP);
        }

        String status;
        if (totalBudget.compareTo(BigDecimal.ZERO) <= 0) {
            status = "NO_BUDGET";
        } else if (totalSpent.compareTo(totalBudget) > 0) {
            status = "EXCEEDED";
        } else if (totalSpent.multiply(BigDecimal.valueOf(100))
                .compareTo(totalBudget.multiply(BigDecimal.valueOf(80))) >= 0) {
            status = "WARNING";
        } else {
            status = "OK";
        }

        DepartmentBudgetDTO dto = new DepartmentBudgetDTO(
                budget != null ? budget.getId() : null,
                department.getId(),
                department.getName(),
                fiscalYear,
                totalBudget,
                totalSpent,
                remainingBudget,
                utilizationPercentage,
                status
        );
        dto.setInstitutionId(department.getInstitution() != null ? department.getInstitution().getId() : null);
        dto.setCurrency(budget != null && budget.getCurrency() != null
                ? budget.getCurrency() : financeProperties.getCurrency());
        dto.setFiscalYearLabel(range.label());
        dto.setPeriodStart(range.startDate());
        dto.setPeriodEnd(range.endDate());
        dto.setSpendCalculationRule(SPEND_RULE);
        if (budget != null) {
            dto.setCreatedAt(budget.getCreatedAt());
            dto.setUpdatedAt(budget.getUpdatedAt());
        }
        return dto;
    }

    private BigDecimal calculateDepartmentSpending(
            Long departmentId,
            FinanceProperties.FiscalYearRange range) {

        List<UsageCharge> charges = usageChargeRepository.findDepartmentChargesInWindow(
                departmentId,
                range.utcStart(),
                range.utcEndExclusive(),
                ChargeStatus.CANCELLED
        );

        return charges.stream()
                .filter(c -> c.getChargeType() == ChargeType.INTERNAL)
                .map(UsageCharge::getAmount)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private void requireSameInstitution(User user, Department department) {
        if (user.getInstitution() == null
                || department.getInstitution() == null
                || !department.getInstitution().getId().equals(user.getInstitution().getId())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You cannot access or manage another institution's department budget");
        }
    }

    private void requireInstitutionAdmin(User user) {
        if (user == null || user.getRole() == null
                || !user.getRole().name().equals("INSTITUTION_ADMINISTRATOR")) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only Institution Administrators can manage department budgets");
        }
        if (user.getInstitution() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "User is not associated with an institution");
        }
    }

    private void requireDepartmentHead(User user) {
        if (user == null || user.getRole() == null
                || !user.getRole().name().equals("DEPARTMENT_HEAD")) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only Department Heads can view their department budget");
        }
        if (user.getDepartment() == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "User is not assigned to a department");
        }
    }

    private void validateFiscalYear(Integer fiscalYear) {
        if (fiscalYear == null || fiscalYear < 2000 || fiscalYear > 2100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid fiscal year");
        }
    }
}
