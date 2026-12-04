
package com.labresource.platform.dto;

import com.labresource.platform.entity.MaintenancePriority;
import com.labresource.platform.entity.WorkOrderType;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalDateTime;

public class WorkOrderCreateDTO {

    @NotNull(message = "Equipment ID is required")
    private Long equipmentId;

    @NotNull(message = "Work order type is required")
    private WorkOrderType type;

    @NotNull(message = "Priority is required")
    private MaintenancePriority priority;

    @NotBlank(message = "Title is required")
    @Size(max = 150)
    private String title;

    @Size(max = 2000)
    private String description;

    private LocalDate scheduledDate;

    private LocalDateTime expectedStartAt;

    private LocalDateTime expectedEndAt;

    public Long getEquipmentId() {
        return equipmentId;
    }

    public void setEquipmentId(Long equipmentId) {
        this.equipmentId = equipmentId;
    }

    public WorkOrderType getType() {
        return type;
    }

    public void setType(WorkOrderType type) {
        this.type = type;
    }

    public MaintenancePriority getPriority() {
        return priority;
    }

    public void setPriority(MaintenancePriority priority) {
        this.priority = priority;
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

    public LocalDate getScheduledDate() {
        return scheduledDate;
    }

    public void setScheduledDate(LocalDate scheduledDate) {
        this.scheduledDate = scheduledDate;
    }

    public LocalDateTime getExpectedStartAt() {
        return expectedStartAt;
    }

    public void setExpectedStartAt(LocalDateTime expectedStartAt) {
        this.expectedStartAt = expectedStartAt;
    }

    public LocalDateTime getExpectedEndAt() {
        return expectedEndAt;
    }

    public void setExpectedEndAt(LocalDateTime expectedEndAt) {
        this.expectedEndAt = expectedEndAt;
    }
}
