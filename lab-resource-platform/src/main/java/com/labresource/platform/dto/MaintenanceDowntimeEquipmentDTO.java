
package com.labresource.platform.dto;

import java.math.BigDecimal;

public class MaintenanceDowntimeEquipmentDTO {

    private Long equipmentId;
    private String equipmentName;
    private String assetTag;
    private Long departmentId;
    private String departmentName;
    private String categoryName;
    private String equipmentStatus;

    private Long totalWorkOrders;
    private Long completedWorkOrders;

    private Long totalDowntimeMinutes;
    private Long downtimeDuringOpenHoursMinutes;

    private BigDecimal averageDowntimePerWorkOrderMinutes;

    private BigDecimal openHoursLostPercentage;

    private BigDecimal totalMaintenanceCost;

    public Long getEquipmentId() {
        return equipmentId;
    }

    public void setEquipmentId(Long equipmentId) {
        this.equipmentId = equipmentId;
    }

    public String getEquipmentName() {
        return equipmentName;
    }

    public void setEquipmentName(String equipmentName) {
        this.equipmentName = equipmentName;
    }

    public String getAssetTag() {
        return assetTag;
    }

    public void setAssetTag(String assetTag) {
        this.assetTag = assetTag;
    }

    public Long getTotalWorkOrders() {
        return totalWorkOrders;
    }

    public void setTotalWorkOrders(Long totalWorkOrders) {
        this.totalWorkOrders = totalWorkOrders;
    }

    public Long getCompletedWorkOrders() {
        return completedWorkOrders;
    }

    public void setCompletedWorkOrders(Long completedWorkOrders) {
        this.completedWorkOrders = completedWorkOrders;
    }

    public Long getTotalDowntimeMinutes() {
        return totalDowntimeMinutes;
    }

    public void setTotalDowntimeMinutes(Long totalDowntimeMinutes) {
        this.totalDowntimeMinutes = totalDowntimeMinutes;
    }

    public Long getDowntimeDuringOpenHoursMinutes() {
        return downtimeDuringOpenHoursMinutes;
    }

    public void setDowntimeDuringOpenHoursMinutes(Long downtimeDuringOpenHoursMinutes) {
        this.downtimeDuringOpenHoursMinutes = downtimeDuringOpenHoursMinutes;
    }

    public BigDecimal getAverageDowntimePerWorkOrderMinutes() {
        return averageDowntimePerWorkOrderMinutes;
    }

    public void setAverageDowntimePerWorkOrderMinutes(
            BigDecimal averageDowntimePerWorkOrderMinutes) {
        this.averageDowntimePerWorkOrderMinutes =
                averageDowntimePerWorkOrderMinutes;
    }

    public BigDecimal getOpenHoursLostPercentage() {
        return openHoursLostPercentage;
    }

    public void setOpenHoursLostPercentage(BigDecimal openHoursLostPercentage) {
        this.openHoursLostPercentage = openHoursLostPercentage;
    }

    public Long getDepartmentId() {
        return departmentId;
    }

    public void setDepartmentId(Long departmentId) {
        this.departmentId = departmentId;
    }

    public String getDepartmentName() {
        return departmentName;
    }

    public void setDepartmentName(String departmentName) {
        this.departmentName = departmentName;
    }

    public String getCategoryName() {
        return categoryName;
    }

    public void setCategoryName(String categoryName) {
        this.categoryName = categoryName;
    }

    public String getEquipmentStatus() {
        return equipmentStatus;
    }

    public void setEquipmentStatus(String equipmentStatus) {
        this.equipmentStatus = equipmentStatus;
    }

    public BigDecimal getTotalMaintenanceCost() {
        return totalMaintenanceCost;
    }

    public void setTotalMaintenanceCost(BigDecimal totalMaintenanceCost) {
        this.totalMaintenanceCost = totalMaintenanceCost;
    }
}
