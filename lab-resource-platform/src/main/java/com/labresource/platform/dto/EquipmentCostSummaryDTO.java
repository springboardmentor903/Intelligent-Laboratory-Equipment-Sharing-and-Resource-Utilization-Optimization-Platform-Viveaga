package com.labresource.platform.dto;

import java.math.BigDecimal;

public class EquipmentCostSummaryDTO {

    private long equipmentCount;
    private long totalActualUsageMinutes;
    private BigDecimal totalUsageHours = BigDecimal.ZERO;
    private BigDecimal internalUsageCost = BigDecimal.ZERO;
    private BigDecimal externalUsageCost = BigDecimal.ZERO;
    private BigDecimal unassignedUsageCost = BigDecimal.ZERO;
    private BigDecimal totalUsageCost = BigDecimal.ZERO;
    private BigDecimal totalMaintenanceCost = BigDecimal.ZERO;
    private BigDecimal combinedCost = BigDecimal.ZERO;
    private String currency = "INR";

    public long getEquipmentCount() { return equipmentCount; }
    public void setEquipmentCount(long equipmentCount) { this.equipmentCount = equipmentCount; }

    public long getTotalActualUsageMinutes() { return totalActualUsageMinutes; }
    public void setTotalActualUsageMinutes(long totalActualUsageMinutes) { this.totalActualUsageMinutes = totalActualUsageMinutes; }

    public BigDecimal getTotalUsageHours() { return totalUsageHours; }
    public void setTotalUsageHours(BigDecimal totalUsageHours) { this.totalUsageHours = totalUsageHours; }

    public BigDecimal getInternalUsageCost() { return internalUsageCost; }
    public void setInternalUsageCost(BigDecimal internalUsageCost) { this.internalUsageCost = internalUsageCost; }

    public BigDecimal getExternalUsageCost() { return externalUsageCost; }
    public void setExternalUsageCost(BigDecimal externalUsageCost) { this.externalUsageCost = externalUsageCost; }

    public BigDecimal getUnassignedUsageCost() { return unassignedUsageCost; }
    public void setUnassignedUsageCost(BigDecimal unassignedUsageCost) { this.unassignedUsageCost = unassignedUsageCost; }

    public BigDecimal getTotalUsageCost() { return totalUsageCost; }
    public void setTotalUsageCost(BigDecimal totalUsageCost) { this.totalUsageCost = totalUsageCost; }

    public BigDecimal getTotalMaintenanceCost() { return totalMaintenanceCost; }
    public void setTotalMaintenanceCost(BigDecimal totalMaintenanceCost) { this.totalMaintenanceCost = totalMaintenanceCost; }

    public BigDecimal getCombinedCost() { return combinedCost; }
    public void setCombinedCost(BigDecimal combinedCost) { this.combinedCost = combinedCost; }

    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
}
