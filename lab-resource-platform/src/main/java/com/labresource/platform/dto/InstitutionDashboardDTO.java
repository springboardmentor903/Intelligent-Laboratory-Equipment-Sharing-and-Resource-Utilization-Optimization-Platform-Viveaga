package com.labresource.platform.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public class InstitutionDashboardDTO {

    private Long institutionId;
    private String institutionName;
    private LocalDate fromDate;
    private LocalDate toDate;
    private Integer fiscalYear;
    private boolean readOnly;

    private List<DepartmentUtilizationTargetDTO> departmentUtilization;
    private List<MonthlyUtilizationTrendDTO> monthlyUtilizationTrends;
    private List<IdleTimeDTO> idleEquipmentAlerts;
    private InterInstitutionSharingSummaryDTO interInstitutionSharingAnalytics;
    private BigDecimal crossDepartmentSharingHours;
    private List<DepartmentSharingPairDTO> topDepartmentSharingPairs;
    private InstitutionCostBudgetSummaryDTO costAndBudgetSummary;

    public static class DepartmentUtilizationTargetDTO {
        private Long departmentId;
        private String departmentName;
        private BigDecimal usedHours;
        private BigDecimal availableHours;
        private BigDecimal utilizationPercentage;
        private BigDecimal targetUtilizationPercentage;
        private BigDecimal utilizationGapPercentage;
        private boolean meetingTarget;

        public Long getDepartmentId() { return departmentId; }
        public void setDepartmentId(Long departmentId) { this.departmentId = departmentId; }
        public String getDepartmentName() { return departmentName; }
        public void setDepartmentName(String departmentName) { this.departmentName = departmentName; }
        public BigDecimal getUsedHours() { return usedHours; }
        public void setUsedHours(BigDecimal usedHours) { this.usedHours = usedHours; }
        public BigDecimal getAvailableHours() { return availableHours; }
        public void setAvailableHours(BigDecimal availableHours) { this.availableHours = availableHours; }
        public BigDecimal getUtilizationPercentage() { return utilizationPercentage; }
        public void setUtilizationPercentage(BigDecimal utilizationPercentage) { this.utilizationPercentage = utilizationPercentage; }
        public BigDecimal getTargetUtilizationPercentage() { return targetUtilizationPercentage; }
        public void setTargetUtilizationPercentage(BigDecimal targetUtilizationPercentage) { this.targetUtilizationPercentage = targetUtilizationPercentage; }
        public BigDecimal getUtilizationGapPercentage() { return utilizationGapPercentage; }
        public void setUtilizationGapPercentage(BigDecimal utilizationGapPercentage) { this.utilizationGapPercentage = utilizationGapPercentage; }
        public boolean isMeetingTarget() { return meetingTarget; }
        public void setMeetingTarget(boolean meetingTarget) { this.meetingTarget = meetingTarget; }
    }

    public static class MonthlyUtilizationTrendDTO {
        private String yearMonth;
        private BigDecimal utilizationPercentage;
        private BigDecimal targetPercentage;
        private BigDecimal usedHours;
        private BigDecimal availableHours;
        private LocalDate snapshotDate;
        private String source;

        public String getYearMonth() { return yearMonth; }
        public void setYearMonth(String yearMonth) { this.yearMonth = yearMonth; }
        public BigDecimal getUtilizationPercentage() { return utilizationPercentage; }
        public void setUtilizationPercentage(BigDecimal utilizationPercentage) { this.utilizationPercentage = utilizationPercentage; }
        public BigDecimal getTargetPercentage() { return targetPercentage; }
        public void setTargetPercentage(BigDecimal targetPercentage) { this.targetPercentage = targetPercentage; }
        public BigDecimal getUsedHours() { return usedHours; }
        public void setUsedHours(BigDecimal usedHours) { this.usedHours = usedHours; }
        public BigDecimal getAvailableHours() { return availableHours; }
        public void setAvailableHours(BigDecimal availableHours) { this.availableHours = availableHours; }
        public LocalDate getSnapshotDate() { return snapshotDate; }
        public void setSnapshotDate(LocalDate snapshotDate) { this.snapshotDate = snapshotDate; }
        public String getSource() { return source; }
        public void setSource(String source) { this.source = source; }
    }

    public static class InterInstitutionSharingSummaryDTO {
        private Map<String, Object> summary;
        private List<Map<String, Object>> monthlyTrend;
        private List<Map<String, Object>> partners;

        public Map<String, Object> getSummary() { return summary; }
        public void setSummary(Map<String, Object> summary) { this.summary = summary; }
        public List<Map<String, Object>> getMonthlyTrend() { return monthlyTrend; }
        public void setMonthlyTrend(List<Map<String, Object>> monthlyTrend) { this.monthlyTrend = monthlyTrend; }
        public List<Map<String, Object>> getPartners() { return partners; }
        public void setPartners(List<Map<String, Object>> partners) { this.partners = partners; }
    }

    public static class DepartmentSharingPairDTO {
        private Long ownerDepartmentId;
        private String ownerDepartmentName;
        private Long userDepartmentId;
        private String userDepartmentName;
        private BigDecimal sharedHours;
        private long usageSessionCount;

        public Long getOwnerDepartmentId() { return ownerDepartmentId; }
        public void setOwnerDepartmentId(Long ownerDepartmentId) { this.ownerDepartmentId = ownerDepartmentId; }
        public String getOwnerDepartmentName() { return ownerDepartmentName; }
        public void setOwnerDepartmentName(String ownerDepartmentName) { this.ownerDepartmentName = ownerDepartmentName; }
        public Long getUserDepartmentId() { return userDepartmentId; }
        public void setUserDepartmentId(Long userDepartmentId) { this.userDepartmentId = userDepartmentId; }
        public String getUserDepartmentName() { return userDepartmentName; }
        public void setUserDepartmentName(String userDepartmentName) { this.userDepartmentName = userDepartmentName; }
        public BigDecimal getSharedHours() { return sharedHours; }
        public void setSharedHours(BigDecimal sharedHours) { this.sharedHours = sharedHours; }
        public long getUsageSessionCount() { return usageSessionCount; }
        public void setUsageSessionCount(long usageSessionCount) { this.usageSessionCount = usageSessionCount; }
    }

    public static class InstitutionCostBudgetSummaryDTO {
        private EquipmentCostSummaryDTO costSummary;
        private DepartmentBudgetSummaryDTO budgetSummary;
        private FinancialSummaryDTO financialSummary;

        public EquipmentCostSummaryDTO getCostSummary() { return costSummary; }
        public void setCostSummary(EquipmentCostSummaryDTO costSummary) { this.costSummary = costSummary; }
        public DepartmentBudgetSummaryDTO getBudgetSummary() { return budgetSummary; }
        public void setBudgetSummary(DepartmentBudgetSummaryDTO budgetSummary) { this.budgetSummary = budgetSummary; }
        public FinancialSummaryDTO getFinancialSummary() { return financialSummary; }
        public void setFinancialSummary(FinancialSummaryDTO financialSummary) { this.financialSummary = financialSummary; }
    }

    public Long getInstitutionId() { return institutionId; }
    public void setInstitutionId(Long institutionId) { this.institutionId = institutionId; }
    public String getInstitutionName() { return institutionName; }
    public void setInstitutionName(String institutionName) { this.institutionName = institutionName; }
    public LocalDate getFromDate() { return fromDate; }
    public void setFromDate(LocalDate fromDate) { this.fromDate = fromDate; }
    public LocalDate getToDate() { return toDate; }
    public void setToDate(LocalDate toDate) { this.toDate = toDate; }
    public Integer getFiscalYear() { return fiscalYear; }
    public void setFiscalYear(Integer fiscalYear) { this.fiscalYear = fiscalYear; }
    public boolean isReadOnly() { return readOnly; }
    public void setReadOnly(boolean readOnly) { this.readOnly = readOnly; }
    public List<DepartmentUtilizationTargetDTO> getDepartmentUtilization() { return departmentUtilization; }
    public void setDepartmentUtilization(List<DepartmentUtilizationTargetDTO> departmentUtilization) { this.departmentUtilization = departmentUtilization; }
    public List<MonthlyUtilizationTrendDTO> getMonthlyUtilizationTrends() { return monthlyUtilizationTrends; }
    public void setMonthlyUtilizationTrends(List<MonthlyUtilizationTrendDTO> monthlyUtilizationTrends) { this.monthlyUtilizationTrends = monthlyUtilizationTrends; }
    public List<IdleTimeDTO> getIdleEquipmentAlerts() { return idleEquipmentAlerts; }
    public void setIdleEquipmentAlerts(List<IdleTimeDTO> idleEquipmentAlerts) { this.idleEquipmentAlerts = idleEquipmentAlerts; }
    public InterInstitutionSharingSummaryDTO getInterInstitutionSharingAnalytics() { return interInstitutionSharingAnalytics; }
    public void setInterInstitutionSharingAnalytics(InterInstitutionSharingSummaryDTO interInstitutionSharingAnalytics) { this.interInstitutionSharingAnalytics = interInstitutionSharingAnalytics; }
    public BigDecimal getCrossDepartmentSharingHours() { return crossDepartmentSharingHours; }
    public void setCrossDepartmentSharingHours(BigDecimal crossDepartmentSharingHours) { this.crossDepartmentSharingHours = crossDepartmentSharingHours; }
    public List<DepartmentSharingPairDTO> getTopDepartmentSharingPairs() { return topDepartmentSharingPairs; }
    public void setTopDepartmentSharingPairs(List<DepartmentSharingPairDTO> topDepartmentSharingPairs) { this.topDepartmentSharingPairs = topDepartmentSharingPairs; }
    public InstitutionCostBudgetSummaryDTO getCostAndBudgetSummary() { return costAndBudgetSummary; }
    public void setCostAndBudgetSummary(InstitutionCostBudgetSummaryDTO costAndBudgetSummary) { this.costAndBudgetSummary = costAndBudgetSummary; }
}
