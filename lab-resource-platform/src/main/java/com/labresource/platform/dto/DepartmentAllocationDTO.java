package com.labresource.platform.dto;

import java.math.BigDecimal;

public class DepartmentAllocationDTO {

    private Long departmentId;
    private String departmentName;
    private BigDecimal internalCost = BigDecimal.ZERO;
    private BigDecimal externalCost = BigDecimal.ZERO;
    private BigDecimal unassignedCost = BigDecimal.ZERO;
    private BigDecimal totalCost = BigDecimal.ZERO;
    private BigDecimal percentageShare = BigDecimal.ZERO;
    private long numberOfCharges;
    private long totalUsageMinutes;
    private BigDecimal totalUsageHours = BigDecimal.ZERO;
    private String currency = "INR";

    public Long getDepartmentId() { return departmentId; }
    public void setDepartmentId(Long departmentId) { this.departmentId = departmentId; }

    public String getDepartmentName() { return departmentName; }
    public void setDepartmentName(String departmentName) { this.departmentName = departmentName; }

    public BigDecimal getInternalCost() { return internalCost; }
    public void setInternalCost(BigDecimal internalCost) { this.internalCost = internalCost; }

    public BigDecimal getExternalCost() { return externalCost; }
    public void setExternalCost(BigDecimal externalCost) { this.externalCost = externalCost; }

    public BigDecimal getUnassignedCost() { return unassignedCost; }
    public void setUnassignedCost(BigDecimal unassignedCost) { this.unassignedCost = unassignedCost; }

    public BigDecimal getTotalCost() { return totalCost; }
    public void setTotalCost(BigDecimal totalCost) { this.totalCost = totalCost; }

    public BigDecimal getPercentageShare() { return percentageShare; }
    public void setPercentageShare(BigDecimal percentageShare) { this.percentageShare = percentageShare; }

    public long getNumberOfCharges() { return numberOfCharges; }
    public void setNumberOfCharges(long numberOfCharges) { this.numberOfCharges = numberOfCharges; }

    public long getTotalUsageMinutes() { return totalUsageMinutes; }
    public void setTotalUsageMinutes(long totalUsageMinutes) { this.totalUsageMinutes = totalUsageMinutes; }

    public BigDecimal getTotalUsageHours() { return totalUsageHours; }
    public void setTotalUsageHours(BigDecimal totalUsageHours) { this.totalUsageHours = totalUsageHours; }

    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
}
