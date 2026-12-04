
package com.labresource.platform.dto;

import java.math.BigDecimal;

public class MaintenanceDowntimeSummaryDTO {

    private Long totalWorkOrders;

    private Long completedWorkOrders;

    private Long totalDowntimeMinutes;

    private Long downtimeDuringOpenHoursMinutes;

    private BigDecimal averageDowntimePerWorkOrderMinutes;

    private BigDecimal openHoursLostPercentage;

    private BigDecimal totalMaintenanceCost;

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

    public BigDecimal getTotalMaintenanceCost() {
        return totalMaintenanceCost;
    }

    public void setTotalMaintenanceCost(BigDecimal totalMaintenanceCost) {
        this.totalMaintenanceCost = totalMaintenanceCost;
    }
}
