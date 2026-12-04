package com.labresource.platform.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public class ProcurementRecommendationsResponseDTO {

    private Long institutionId;
    private String institutionName;
    private boolean readOnly;
    private LocalDateTime evaluatedAt;
    private ThresholdsDTO thresholds;
    private List<ProcurementRecommendationDTO> recommendations;

    public static class ThresholdsDTO {
        private BigDecimal highDemandBookingRateThreshold;
        private long highDemandMinWaitlistEntries;
        private int highDemandWindowDays;
        private BigDecimal lowUtilizationThreshold;
        private int lowUtilizationWindowDays;
        private BigDecimal highMaintenanceCostPercentageThreshold;
        private int highMaintenanceWindowMonths;

        public BigDecimal getHighDemandBookingRateThreshold() { return highDemandBookingRateThreshold; }
        public void setHighDemandBookingRateThreshold(BigDecimal highDemandBookingRateThreshold) { this.highDemandBookingRateThreshold = highDemandBookingRateThreshold; }
        public long getHighDemandMinWaitlistEntries() { return highDemandMinWaitlistEntries; }
        public void setHighDemandMinWaitlistEntries(long highDemandMinWaitlistEntries) { this.highDemandMinWaitlistEntries = highDemandMinWaitlistEntries; }
        public int getHighDemandWindowDays() { return highDemandWindowDays; }
        public void setHighDemandWindowDays(int highDemandWindowDays) { this.highDemandWindowDays = highDemandWindowDays; }
        public BigDecimal getLowUtilizationThreshold() { return lowUtilizationThreshold; }
        public void setLowUtilizationThreshold(BigDecimal lowUtilizationThreshold) { this.lowUtilizationThreshold = lowUtilizationThreshold; }
        public int getLowUtilizationWindowDays() { return lowUtilizationWindowDays; }
        public void setLowUtilizationWindowDays(int lowUtilizationWindowDays) { this.lowUtilizationWindowDays = lowUtilizationWindowDays; }
        public BigDecimal getHighMaintenanceCostPercentageThreshold() { return highMaintenanceCostPercentageThreshold; }
        public void setHighMaintenanceCostPercentageThreshold(BigDecimal highMaintenanceCostPercentageThreshold) { this.highMaintenanceCostPercentageThreshold = highMaintenanceCostPercentageThreshold; }
        public int getHighMaintenanceWindowMonths() { return highMaintenanceWindowMonths; }
        public void setHighMaintenanceWindowMonths(int highMaintenanceWindowMonths) { this.highMaintenanceWindowMonths = highMaintenanceWindowMonths; }
    }

    public static class ProcurementRecommendationDTO {
        private String reasonCode;
        private String scopeType;
        private Long categoryId;
        private String categoryName;
        private Long equipmentId;
        private String equipmentName;
        private String assetTag;
        private Long departmentId;
        private String departmentName;
        private Map<String, Object> relevantFigures;
        private String supportingDetails;

        public String getReasonCode() { return reasonCode; }
        public void setReasonCode(String reasonCode) { this.reasonCode = reasonCode; }
        public String getScopeType() { return scopeType; }
        public void setScopeType(String scopeType) { this.scopeType = scopeType; }
        public Long getCategoryId() { return categoryId; }
        public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }
        public String getCategoryName() { return categoryName; }
        public void setCategoryName(String categoryName) { this.categoryName = categoryName; }
        public Long getEquipmentId() { return equipmentId; }
        public void setEquipmentId(Long equipmentId) { this.equipmentId = equipmentId; }
        public String getEquipmentName() { return equipmentName; }
        public void setEquipmentName(String equipmentName) { this.equipmentName = equipmentName; }
        public String getAssetTag() { return assetTag; }
        public void setAssetTag(String assetTag) { this.assetTag = assetTag; }
        public Long getDepartmentId() { return departmentId; }
        public void setDepartmentId(Long departmentId) { this.departmentId = departmentId; }
        public String getDepartmentName() { return departmentName; }
        public void setDepartmentName(String departmentName) { this.departmentName = departmentName; }
        public Map<String, Object> getRelevantFigures() { return relevantFigures; }
        public void setRelevantFigures(Map<String, Object> relevantFigures) { this.relevantFigures = relevantFigures; }
        public String getSupportingDetails() { return supportingDetails; }
        public void setSupportingDetails(String supportingDetails) { this.supportingDetails = supportingDetails; }
    }

    public Long getInstitutionId() { return institutionId; }
    public void setInstitutionId(Long institutionId) { this.institutionId = institutionId; }
    public String getInstitutionName() { return institutionName; }
    public void setInstitutionName(String institutionName) { this.institutionName = institutionName; }
    public boolean isReadOnly() { return readOnly; }
    public void setReadOnly(boolean readOnly) { this.readOnly = readOnly; }
    public LocalDateTime getEvaluatedAt() { return evaluatedAt; }
    public void setEvaluatedAt(LocalDateTime evaluatedAt) { this.evaluatedAt = evaluatedAt; }
    public ThresholdsDTO getThresholds() { return thresholds; }
    public void setThresholds(ThresholdsDTO thresholds) { this.thresholds = thresholds; }
    public List<ProcurementRecommendationDTO> getRecommendations() { return recommendations; }
    public void setRecommendations(List<ProcurementRecommendationDTO> recommendations) { this.recommendations = recommendations; }
}
