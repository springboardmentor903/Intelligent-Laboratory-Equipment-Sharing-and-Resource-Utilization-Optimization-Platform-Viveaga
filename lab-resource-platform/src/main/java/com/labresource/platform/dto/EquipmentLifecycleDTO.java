package com.labresource.platform.dto;

import com.labresource.platform.entity.CalibrationStatus;
import com.labresource.platform.entity.EquipmentStatus;

import java.math.BigDecimal;
import java.time.LocalDate;

public class EquipmentLifecycleDTO {

    private Long equipmentId;
    private String equipmentName;
    private String assetTag;
    private String model;
    private String manufacturer;
    private Long categoryId;
    private String categoryName;
    private Long departmentId;
    private String departmentName;

    private LocalDate purchaseDate;
    private Long ageDays;
    private Long ageMonths;
    private BigDecimal ageYears;
    private String equipmentAgeLabel;

    private EquipmentStatus currentStatus;
    private CalibrationStatus latestCalibrationStatus;
    private LocalDate latestCalibrationDate;
    private LocalDate nextCalibrationDueDate;

    private long workOrderCount;
    private long completedWorkOrderCount;
    private long downtimeMinutes;
    private BigDecimal downtimeHours;

    private BigDecimal purchaseCost;
    private BigDecimal maintenanceCost;
    private BigDecimal usageCharges;
    private BigDecimal roiPercentage;
    private String currency;

    public Long getEquipmentId() { return equipmentId; }
    public void setEquipmentId(Long equipmentId) { this.equipmentId = equipmentId; }
    public String getEquipmentName() { return equipmentName; }
    public void setEquipmentName(String equipmentName) { this.equipmentName = equipmentName; }
    public String getAssetTag() { return assetTag; }
    public void setAssetTag(String assetTag) { this.assetTag = assetTag; }
    public String getModel() { return model; }
    public void setModel(String model) { this.model = model; }
    public String getManufacturer() { return manufacturer; }
    public void setManufacturer(String manufacturer) { this.manufacturer = manufacturer; }
    public Long getCategoryId() { return categoryId; }
    public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }
    public String getCategoryName() { return categoryName; }
    public void setCategoryName(String categoryName) { this.categoryName = categoryName; }
    public Long getDepartmentId() { return departmentId; }
    public void setDepartmentId(Long departmentId) { this.departmentId = departmentId; }
    public String getDepartmentName() { return departmentName; }
    public void setDepartmentName(String departmentName) { this.departmentName = departmentName; }
    public LocalDate getPurchaseDate() { return purchaseDate; }
    public void setPurchaseDate(LocalDate purchaseDate) { this.purchaseDate = purchaseDate; }
    public Long getAgeDays() { return ageDays; }
    public void setAgeDays(Long ageDays) { this.ageDays = ageDays; }
    public Long getAgeMonths() { return ageMonths; }
    public void setAgeMonths(Long ageMonths) { this.ageMonths = ageMonths; }
    public BigDecimal getAgeYears() { return ageYears; }
    public void setAgeYears(BigDecimal ageYears) { this.ageYears = ageYears; }
    public String getEquipmentAgeLabel() { return equipmentAgeLabel; }
    public void setEquipmentAgeLabel(String equipmentAgeLabel) { this.equipmentAgeLabel = equipmentAgeLabel; }
    public EquipmentStatus getCurrentStatus() { return currentStatus; }
    public void setCurrentStatus(EquipmentStatus currentStatus) { this.currentStatus = currentStatus; }
    public CalibrationStatus getLatestCalibrationStatus() { return latestCalibrationStatus; }
    public void setLatestCalibrationStatus(CalibrationStatus latestCalibrationStatus) { this.latestCalibrationStatus = latestCalibrationStatus; }
    public LocalDate getLatestCalibrationDate() { return latestCalibrationDate; }
    public void setLatestCalibrationDate(LocalDate latestCalibrationDate) { this.latestCalibrationDate = latestCalibrationDate; }
    public LocalDate getNextCalibrationDueDate() { return nextCalibrationDueDate; }
    public void setNextCalibrationDueDate(LocalDate nextCalibrationDueDate) { this.nextCalibrationDueDate = nextCalibrationDueDate; }
    public long getWorkOrderCount() { return workOrderCount; }
    public void setWorkOrderCount(long workOrderCount) { this.workOrderCount = workOrderCount; }
    public long getCompletedWorkOrderCount() { return completedWorkOrderCount; }
    public void setCompletedWorkOrderCount(long completedWorkOrderCount) { this.completedWorkOrderCount = completedWorkOrderCount; }
    public long getDowntimeMinutes() { return downtimeMinutes; }
    public void setDowntimeMinutes(long downtimeMinutes) { this.downtimeMinutes = downtimeMinutes; }
    public BigDecimal getDowntimeHours() { return downtimeHours; }
    public void setDowntimeHours(BigDecimal downtimeHours) { this.downtimeHours = downtimeHours; }
    public BigDecimal getPurchaseCost() { return purchaseCost; }
    public void setPurchaseCost(BigDecimal purchaseCost) { this.purchaseCost = purchaseCost; }
    public BigDecimal getMaintenanceCost() { return maintenanceCost; }
    public void setMaintenanceCost(BigDecimal maintenanceCost) { this.maintenanceCost = maintenanceCost; }
    public BigDecimal getUsageCharges() { return usageCharges; }
    public void setUsageCharges(BigDecimal usageCharges) { this.usageCharges = usageCharges; }
    public BigDecimal getRoiPercentage() { return roiPercentage; }
    public void setRoiPercentage(BigDecimal roiPercentage) { this.roiPercentage = roiPercentage; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
}
