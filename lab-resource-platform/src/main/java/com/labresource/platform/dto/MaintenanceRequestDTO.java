
package com.labresource.platform.dto;

import com.labresource.platform.entity.MaintenanceType;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public class MaintenanceRequestDTO {

    private Long equipmentId;
    private MaintenanceType maintenanceType;
    private String title;
    private String description;
    private String technicianName;
    private LocalDateTime scheduledDate;
    private BigDecimal expectedDurationHours;
    private BigDecimal maintenanceCost;

    public MaintenanceRequestDTO() {
    }

    public Long getEquipmentId() {
        return equipmentId;
    }

    public void setEquipmentId(Long equipmentId) {
        this.equipmentId = equipmentId;
    }

    public MaintenanceType getMaintenanceType() {
        return maintenanceType;
    }

    public void setMaintenanceType(MaintenanceType maintenanceType) {
        this.maintenanceType = maintenanceType;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getTechnicianName() {
        return technicianName;
    }

    public void setTechnicianName(String technicianName) {
        this.technicianName = technicianName;
    }

    public LocalDateTime getScheduledDate() {
        return scheduledDate;
    }

    public void setScheduledDate(LocalDateTime scheduledDate) {
        this.scheduledDate = scheduledDate;
    }

    public BigDecimal getExpectedDurationHours() {
        return expectedDurationHours;
    }

    public void setExpectedDurationHours(BigDecimal expectedDurationHours) {
        this.expectedDurationHours = expectedDurationHours;
    }

    public BigDecimal getMaintenanceCost() {
        return maintenanceCost;
    }

    public void setMaintenanceCost(BigDecimal maintenanceCost) {
        this.maintenanceCost = maintenanceCost;
    }
}
