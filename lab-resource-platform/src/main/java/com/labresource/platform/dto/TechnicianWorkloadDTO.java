package com.labresource.platform.dto;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class TechnicianWorkloadDTO {

    private Long technicianId;
    private String fullName;
    private String email;
    private Long departmentId;
    private String departmentName;

    private long activeTaskCount;
    private long assignedCount;
    private long inProgressCount;
    private long completedCount;
    private long overdueCount;
    private LocalDate nextDueDate;
    private String availabilityStatus;

    private List<TechnicianTaskDTO> assignedTasks = new ArrayList<>();

    public Long getTechnicianId() { return technicianId; }
    public void setTechnicianId(Long technicianId) { this.technicianId = technicianId; }

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public Long getDepartmentId() { return departmentId; }
    public void setDepartmentId(Long departmentId) { this.departmentId = departmentId; }

    public String getDepartmentName() { return departmentName; }
    public void setDepartmentName(String departmentName) { this.departmentName = departmentName; }

    public long getActiveTaskCount() { return activeTaskCount; }
    public void setActiveTaskCount(long activeTaskCount) { this.activeTaskCount = activeTaskCount; }

    public long getAssignedCount() { return assignedCount; }
    public void setAssignedCount(long assignedCount) { this.assignedCount = assignedCount; }

    public long getInProgressCount() { return inProgressCount; }
    public void setInProgressCount(long inProgressCount) { this.inProgressCount = inProgressCount; }

    public long getCompletedCount() { return completedCount; }
    public void setCompletedCount(long completedCount) { this.completedCount = completedCount; }

    public long getOverdueCount() { return overdueCount; }
    public void setOverdueCount(long overdueCount) { this.overdueCount = overdueCount; }

    public LocalDate getNextDueDate() { return nextDueDate; }
    public void setNextDueDate(LocalDate nextDueDate) { this.nextDueDate = nextDueDate; }

    public String getAvailabilityStatus() { return availabilityStatus; }
    public void setAvailabilityStatus(String availabilityStatus) { this.availabilityStatus = availabilityStatus; }

    public List<TechnicianTaskDTO> getAssignedTasks() { return assignedTasks; }
    public void setAssignedTasks(List<TechnicianTaskDTO> assignedTasks) { this.assignedTasks = assignedTasks; }
}
