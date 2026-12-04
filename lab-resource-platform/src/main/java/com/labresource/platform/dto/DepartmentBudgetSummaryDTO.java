package com.labresource.platform.dto;

import java.math.BigDecimal;

public class DepartmentBudgetSummaryDTO {

    private Long institutionId;
    private Integer fiscalYear;
    private String fiscalYearLabel;
    private String currency = "INR";
    private int totalDepartments;
    private int departmentsWithBudget;
    private int okCount;
    private int warningCount;
    private int exceededCount;
    private int noBudgetCount;
    private BigDecimal totalAllocated = BigDecimal.ZERO;
    private BigDecimal totalSpent = BigDecimal.ZERO;
    private BigDecimal totalRemaining = BigDecimal.ZERO;
    private BigDecimal overallUtilizationPercentage = BigDecimal.ZERO;
    private String spendCalculationRule;

    public Long getInstitutionId() { return institutionId; }
    public void setInstitutionId(Long institutionId) { this.institutionId = institutionId; }

    public Integer getFiscalYear() { return fiscalYear; }
    public void setFiscalYear(Integer fiscalYear) { this.fiscalYear = fiscalYear; }

    public String getFiscalYearLabel() { return fiscalYearLabel; }
    public void setFiscalYearLabel(String fiscalYearLabel) { this.fiscalYearLabel = fiscalYearLabel; }

    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }

    public int getTotalDepartments() { return totalDepartments; }
    public void setTotalDepartments(int totalDepartments) { this.totalDepartments = totalDepartments; }

    public int getDepartmentsWithBudget() { return departmentsWithBudget; }
    public void setDepartmentsWithBudget(int departmentsWithBudget) { this.departmentsWithBudget = departmentsWithBudget; }

    public int getOkCount() { return okCount; }
    public void setOkCount(int okCount) { this.okCount = okCount; }

    public int getWarningCount() { return warningCount; }
    public void setWarningCount(int warningCount) { this.warningCount = warningCount; }

    public int getExceededCount() { return exceededCount; }
    public void setExceededCount(int exceededCount) { this.exceededCount = exceededCount; }

    public int getNoBudgetCount() { return noBudgetCount; }
    public void setNoBudgetCount(int noBudgetCount) { this.noBudgetCount = noBudgetCount; }

    public BigDecimal getTotalAllocated() { return totalAllocated; }
    public void setTotalAllocated(BigDecimal totalAllocated) { this.totalAllocated = totalAllocated; }

    public BigDecimal getTotalSpent() { return totalSpent; }
    public void setTotalSpent(BigDecimal totalSpent) { this.totalSpent = totalSpent; }

    public BigDecimal getTotalRemaining() { return totalRemaining; }
    public void setTotalRemaining(BigDecimal totalRemaining) { this.totalRemaining = totalRemaining; }

    public BigDecimal getOverallUtilizationPercentage() { return overallUtilizationPercentage; }
    public void setOverallUtilizationPercentage(BigDecimal overallUtilizationPercentage) { this.overallUtilizationPercentage = overallUtilizationPercentage; }

    public String getSpendCalculationRule() { return spendCalculationRule; }
    public void setSpendCalculationRule(String spendCalculationRule) { this.spendCalculationRule = spendCalculationRule; }
}
