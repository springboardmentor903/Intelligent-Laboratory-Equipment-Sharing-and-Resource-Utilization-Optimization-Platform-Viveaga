package com.labresource.platform.dto;

import com.labresource.platform.entity.MaintenancePriority;
import com.labresource.platform.entity.TechnicianTaskBucket;
import com.labresource.platform.entity.WorkOrderStatus;
import com.labresource.platform.entity.WorkOrderType;

import java.time.LocalDate;
import java.time.LocalDateTime;

public class TechnicianTaskDTO {

    private Long workOrderId;
    private String workOrderNumber;
    private String title;
    private String description;
    private WorkOrderType type;
    private WorkOrderStatus status;
    private MaintenancePriority priority;

    private Long equipmentId;
    private String equipmentName;
    private String assetTag;
    private String equipmentStatus;
    private String departmentName;

    private LocalDate scheduledDate;
    private LocalDate effectiveDueDate;
    private LocalDateTime expectedStartAt;
    private LocalDateTime expectedEndAt;
    private LocalDateTime actualStartAt;
    private LocalDateTime actualEndAt;
    private LocalDateTime createdAt;

    private TechnicianTaskBucket dueBucket;
    private Long daysUntilDue;

    public Long getWorkOrderId() { return workOrderId; }
    public void setWorkOrderId(Long workOrderId) { this.workOrderId = workOrderId; }

    public String getWorkOrderNumber() { return workOrderNumber; }
    public void setWorkOrderNumber(String workOrderNumber) { this.workOrderNumber = workOrderNumber; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public WorkOrderType getType() { return type; }
    public void setType(WorkOrderType type) { this.type = type; }

    public WorkOrderStatus getStatus() { return status; }
    public void setStatus(WorkOrderStatus status) { this.status = status; }

    public MaintenancePriority getPriority() { return priority; }
    public void setPriority(MaintenancePriority priority) { this.priority = priority; }

    public Long getEquipmentId() { return equipmentId; }
    public void setEquipmentId(Long equipmentId) { this.equipmentId = equipmentId; }

    public String getEquipmentName() { return equipmentName; }
    public void setEquipmentName(String equipmentName) { this.equipmentName = equipmentName; }

    public String getAssetTag() { return assetTag; }
    public void setAssetTag(String assetTag) { this.assetTag = assetTag; }

    public String getEquipmentStatus() { return equipmentStatus; }
    public void setEquipmentStatus(String equipmentStatus) { this.equipmentStatus = equipmentStatus; }

    public String getDepartmentName() { return departmentName; }
    public void setDepartmentName(String departmentName) { this.departmentName = departmentName; }

    public LocalDate getScheduledDate() { return scheduledDate; }
    public void setScheduledDate(LocalDate scheduledDate) { this.scheduledDate = scheduledDate; }

    public LocalDate getEffectiveDueDate() { return effectiveDueDate; }
    public void setEffectiveDueDate(LocalDate effectiveDueDate) { this.effectiveDueDate = effectiveDueDate; }

    public LocalDateTime getExpectedStartAt() { return expectedStartAt; }
    public void setExpectedStartAt(LocalDateTime expectedStartAt) { this.expectedStartAt = expectedStartAt; }

    public LocalDateTime getExpectedEndAt() { return expectedEndAt; }
    public void setExpectedEndAt(LocalDateTime expectedEndAt) { this.expectedEndAt = expectedEndAt; }

    public LocalDateTime getActualStartAt() { return actualStartAt; }
    public void setActualStartAt(LocalDateTime actualStartAt) { this.actualStartAt = actualStartAt; }

    public LocalDateTime getActualEndAt() { return actualEndAt; }
    public void setActualEndAt(LocalDateTime actualEndAt) { this.actualEndAt = actualEndAt; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public TechnicianTaskBucket getDueBucket() { return dueBucket; }
    public void setDueBucket(TechnicianTaskBucket dueBucket) { this.dueBucket = dueBucket; }

    public Long getDaysUntilDue() { return daysUntilDue; }
    public void setDaysUntilDue(Long daysUntilDue) { this.daysUntilDue = daysUntilDue; }
}
