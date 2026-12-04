package com.labresource.platform.dto;

import java.math.BigDecimal;

public class EquipmentCostDTO {

    private Long equipmentId;
    private String equipmentName;
    private String assetTag;
    private Long departmentId;
    private String departmentName;

    private long totalActualUsageMinutes;
    private BigDecimal usageHours = BigDecimal.ZERO;

    private BigDecimal internalUsageCost = BigDecimal.ZERO;
    private BigDecimal externalUsageCost = BigDecimal.ZERO;
    private BigDecimal unassignedUsageCost = BigDecimal.ZERO;
    private BigDecimal totalUsageCost = BigDecimal.ZERO;
    private BigDecimal maintenanceCost = BigDecimal.ZERO;
    private BigDecimal combinedCost = BigDecimal.ZERO;
    private long chargeCount;
    private long completedMaintenanceCount;
    private String currency = "INR";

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

    public long getTotalActualUsageMinutes() { return totalActualUsageMinutes; }
    public void setTotalActualUsageMinutes(long totalActualUsageMinutes) { this.totalActualUsageMinutes = totalActualUsageMinutes; }

    public BigDecimal getUsageHours() { return usageHours; }
    public void setUsageHours(BigDecimal usageHours) { this.usageHours = usageHours; }

    public BigDecimal getInternalUsageCost() { return internalUsageCost; }
    public void setInternalUsageCost(BigDecimal internalUsageCost) { this.internalUsageCost = internalUsageCost; }

    public BigDecimal getExternalUsageCost() { return externalUsageCost; }
    public void setExternalUsageCost(BigDecimal externalUsageCost) { this.externalUsageCost = externalUsageCost; }

    public BigDecimal getUnassignedUsageCost() { return unassignedUsageCost; }
    public void setUnassignedUsageCost(BigDecimal unassignedUsageCost) { this.unassignedUsageCost = unassignedUsageCost; }

    public BigDecimal getTotalUsageCost() { return totalUsageCost; }
    public void setTotalUsageCost(BigDecimal totalUsageCost) { this.totalUsageCost = totalUsageCost; }

    public BigDecimal getMaintenanceCost() { return maintenanceCost; }
    public void setMaintenanceCost(BigDecimal maintenanceCost) { this.maintenanceCost = maintenanceCost; }

    public BigDecimal getCombinedCost() { return combinedCost; }
    public void setCombinedCost(BigDecimal combinedCost) { this.combinedCost = combinedCost; }

    public long getChargeCount() { return chargeCount; }
    public void setChargeCount(long chargeCount) { this.chargeCount = chargeCount; }

    public long getCompletedMaintenanceCount() { return completedMaintenanceCount; }
    public void setCompletedMaintenanceCount(long completedMaintenanceCount) { this.completedMaintenanceCount = completedMaintenanceCount; }

    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
}
