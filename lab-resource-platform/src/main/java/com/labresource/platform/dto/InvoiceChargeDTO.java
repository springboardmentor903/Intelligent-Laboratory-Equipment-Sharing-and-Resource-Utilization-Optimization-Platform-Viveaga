package com.labresource.platform.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public class InvoiceChargeDTO {

    private Long chargeId;
    private Long bookingId;
    private String equipmentName;
    private String assetTag;
    private String chargeType;
    private Long usageMinutes;
    private BigDecimal usageHours;
    private BigDecimal hourlyRate;
    private BigDecimal amount;
    private String departmentName;
    private String userName;
    private String userInstitutionName;
    private LocalDate chargeDate;
    private String chargeStatus;
    private LocalDateTime createdAt;

    public InvoiceChargeDTO() {}

    public InvoiceChargeDTO(
            Long chargeId,
            Long bookingId,
            String equipmentName,
            String assetTag,
            String chargeType,
            Long usageMinutes,
            BigDecimal hourlyRate,
            BigDecimal amount,
            String departmentName,
            String chargeStatus,
            LocalDateTime createdAt) {

        this.chargeId = chargeId;
        this.bookingId = bookingId;
        this.equipmentName = equipmentName;
        this.assetTag = assetTag;
        this.chargeType = chargeType;
        this.usageMinutes = usageMinutes;
        this.hourlyRate = hourlyRate;
        this.amount = amount;
        this.departmentName = departmentName;
        this.chargeStatus = chargeStatus;
        this.createdAt = createdAt;
    }

    public Long getChargeId() { return chargeId; }
    public void setChargeId(Long chargeId) { this.chargeId = chargeId; }

    public Long getBookingId() { return bookingId; }
    public void setBookingId(Long bookingId) { this.bookingId = bookingId; }

    public String getEquipmentName() { return equipmentName; }
    public void setEquipmentName(String equipmentName) { this.equipmentName = equipmentName; }

    public String getAssetTag() { return assetTag; }
    public void setAssetTag(String assetTag) { this.assetTag = assetTag; }

    public String getChargeType() { return chargeType; }
    public void setChargeType(String chargeType) { this.chargeType = chargeType; }

    public Long getUsageMinutes() { return usageMinutes; }
    public void setUsageMinutes(Long usageMinutes) { this.usageMinutes = usageMinutes; }

    public BigDecimal getUsageHours() { return usageHours; }
    public void setUsageHours(BigDecimal usageHours) { this.usageHours = usageHours; }

    public BigDecimal getHourlyRate() { return hourlyRate; }
    public void setHourlyRate(BigDecimal hourlyRate) { this.hourlyRate = hourlyRate; }

    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }

    public String getDepartmentName() { return departmentName; }
    public void setDepartmentName(String departmentName) { this.departmentName = departmentName; }

    public String getUserName() { return userName; }
    public void setUserName(String userName) { this.userName = userName; }

    public String getUserInstitutionName() { return userInstitutionName; }
    public void setUserInstitutionName(String userInstitutionName) { this.userInstitutionName = userInstitutionName; }

    public LocalDate getChargeDate() { return chargeDate; }
    public void setChargeDate(LocalDate chargeDate) { this.chargeDate = chargeDate; }

    public String getChargeStatus() { return chargeStatus; }
    public void setChargeStatus(String chargeStatus) { this.chargeStatus = chargeStatus; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
