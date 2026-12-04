
package com.labresource.platform.dto;

import com.labresource.platform.entity.PreventiveMaintenanceScheduleStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;

public class PreventiveScheduleResponseDTO {

    private Long id;

    private Long equipmentId;
    private String equipmentName;
    private String equipmentAssetTag;
    private String departmentName;

    private Long createdById;
    private String createdByName;

    private String title;
    private String description;

    private Integer repeatIntervalDays;

    private LocalDate lastCompletedDate;
    private LocalDate nextDueDate;

    private PreventiveMaintenanceScheduleStatus status;

    // Computed condition: OK, DUE_SOON or OVERDUE
    private String condition;

    private Long activeWorkOrderId;
    private String activeWorkOrderNumber;
    private Long latestWorkOrderId;
    private String latestWorkOrderNumber;
    private String latestWorkOrderStatus;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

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

    public String getEquipmentAssetTag() {
        return equipmentAssetTag;
    }

    public void setEquipmentAssetTag(String equipmentAssetTag) {
        this.equipmentAssetTag = equipmentAssetTag;
    }

    public String getDepartmentName() {
        return departmentName;
    }

    public void setDepartmentName(String departmentName) {
        this.departmentName = departmentName;
    }

    public Long getCreatedById() {
        return createdById;
    }

    public void setCreatedById(Long createdById) {
        this.createdById = createdById;
    }

    public String getCreatedByName() {
        return createdByName;
    }

    public void setCreatedByName(String createdByName) {
        this.createdByName = createdByName;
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

    public Integer getRepeatIntervalDays() {
        return repeatIntervalDays;
    }

    public void setRepeatIntervalDays(Integer repeatIntervalDays) {
        this.repeatIntervalDays = repeatIntervalDays;
    }

    public LocalDate getLastCompletedDate() {
        return lastCompletedDate;
    }

    public void setLastCompletedDate(LocalDate lastCompletedDate) {
        this.lastCompletedDate = lastCompletedDate;
    }

    public LocalDate getNextDueDate() {
        return nextDueDate;
    }

    public void setNextDueDate(LocalDate nextDueDate) {
        this.nextDueDate = nextDueDate;
    }

    public PreventiveMaintenanceScheduleStatus getStatus() {
        return status;
    }

    public void setStatus(PreventiveMaintenanceScheduleStatus status) {
        this.status = status;
    }

    public String getCondition() {
        return condition;
    }

    public void setCondition(String condition) {
        this.condition = condition;
    }

    public Long getActiveWorkOrderId() {
        return activeWorkOrderId;
    }

    public void setActiveWorkOrderId(Long activeWorkOrderId) {
        this.activeWorkOrderId = activeWorkOrderId;
    }

    public String getActiveWorkOrderNumber() {
        return activeWorkOrderNumber;
    }

    public void setActiveWorkOrderNumber(String activeWorkOrderNumber) {
        this.activeWorkOrderNumber = activeWorkOrderNumber;
    }

    public Long getLatestWorkOrderId() {
        return latestWorkOrderId;
    }

    public void setLatestWorkOrderId(Long latestWorkOrderId) {
        this.latestWorkOrderId = latestWorkOrderId;
    }

    public String getLatestWorkOrderNumber() {
        return latestWorkOrderNumber;
    }

    public void setLatestWorkOrderNumber(String latestWorkOrderNumber) {
        this.latestWorkOrderNumber = latestWorkOrderNumber;
    }

    public String getLatestWorkOrderStatus() {
        return latestWorkOrderStatus;
    }

    public void setLatestWorkOrderStatus(String latestWorkOrderStatus) {
        this.latestWorkOrderStatus = latestWorkOrderStatus;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
