
package com.labresource.platform.entity;

import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "work_orders",
        indexes = {
                @Index(name = "idx_work_order_equipment", columnList = "equipment_id"),
                @Index(name = "idx_work_order_status", columnList = "status"),
                @Index(name = "idx_work_order_technician", columnList = "assigned_technician_id"),
                @Index(name = "idx_work_order_schedule", columnList = "preventive_schedule_id")
        }
)
public class WorkOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 30)
    private String workOrderNumber;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "equipment_id", nullable = false)
    private Equipment equipment;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "maintenance_request_id", unique = true)
    private MaintenanceRequest maintenanceRequest;

    // One schedule can generate multiple work orders over time.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "preventive_schedule_id")
    private PreventiveMaintenanceSchedule preventiveSchedule;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_technician_id")
    private User assignedTechnician;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by_id", nullable = false)
    private User createdBy;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private WorkOrderType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private WorkOrderStatus status = WorkOrderStatus.OPEN;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MaintenancePriority priority;

    @Column(nullable = false, length = 150)
    private String title;

    @Column(length = 2000)
    private String description;

    private LocalDate scheduledDate;

    private LocalDateTime expectedStartAt;

    private LocalDateTime expectedEndAt;

    private LocalDateTime actualStartAt;

    private LocalDateTime actualEndAt;

    private LocalDateTime downtimeStartAt;

    private LocalDateTime downtimeEndAt;

    @Column(precision = 12, scale = 2)
    private BigDecimal actualCost;

    @Column(length = 2000)
    private String resolutionNotes;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();

    @PreUpdate
    public void updateTimestamp() {
        this.updatedAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getWorkOrderNumber() {
        return workOrderNumber;
    }

    public void setWorkOrderNumber(String workOrderNumber) {
        this.workOrderNumber = workOrderNumber;
    }

    public Equipment getEquipment() {
        return equipment;
    }

    public void setEquipment(Equipment equipment) {
        this.equipment = equipment;
    }

    public MaintenanceRequest getMaintenanceRequest() {
        return maintenanceRequest;
    }

    public void setMaintenanceRequest(MaintenanceRequest maintenanceRequest) {
        this.maintenanceRequest = maintenanceRequest;
    }

    public PreventiveMaintenanceSchedule getPreventiveSchedule() {
        return preventiveSchedule;
    }

    public void setPreventiveSchedule(PreventiveMaintenanceSchedule preventiveSchedule) {
        this.preventiveSchedule = preventiveSchedule;
    }

    public User getAssignedTechnician() {
        return assignedTechnician;
    }

    public void setAssignedTechnician(User assignedTechnician) {
        this.assignedTechnician = assignedTechnician;
    }

    public User getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(User createdBy) {
        this.createdBy = createdBy;
    }

    public WorkOrderType getType() {
        return type;
    }

    public void setType(WorkOrderType type) {
        this.type = type;
    }

    public WorkOrderStatus getStatus() {
        return status;
    }

    public void setStatus(WorkOrderStatus status) {
        this.status = status;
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

    public LocalDateTime getActualStartAt() {
        return actualStartAt;
    }

    public void setActualStartAt(LocalDateTime actualStartAt) {
        this.actualStartAt = actualStartAt;
    }

    public LocalDateTime getActualEndAt() {
        return actualEndAt;
    }

    public void setActualEndAt(LocalDateTime actualEndAt) {
        this.actualEndAt = actualEndAt;
    }

    public LocalDateTime getDowntimeStartAt() {
        return downtimeStartAt;
    }

    public void setDowntimeStartAt(LocalDateTime downtimeStartAt) {
        this.downtimeStartAt = downtimeStartAt;
    }

    public LocalDateTime getDowntimeEndAt() {
        return downtimeEndAt;
    }

    public void setDowntimeEndAt(LocalDateTime downtimeEndAt) {
        this.downtimeEndAt = downtimeEndAt;
    }

    public BigDecimal getActualCost() {
        return actualCost;
    }

    public void setActualCost(BigDecimal actualCost) {
        this.actualCost = actualCost;
    }

    public String getResolutionNotes() {
        return resolutionNotes;
    }

    public void setResolutionNotes(String resolutionNotes) {
        this.resolutionNotes = resolutionNotes;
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
