package com.labresource.platform.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public class ManagerDashboardDTO {

    private String role;
    private Long institutionId;
    private String institutionName;
    private Long departmentId;
    private String departmentName;
    private LocalDate fromDate;
    private LocalDate toDate;

    private UtilizationTargetSummaryDTO utilizationAgainstTarget;
    private List<EquipmentHeatmapDTO> utilizationHeatmap;
    private BigDecimal bookingAdoptionPercentage;
    private long equipmentWithBookingsCount;
    private long totalBookableEquipmentCount;
    private BigDecimal noShowRate;
    private long noShowCount;
    private long totalEvaluatedBookingsCount;
    private List<HighDemandEquipmentDTO> highDemandEquipment;
    private Map<String, Long> openWorkOrdersByStatus;
    private long totalOpenWorkOrders;
    private List<MaintenanceEquipmentSummaryDTO> equipmentUnderMaintenance;
    private PreventiveScheduleOverviewDTO preventiveSchedules;
    private Map<String, Long> calibrationOverviewCounts;
    private long totalCalibrationTrackedEquipment;
    private List<ResearcherDashboardDTO.DashboardBookingItemDTO> pendingBookingApprovals;
    private Long pendingBookingApprovalCount;
    private List<DepartmentSharingRequestSummaryDTO> departmentSharingRequests;

    public static class UtilizationTargetSummaryDTO {
        private BigDecimal actualUtilizationPercentage;
        private BigDecimal targetUtilizationPercentage;
        private BigDecimal gapPercentage;
        private BigDecimal totalUsedHours;
        private BigDecimal totalAvailableHours;
        private boolean meetingTarget;
        private List<InstitutionDashboardDTO.DepartmentUtilizationTargetDTO> departmentBreakdown;

        public BigDecimal getActualUtilizationPercentage() { return actualUtilizationPercentage; }
        public void setActualUtilizationPercentage(BigDecimal actualUtilizationPercentage) { this.actualUtilizationPercentage = actualUtilizationPercentage; }
        public BigDecimal getTargetUtilizationPercentage() { return targetUtilizationPercentage; }
        public void setTargetUtilizationPercentage(BigDecimal targetUtilizationPercentage) { this.targetUtilizationPercentage = targetUtilizationPercentage; }
        public BigDecimal getGapPercentage() { return gapPercentage; }
        public void setGapPercentage(BigDecimal gapPercentage) { this.gapPercentage = gapPercentage; }
        public BigDecimal getTotalUsedHours() { return totalUsedHours; }
        public void setTotalUsedHours(BigDecimal totalUsedHours) { this.totalUsedHours = totalUsedHours; }
        public BigDecimal getTotalAvailableHours() { return totalAvailableHours; }
        public void setTotalAvailableHours(BigDecimal totalAvailableHours) { this.totalAvailableHours = totalAvailableHours; }
        public boolean isMeetingTarget() { return meetingTarget; }
        public void setMeetingTarget(boolean meetingTarget) { this.meetingTarget = meetingTarget; }
        public List<InstitutionDashboardDTO.DepartmentUtilizationTargetDTO> getDepartmentBreakdown() { return departmentBreakdown; }
        public void setDepartmentBreakdown(List<InstitutionDashboardDTO.DepartmentUtilizationTargetDTO> departmentBreakdown) { this.departmentBreakdown = departmentBreakdown; }
    }

    public static class HighDemandEquipmentDTO {
        private Long equipmentId;
        private String equipmentName;
        private String assetTag;
        private String departmentName;
        private String categoryName;
        private long bookingCount;
        private long waitlistCount;
        private String demandLevel;

        public Long getEquipmentId() { return equipmentId; }
        public void setEquipmentId(Long equipmentId) { this.equipmentId = equipmentId; }
        public String getEquipmentName() { return equipmentName; }
        public void setEquipmentName(String equipmentName) { this.equipmentName = equipmentName; }
        public String getAssetTag() { return assetTag; }
        public void setAssetTag(String assetTag) { this.assetTag = assetTag; }
        public String getDepartmentName() { return departmentName; }
        public void setDepartmentName(String departmentName) { this.departmentName = departmentName; }
        public String getCategoryName() { return categoryName; }
        public void setCategoryName(String categoryName) { this.categoryName = categoryName; }
        public long getBookingCount() { return bookingCount; }
        public void setBookingCount(long bookingCount) { this.bookingCount = bookingCount; }
        public long getWaitlistCount() { return waitlistCount; }
        public void setWaitlistCount(long waitlistCount) { this.waitlistCount = waitlistCount; }
        public String getDemandLevel() { return demandLevel; }
        public void setDemandLevel(String demandLevel) { this.demandLevel = demandLevel; }
    }

    public static class MaintenanceEquipmentSummaryDTO {
        private Long equipmentId;
        private String equipmentName;
        private String assetTag;
        private Long departmentId;
        private String departmentName;
        private Long activeWorkOrderId;
        private String activeWorkOrderNumber;
        private String activeWorkOrderStatus;
        private String workOrderTitle;
        private String assignedTechnicianName;
        private LocalDateTime actualStartAt;
        private LocalDateTime expectedEndAt;

        public Long getEquipmentId() { return equipmentId; }
        public void setEquipmentId(Long equipmentId) { this.equipmentId = equipmentId; }
        public String getEquipmentName() { return equipmentName; }
        public void setEquipmentName(String equipmentName) { this.equipmentName = equipmentName; }
        public String getAssetTag() { return assetTag; }
        public void setAssetTag(String assetTag) { this.assetTag = assetTag; }
        public Long getDepartmentId() { return departmentId; }
        public void setDepartmentId(Long departmentId) { this.departmentId = departmentId; }
        public String getDepartmentName() { return departmentName; }
        public void setDepartmentName(String departmentName) { this.departmentName = departmentName; }
        public Long getActiveWorkOrderId() { return activeWorkOrderId; }
        public void setActiveWorkOrderId(Long activeWorkOrderId) { this.activeWorkOrderId = activeWorkOrderId; }
        public String getActiveWorkOrderNumber() { return activeWorkOrderNumber; }
        public void setActiveWorkOrderNumber(String activeWorkOrderNumber) { this.activeWorkOrderNumber = activeWorkOrderNumber; }
        public String getActiveWorkOrderStatus() { return activeWorkOrderStatus; }
        public void setActiveWorkOrderStatus(String activeWorkOrderStatus) { this.activeWorkOrderStatus = activeWorkOrderStatus; }
        public String getWorkOrderTitle() { return workOrderTitle; }
        public void setWorkOrderTitle(String workOrderTitle) { this.workOrderTitle = workOrderTitle; }
        public String getAssignedTechnicianName() { return assignedTechnicianName; }
        public void setAssignedTechnicianName(String assignedTechnicianName) { this.assignedTechnicianName = assignedTechnicianName; }
        public LocalDateTime getActualStartAt() { return actualStartAt; }
        public void setActualStartAt(LocalDateTime actualStartAt) { this.actualStartAt = actualStartAt; }
        public LocalDateTime getExpectedEndAt() { return expectedEndAt; }
        public void setExpectedEndAt(LocalDateTime expectedEndAt) { this.expectedEndAt = expectedEndAt; }
    }

    public static class PreventiveScheduleOverviewDTO {
        private long dueSoonCount;
        private long overdueCount;
        private List<PreventiveScheduleItemDTO> dueSoonSchedules;
        private List<PreventiveScheduleItemDTO> overdueSchedules;

        public long getDueSoonCount() { return dueSoonCount; }
        public void setDueSoonCount(long dueSoonCount) { this.dueSoonCount = dueSoonCount; }
        public long getOverdueCount() { return overdueCount; }
        public void setOverdueCount(long overdueCount) { this.overdueCount = overdueCount; }
        public List<PreventiveScheduleItemDTO> getDueSoonSchedules() { return dueSoonSchedules; }
        public void setDueSoonSchedules(List<PreventiveScheduleItemDTO> dueSoonSchedules) { this.dueSoonSchedules = dueSoonSchedules; }
        public List<PreventiveScheduleItemDTO> getOverdueSchedules() { return overdueSchedules; }
        public void setOverdueSchedules(List<PreventiveScheduleItemDTO> overdueSchedules) { this.overdueSchedules = overdueSchedules; }
    }

    public static class PreventiveScheduleItemDTO {
        private Long scheduleId;
        private Long equipmentId;
        private String equipmentName;
        private String assetTag;
        private String departmentName;
        private String title;
        private LocalDate nextDueDate;
        private String condition;

        public Long getScheduleId() { return scheduleId; }
        public void setScheduleId(Long scheduleId) { this.scheduleId = scheduleId; }
        public Long getEquipmentId() { return equipmentId; }
        public void setEquipmentId(Long equipmentId) { this.equipmentId = equipmentId; }
        public String getEquipmentName() { return equipmentName; }
        public void setEquipmentName(String equipmentName) { this.equipmentName = equipmentName; }
        public String getAssetTag() { return assetTag; }
        public void setAssetTag(String assetTag) { this.assetTag = assetTag; }
        public String getDepartmentName() { return departmentName; }
        public void setDepartmentName(String departmentName) { this.departmentName = departmentName; }
        public String getTitle() { return title; }
        public void setTitle(String title) { this.title = title; }
        public LocalDate getNextDueDate() { return nextDueDate; }
        public void setNextDueDate(LocalDate nextDueDate) { this.nextDueDate = nextDueDate; }
        public String getCondition() { return condition; }
        public void setCondition(String condition) { this.condition = condition; }
    }

    public static class DepartmentSharingRequestSummaryDTO {
        private String requestType;
        private Long requestId;
        private Long equipmentId;
        private String equipmentName;
        private String assetTag;
        private String ownerInstitutionName;
        private String requestingInstitutionName;
        private String requestedByName;
        private String purpose;
        private String status;
        private LocalDateTime requestedAt;
        private boolean readOnly = true;

        public String getRequestType() { return requestType; }
        public void setRequestType(String requestType) { this.requestType = requestType; }
        public Long getRequestId() { return requestId; }
        public void setRequestId(Long requestId) { this.requestId = requestId; }
        public Long getEquipmentId() { return equipmentId; }
        public void setEquipmentId(Long equipmentId) { this.equipmentId = equipmentId; }
        public String getEquipmentName() { return equipmentName; }
        public void setEquipmentName(String equipmentName) { this.equipmentName = equipmentName; }
        public String getAssetTag() { return assetTag; }
        public void setAssetTag(String assetTag) { this.assetTag = assetTag; }
        public String getOwnerInstitutionName() { return ownerInstitutionName; }
        public void setOwnerInstitutionName(String ownerInstitutionName) { this.ownerInstitutionName = ownerInstitutionName; }
        public String getRequestingInstitutionName() { return requestingInstitutionName; }
        public void setRequestingInstitutionName(String requestingInstitutionName) { this.requestingInstitutionName = requestingInstitutionName; }
        public String getRequestedByName() { return requestedByName; }
        public void setRequestedByName(String requestedByName) { this.requestedByName = requestedByName; }
        public String getPurpose() { return purpose; }
        public void setPurpose(String purpose) { this.purpose = purpose; }
        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }
        public LocalDateTime getRequestedAt() { return requestedAt; }
        public void setRequestedAt(LocalDateTime requestedAt) { this.requestedAt = requestedAt; }
        public boolean isReadOnly() { return readOnly; }
        public void setReadOnly(boolean readOnly) { this.readOnly = readOnly; }
    }

    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
    public Long getInstitutionId() { return institutionId; }
    public void setInstitutionId(Long institutionId) { this.institutionId = institutionId; }
    public String getInstitutionName() { return institutionName; }
    public void setInstitutionName(String institutionName) { this.institutionName = institutionName; }
    public Long getDepartmentId() { return departmentId; }
    public void setDepartmentId(Long departmentId) { this.departmentId = departmentId; }
    public String getDepartmentName() { return departmentName; }
    public void setDepartmentName(String departmentName) { this.departmentName = departmentName; }
    public LocalDate getFromDate() { return fromDate; }
    public void setFromDate(LocalDate fromDate) { this.fromDate = fromDate; }
    public LocalDate getToDate() { return toDate; }
    public void setToDate(LocalDate toDate) { this.toDate = toDate; }
    public UtilizationTargetSummaryDTO getUtilizationAgainstTarget() { return utilizationAgainstTarget; }
    public void setUtilizationAgainstTarget(UtilizationTargetSummaryDTO utilizationAgainstTarget) { this.utilizationAgainstTarget = utilizationAgainstTarget; }
    public List<EquipmentHeatmapDTO> getUtilizationHeatmap() { return utilizationHeatmap; }
    public void setUtilizationHeatmap(List<EquipmentHeatmapDTO> utilizationHeatmap) { this.utilizationHeatmap = utilizationHeatmap; }
    public BigDecimal getBookingAdoptionPercentage() { return bookingAdoptionPercentage; }
    public void setBookingAdoptionPercentage(BigDecimal bookingAdoptionPercentage) { this.bookingAdoptionPercentage = bookingAdoptionPercentage; }
    public long getEquipmentWithBookingsCount() { return equipmentWithBookingsCount; }
    public void setEquipmentWithBookingsCount(long equipmentWithBookingsCount) { this.equipmentWithBookingsCount = equipmentWithBookingsCount; }
    public long getTotalBookableEquipmentCount() { return totalBookableEquipmentCount; }
    public void setTotalBookableEquipmentCount(long totalBookableEquipmentCount) { this.totalBookableEquipmentCount = totalBookableEquipmentCount; }
    public BigDecimal getNoShowRate() { return noShowRate; }
    public void setNoShowRate(BigDecimal noShowRate) { this.noShowRate = noShowRate; }
    public long getNoShowCount() { return noShowCount; }
    public void setNoShowCount(long noShowCount) { this.noShowCount = noShowCount; }
    public long getTotalEvaluatedBookingsCount() { return totalEvaluatedBookingsCount; }
    public void setTotalEvaluatedBookingsCount(long totalEvaluatedBookingsCount) { this.totalEvaluatedBookingsCount = totalEvaluatedBookingsCount; }
    public List<HighDemandEquipmentDTO> getHighDemandEquipment() { return highDemandEquipment; }
    public void setHighDemandEquipment(List<HighDemandEquipmentDTO> highDemandEquipment) { this.highDemandEquipment = highDemandEquipment; }
    public Map<String, Long> getOpenWorkOrdersByStatus() { return openWorkOrdersByStatus; }
    public void setOpenWorkOrdersByStatus(Map<String, Long> openWorkOrdersByStatus) { this.openWorkOrdersByStatus = openWorkOrdersByStatus; }
    public long getTotalOpenWorkOrders() { return totalOpenWorkOrders; }
    public void setTotalOpenWorkOrders(long totalOpenWorkOrders) { this.totalOpenWorkOrders = totalOpenWorkOrders; }
    public List<MaintenanceEquipmentSummaryDTO> getEquipmentUnderMaintenance() { return equipmentUnderMaintenance; }
    public void setEquipmentUnderMaintenance(List<MaintenanceEquipmentSummaryDTO> equipmentUnderMaintenance) { this.equipmentUnderMaintenance = equipmentUnderMaintenance; }
    public PreventiveScheduleOverviewDTO getPreventiveSchedules() { return preventiveSchedules; }
    public void setPreventiveSchedules(PreventiveScheduleOverviewDTO preventiveSchedules) { this.preventiveSchedules = preventiveSchedules; }
    public Map<String, Long> getCalibrationOverviewCounts() { return calibrationOverviewCounts; }
    public void setCalibrationOverviewCounts(Map<String, Long> calibrationOverviewCounts) { this.calibrationOverviewCounts = calibrationOverviewCounts; }
    public long getTotalCalibrationTrackedEquipment() { return totalCalibrationTrackedEquipment; }
    public void setTotalCalibrationTrackedEquipment(long totalCalibrationTrackedEquipment) { this.totalCalibrationTrackedEquipment = totalCalibrationTrackedEquipment; }
    public List<ResearcherDashboardDTO.DashboardBookingItemDTO> getPendingBookingApprovals() { return pendingBookingApprovals; }
    public void setPendingBookingApprovals(List<ResearcherDashboardDTO.DashboardBookingItemDTO> pendingBookingApprovals) { this.pendingBookingApprovals = pendingBookingApprovals; }
    public Long getPendingBookingApprovalCount() { return pendingBookingApprovalCount; }
    public void setPendingBookingApprovalCount(Long pendingBookingApprovalCount) { this.pendingBookingApprovalCount = pendingBookingApprovalCount; }
    public List<DepartmentSharingRequestSummaryDTO> getDepartmentSharingRequests() { return departmentSharingRequests; }
    public void setDepartmentSharingRequests(List<DepartmentSharingRequestSummaryDTO> departmentSharingRequests) { this.departmentSharingRequests = departmentSharingRequests; }
}
