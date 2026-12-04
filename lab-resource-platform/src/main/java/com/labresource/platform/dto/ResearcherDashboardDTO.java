package com.labresource.platform.dto;

import com.labresource.platform.entity.EquipmentStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public class ResearcherDashboardDTO {

    private Long userId;
    private String fullName;
    private Long institutionId;
    private String institutionName;
    private Long departmentId;
    private String departmentName;

    private List<DashboardBookingItemDTO> nextBookings;
    private EquipmentAvailabilityOverviewDTO equipmentAvailabilityOverview;
    private ResearcherUsageSummaryDTO usageSummaryLast90Days;
    private Map<String, Long> waitlistCounts;
    private long waitingCount;
    private long offeredCount;
    private List<WaitlistResponseDTO> waitlistOffers;
    private long unreadNotificationCount;
    private List<NotificationResponseDTO> latestNotifications;
    private List<RecommendedEquipmentDTO> recommendedEquipment;

    public static class DashboardBookingItemDTO {
        private Long id;
        private Long equipmentId;
        private String equipmentName;
        private String assetTag;
        private String categoryName;
        private String departmentName;
        private Long userId;
        private String userName;
        private LocalDateTime startTime;
        private LocalDateTime endTime;
        private String purpose;
        private String status;
        private String displayStatus;
        private String usageMode;
        private String recurringSeriesId;

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public Long getEquipmentId() { return equipmentId; }
        public void setEquipmentId(Long equipmentId) { this.equipmentId = equipmentId; }
        public String getEquipmentName() { return equipmentName; }
        public void setEquipmentName(String equipmentName) { this.equipmentName = equipmentName; }
        public String getAssetTag() { return assetTag; }
        public void setAssetTag(String assetTag) { this.assetTag = assetTag; }
        public String getCategoryName() { return categoryName; }
        public void setCategoryName(String categoryName) { this.categoryName = categoryName; }
        public String getDepartmentName() { return departmentName; }
        public void setDepartmentName(String departmentName) { this.departmentName = departmentName; }
        public Long getUserId() { return userId; }
        public void setUserId(Long userId) { this.userId = userId; }
        public String getUserName() { return userName; }
        public void setUserName(String userName) { this.userName = userName; }
        public LocalDateTime getStartTime() { return startTime; }
        public void setStartTime(LocalDateTime startTime) { this.startTime = startTime; }
        public LocalDateTime getEndTime() { return endTime; }
        public void setEndTime(LocalDateTime endTime) { this.endTime = endTime; }
        public String getPurpose() { return purpose; }
        public void setPurpose(String purpose) { this.purpose = purpose; }
        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }
        public String getDisplayStatus() { return displayStatus; }
        public void setDisplayStatus(String displayStatus) { this.displayStatus = displayStatus; }
        public String getUsageMode() { return usageMode; }
        public void setUsageMode(String usageMode) { this.usageMode = usageMode; }
        public String getRecurringSeriesId() { return recurringSeriesId; }
        public void setRecurringSeriesId(String recurringSeriesId) { this.recurringSeriesId = recurringSeriesId; }
    }

    public static class EquipmentAvailabilityOverviewDTO {
        private long totalEquipment;
        private long availableCount;
        private long bookedCount;
        private long underMaintenanceCount;
        private Map<String, Long> byStatus;

        public long getTotalEquipment() { return totalEquipment; }
        public void setTotalEquipment(long totalEquipment) { this.totalEquipment = totalEquipment; }
        public long getAvailableCount() { return availableCount; }
        public void setAvailableCount(long availableCount) { this.availableCount = availableCount; }
        public long getBookedCount() { return bookedCount; }
        public void setBookedCount(long bookedCount) { this.bookedCount = bookedCount; }
        public long getUnderMaintenanceCount() { return underMaintenanceCount; }
        public void setUnderMaintenanceCount(long underMaintenanceCount) { this.underMaintenanceCount = underMaintenanceCount; }
        public Map<String, Long> getByStatus() { return byStatus; }
        public void setByStatus(Map<String, Long> byStatus) { this.byStatus = byStatus; }
    }

    public static class ResearcherUsageSummaryDTO {
        private LocalDate periodStart;
        private LocalDate periodEnd;
        private long totalBookings;
        private Map<String, Long> bookingsByStatus;
        private BigDecimal actualHours;
        private long noShowCount;
        private BigDecimal usageCost;
        private String currency;

        public LocalDate getPeriodStart() { return periodStart; }
        public void setPeriodStart(LocalDate periodStart) { this.periodStart = periodStart; }
        public LocalDate getPeriodEnd() { return periodEnd; }
        public void setPeriodEnd(LocalDate periodEnd) { this.periodEnd = periodEnd; }
        public long getTotalBookings() { return totalBookings; }
        public void setTotalBookings(long totalBookings) { this.totalBookings = totalBookings; }
        public Map<String, Long> getBookingsByStatus() { return bookingsByStatus; }
        public void setBookingsByStatus(Map<String, Long> bookingsByStatus) { this.bookingsByStatus = bookingsByStatus; }
        public BigDecimal getActualHours() { return actualHours; }
        public void setActualHours(BigDecimal actualHours) { this.actualHours = actualHours; }
        public long getNoShowCount() { return noShowCount; }
        public void setNoShowCount(long noShowCount) { this.noShowCount = noShowCount; }
        public BigDecimal getUsageCost() { return usageCost; }
        public void setUsageCost(BigDecimal usageCost) { this.usageCost = usageCost; }
        public String getCurrency() { return currency; }
        public void setCurrency(String currency) { this.currency = currency; }
    }

    public static class RecommendedEquipmentDTO {
        private Long equipmentId;
        private String equipmentName;
        private String assetTag;
        private String model;
        private String manufacturer;
        private Long categoryId;
        private String categoryName;
        private Long departmentId;
        private String departmentName;
        private EquipmentStatus status;
        private BigDecimal hourlyCost;
        private boolean externalShared;
        private BigDecimal utilizationPercentage;
        private BigDecimal actualUsageHours;
        private BigDecimal availableHours;
        private BigDecimal idleHours;
        private long userCategoryBookingCount;
        private long institutionBookingCountLast90Days;
        private String reasonCode;
        private String reason;

        public Long getEquipmentId() { return equipmentId; }
        public void setEquipmentId(Long equipmentId) { this.equipmentId = equipmentId; }
        public String getEquipmentName() { return equipmentName; }
        public void setEquipmentName(String equipmentName) { this.equipmentName = equipmentName; }
        public String getAssetTag() { return assetTag; }
        public void setAssetTag(String assetTag) { this.assetTag = assetTag; }
        public String getModel() { return model; }
        public void setModel(String model) { this.model = model; }
        public String getManufacturer() { return manufacturer; }
        public void setManufacturer(String manufacturer) { this.manufacturer = manufacturer; }
        public Long getCategoryId() { return categoryId; }
        public void setCategoryId(Long categoryId) { this.categoryId = categoryId; }
        public String getCategoryName() { return categoryName; }
        public void setCategoryName(String categoryName) { this.categoryName = categoryName; }
        public Long getDepartmentId() { return departmentId; }
        public void setDepartmentId(Long departmentId) { this.departmentId = departmentId; }
        public String getDepartmentName() { return departmentName; }
        public void setDepartmentName(String departmentName) { this.departmentName = departmentName; }
        public EquipmentStatus getStatus() { return status; }
        public void setStatus(EquipmentStatus status) { this.status = status; }
        public BigDecimal getHourlyCost() { return hourlyCost; }
        public void setHourlyCost(BigDecimal hourlyCost) { this.hourlyCost = hourlyCost; }
        public boolean isExternalShared() { return externalShared; }
        public void setExternalShared(boolean externalShared) { this.externalShared = externalShared; }
        public BigDecimal getUtilizationPercentage() { return utilizationPercentage; }
        public void setUtilizationPercentage(BigDecimal utilizationPercentage) { this.utilizationPercentage = utilizationPercentage; }
        public BigDecimal getActualUsageHours() { return actualUsageHours; }
        public void setActualUsageHours(BigDecimal actualUsageHours) { this.actualUsageHours = actualUsageHours; }
        public BigDecimal getAvailableHours() { return availableHours; }
        public void setAvailableHours(BigDecimal availableHours) { this.availableHours = availableHours; }
        public BigDecimal getIdleHours() { return idleHours; }
        public void setIdleHours(BigDecimal idleHours) { this.idleHours = idleHours; }
        public long getUserCategoryBookingCount() { return userCategoryBookingCount; }
        public void setUserCategoryBookingCount(long userCategoryBookingCount) { this.userCategoryBookingCount = userCategoryBookingCount; }
        public long getInstitutionBookingCountLast90Days() { return institutionBookingCountLast90Days; }
        public void setInstitutionBookingCountLast90Days(long institutionBookingCountLast90Days) { this.institutionBookingCountLast90Days = institutionBookingCountLast90Days; }
        public String getReasonCode() { return reasonCode; }
        public void setReasonCode(String reasonCode) { this.reasonCode = reasonCode; }
        public String getReason() { return reason; }
        public void setReason(String reason) { this.reason = reason; }
    }

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public Long getInstitutionId() { return institutionId; }
    public void setInstitutionId(Long institutionId) { this.institutionId = institutionId; }
    public String getInstitutionName() { return institutionName; }
    public void setInstitutionName(String institutionName) { this.institutionName = institutionName; }
    public Long getDepartmentId() { return departmentId; }
    public void setDepartmentId(Long departmentId) { this.departmentId = departmentId; }
    public String getDepartmentName() { return departmentName; }
    public void setDepartmentName(String departmentName) { this.departmentName = departmentName; }
    public List<DashboardBookingItemDTO> getNextBookings() { return nextBookings; }
    public void setNextBookings(List<DashboardBookingItemDTO> nextBookings) { this.nextBookings = nextBookings; }
    public EquipmentAvailabilityOverviewDTO getEquipmentAvailabilityOverview() { return equipmentAvailabilityOverview; }
    public void setEquipmentAvailabilityOverview(EquipmentAvailabilityOverviewDTO equipmentAvailabilityOverview) { this.equipmentAvailabilityOverview = equipmentAvailabilityOverview; }
    public ResearcherUsageSummaryDTO getUsageSummaryLast90Days() { return usageSummaryLast90Days; }
    public void setUsageSummaryLast90Days(ResearcherUsageSummaryDTO usageSummaryLast90Days) { this.usageSummaryLast90Days = usageSummaryLast90Days; }
    public Map<String, Long> getWaitlistCounts() { return waitlistCounts; }
    public void setWaitlistCounts(Map<String, Long> waitlistCounts) { this.waitlistCounts = waitlistCounts; }
    public long getWaitingCount() { return waitingCount; }
    public void setWaitingCount(long waitingCount) { this.waitingCount = waitingCount; }
    public long getOfferedCount() { return offeredCount; }
    public void setOfferedCount(long offeredCount) { this.offeredCount = offeredCount; }
    public List<WaitlistResponseDTO> getWaitlistOffers() { return waitlistOffers; }
    public void setWaitlistOffers(List<WaitlistResponseDTO> waitlistOffers) { this.waitlistOffers = waitlistOffers; }
    public long getUnreadNotificationCount() { return unreadNotificationCount; }
    public void setUnreadNotificationCount(long unreadNotificationCount) { this.unreadNotificationCount = unreadNotificationCount; }
    public List<NotificationResponseDTO> getLatestNotifications() { return latestNotifications; }
    public void setLatestNotifications(List<NotificationResponseDTO> latestNotifications) { this.latestNotifications = latestNotifications; }
    public List<RecommendedEquipmentDTO> getRecommendedEquipment() { return recommendedEquipment; }
    public void setRecommendedEquipment(List<RecommendedEquipmentDTO> recommendedEquipment) { this.recommendedEquipment = recommendedEquipment; }
}
