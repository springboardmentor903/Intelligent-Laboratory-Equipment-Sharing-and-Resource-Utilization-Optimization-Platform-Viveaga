package com.labresource.platform.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public class SystemMonitoringDTO {

    private Long institutionId;
    private String institutionName;
    private boolean readOnly;
    private LocalDate lastUtilizationSnapshotDate;
    private SystemCountsDTO systemCounts;
    private List<FailedNotificationDeliveryDTO> failedNotificationDeliveriesLast7Days;
    private List<RoleRequestResponse> pendingDepartmentHeadApprovals;
    private List<ManagerDashboardDTO.MaintenanceEquipmentSummaryDTO> equipmentUnderMaintenance;
    private List<InstitutionUserStatusDTO> users;

    public static class SystemCountsDTO {
        private long totalUsers;
        private long activeUsers;
        private long inactiveUsers;
        private long totalDepartments;
        private long totalEquipment;
        private long availableEquipment;
        private long bookedEquipment;
        private long underMaintenanceEquipment;
        private long outOfServiceEquipment;
        private long retiredEquipment;
        private long totalBookings;
        private long pendingBookings;
        private long activeBookings;
        private long openWorkOrders;
        private long pendingDepartmentHeadApprovalsCount;
        private long failedNotificationDeliveriesLast7DaysCount;

        public long getTotalUsers() { return totalUsers; }
        public void setTotalUsers(long totalUsers) { this.totalUsers = totalUsers; }
        public long getActiveUsers() { return activeUsers; }
        public void setActiveUsers(long activeUsers) { this.activeUsers = activeUsers; }
        public long getInactiveUsers() { return inactiveUsers; }
        public void setInactiveUsers(long inactiveUsers) { this.inactiveUsers = inactiveUsers; }
        public long getTotalDepartments() { return totalDepartments; }
        public void setTotalDepartments(long totalDepartments) { this.totalDepartments = totalDepartments; }
        public long getTotalEquipment() { return totalEquipment; }
        public void setTotalEquipment(long totalEquipment) { this.totalEquipment = totalEquipment; }
        public long getAvailableEquipment() { return availableEquipment; }
        public void setAvailableEquipment(long availableEquipment) { this.availableEquipment = availableEquipment; }
        public long getBookedEquipment() { return bookedEquipment; }
        public void setBookedEquipment(long bookedEquipment) { this.bookedEquipment = bookedEquipment; }
        public long getUnderMaintenanceEquipment() { return underMaintenanceEquipment; }
        public void setUnderMaintenanceEquipment(long underMaintenanceEquipment) { this.underMaintenanceEquipment = underMaintenanceEquipment; }
        public long getOutOfServiceEquipment() { return outOfServiceEquipment; }
        public void setOutOfServiceEquipment(long outOfServiceEquipment) { this.outOfServiceEquipment = outOfServiceEquipment; }
        public long getRetiredEquipment() { return retiredEquipment; }
        public void setRetiredEquipment(long retiredEquipment) { this.retiredEquipment = retiredEquipment; }
        public long getTotalBookings() { return totalBookings; }
        public void setTotalBookings(long totalBookings) { this.totalBookings = totalBookings; }
        public long getPendingBookings() { return pendingBookings; }
        public void setPendingBookings(long pendingBookings) { this.pendingBookings = pendingBookings; }
        public long getActiveBookings() { return activeBookings; }
        public void setActiveBookings(long activeBookings) { this.activeBookings = activeBookings; }
        public long getOpenWorkOrders() { return openWorkOrders; }
        public void setOpenWorkOrders(long openWorkOrders) { this.openWorkOrders = openWorkOrders; }
        public long getPendingDepartmentHeadApprovalsCount() { return pendingDepartmentHeadApprovalsCount; }
        public void setPendingDepartmentHeadApprovalsCount(long pendingDepartmentHeadApprovalsCount) { this.pendingDepartmentHeadApprovalsCount = pendingDepartmentHeadApprovalsCount; }
        public long getFailedNotificationDeliveriesLast7DaysCount() { return failedNotificationDeliveriesLast7DaysCount; }
        public void setFailedNotificationDeliveriesLast7DaysCount(long failedNotificationDeliveriesLast7DaysCount) { this.failedNotificationDeliveriesLast7DaysCount = failedNotificationDeliveriesLast7DaysCount; }
    }

    public static class FailedNotificationDeliveryDTO {
        private Long deliveryId;
        private Long notificationId;
        private String notificationTitle;
        private Long recipientId;
        private String recipientName;
        private String recipientEmail;
        private String channel;
        private String status;
        private int attemptCount;
        private String failureReason;
        private LocalDateTime lastAttemptAt;
        private LocalDateTime updatedAt;

        public Long getDeliveryId() { return deliveryId; }
        public void setDeliveryId(Long deliveryId) { this.deliveryId = deliveryId; }
        public Long getNotificationId() { return notificationId; }
        public void setNotificationId(Long notificationId) { this.notificationId = notificationId; }
        public String getNotificationTitle() { return notificationTitle; }
        public void setNotificationTitle(String notificationTitle) { this.notificationTitle = notificationTitle; }
        public Long getRecipientId() { return recipientId; }
        public void setRecipientId(Long recipientId) { this.recipientId = recipientId; }
        public String getRecipientName() { return recipientName; }
        public void setRecipientName(String recipientName) { this.recipientName = recipientName; }
        public String getRecipientEmail() { return recipientEmail; }
        public void setRecipientEmail(String recipientEmail) { this.recipientEmail = recipientEmail; }
        public String getChannel() { return channel; }
        public void setChannel(String channel) { this.channel = channel; }
        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }
        public int getAttemptCount() { return attemptCount; }
        public void setAttemptCount(int attemptCount) { this.attemptCount = attemptCount; }
        public String getFailureReason() { return failureReason; }
        public void setFailureReason(String failureReason) { this.failureReason = failureReason; }
        public LocalDateTime getLastAttemptAt() { return lastAttemptAt; }
        public void setLastAttemptAt(LocalDateTime lastAttemptAt) { this.lastAttemptAt = lastAttemptAt; }
        public LocalDateTime getUpdatedAt() { return updatedAt; }
        public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
    }

    public static class InstitutionUserStatusDTO {
        private Long id;
        private String fullName;
        private String email;
        private String role;
        private Long departmentId;
        private String departmentName;
        private boolean active;
        private String status;
        private LocalDateTime createdAt;
        private LocalDateTime deactivatedAt;

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public String getFullName() { return fullName; }
        public void setFullName(String fullName) { this.fullName = fullName; }
        public String getEmail() { return email; }
        public void setEmail(String email) { this.email = email; }
        public String getRole() { return role; }
        public void setRole(String role) { this.role = role; }
        public Long getDepartmentId() { return departmentId; }
        public void setDepartmentId(Long departmentId) { this.departmentId = departmentId; }
        public String getDepartmentName() { return departmentName; }
        public void setDepartmentName(String departmentName) { this.departmentName = departmentName; }
        public boolean isActive() { return active; }
        public void setActive(boolean active) { this.active = active; }
        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }
        public LocalDateTime getCreatedAt() { return createdAt; }
        public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
        public LocalDateTime getDeactivatedAt() { return deactivatedAt; }
        public void setDeactivatedAt(LocalDateTime deactivatedAt) { this.deactivatedAt = deactivatedAt; }
    }

    public Long getInstitutionId() { return institutionId; }
    public void setInstitutionId(Long institutionId) { this.institutionId = institutionId; }
    public String getInstitutionName() { return institutionName; }
    public void setInstitutionName(String institutionName) { this.institutionName = institutionName; }
    public boolean isReadOnly() { return readOnly; }
    public void setReadOnly(boolean readOnly) { this.readOnly = readOnly; }
    public LocalDate getLastUtilizationSnapshotDate() { return lastUtilizationSnapshotDate; }
    public void setLastUtilizationSnapshotDate(LocalDate lastUtilizationSnapshotDate) { this.lastUtilizationSnapshotDate = lastUtilizationSnapshotDate; }
    public SystemCountsDTO getSystemCounts() { return systemCounts; }
    public void setSystemCounts(SystemCountsDTO systemCounts) { this.systemCounts = systemCounts; }
    public List<FailedNotificationDeliveryDTO> getFailedNotificationDeliveriesLast7Days() { return failedNotificationDeliveriesLast7Days; }
    public void setFailedNotificationDeliveriesLast7Days(List<FailedNotificationDeliveryDTO> failedNotificationDeliveriesLast7Days) { this.failedNotificationDeliveriesLast7Days = failedNotificationDeliveriesLast7Days; }
    public List<RoleRequestResponse> getPendingDepartmentHeadApprovals() { return pendingDepartmentHeadApprovals; }
    public void setPendingDepartmentHeadApprovals(List<RoleRequestResponse> pendingDepartmentHeadApprovals) { this.pendingDepartmentHeadApprovals = pendingDepartmentHeadApprovals; }
    public List<ManagerDashboardDTO.MaintenanceEquipmentSummaryDTO> getEquipmentUnderMaintenance() { return equipmentUnderMaintenance; }
    public void setEquipmentUnderMaintenance(List<ManagerDashboardDTO.MaintenanceEquipmentSummaryDTO> equipmentUnderMaintenance) { this.equipmentUnderMaintenance = equipmentUnderMaintenance; }
    public List<InstitutionUserStatusDTO> getUsers() { return users; }
    public void setUsers(List<InstitutionUserStatusDTO> users) { this.users = users; }
}
