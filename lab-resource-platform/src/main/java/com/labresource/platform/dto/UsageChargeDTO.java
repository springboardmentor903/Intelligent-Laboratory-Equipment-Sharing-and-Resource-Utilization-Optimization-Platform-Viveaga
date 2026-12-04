
package com.labresource.platform.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public class UsageChargeDTO {

    private Long id;
    private Long bookingId;
    private Long usageLogId;
    private Long sharingAgreementId;

    private Long equipmentId;
    private String equipmentName;
    private String assetTag;

    private Long userId;
    private String userName;

    private Long institutionId;
    private String institutionName;
    private Long userInstitutionId;
    private String userInstitutionName;

    private Long departmentId;
    private String departmentName;

    private String chargeType;
    private String chargeStatus;

    private Long actualUsageMinutes;
    private Double usageHours;

    private BigDecimal hourlyRate;
    private BigDecimal amount;
    private String currency;

    private LocalDate chargeDate;
    private String chargePeriod;
    private Long invoiceId;
    private String invoiceNumber;

    private LocalDateTime createdAt;

    public UsageChargeDTO() {
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getBookingId() {
        return bookingId;
    }

    public void setBookingId(Long bookingId) {
        this.bookingId = bookingId;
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

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getUserName() {
        return userName;
    }

    public void setUserName(String userName) {
        this.userName = userName;
    }

    public Long getInstitutionId() {
        return institutionId;
    }

    public void setInstitutionId(Long institutionId) {
        this.institutionId = institutionId;
    }

    public String getInstitutionName() {
        return institutionName;
    }

    public void setInstitutionName(String institutionName) {
        this.institutionName = institutionName;
    }

    public Long getDepartmentId() {
        return departmentId;
    }

    public void setDepartmentId(Long departmentId) {
        this.departmentId = departmentId;
    }

    public String getDepartmentName() {
        return departmentName;
    }

    public void setDepartmentName(String departmentName) {
        this.departmentName = departmentName;
    }

    public String getChargeType() {
        return chargeType;
    }

    public void setChargeType(String chargeType) {
        this.chargeType = chargeType;
    }

    public String getChargeStatus() {
        return chargeStatus;
    }

    public void setChargeStatus(String chargeStatus) {
        this.chargeStatus = chargeStatus;
    }

    public Long getActualUsageMinutes() {
        return actualUsageMinutes;
    }

    public void setActualUsageMinutes(Long actualUsageMinutes) {
        this.actualUsageMinutes = actualUsageMinutes;
    }

    public Double getUsageHours() {
        return usageHours;
    }

    public void setUsageHours(Double usageHours) {
        this.usageHours = usageHours;
    }

    public BigDecimal getHourlyRate() {
        return hourlyRate;
    }

    public void setHourlyRate(BigDecimal hourlyRate) {
        this.hourlyRate = hourlyRate;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(String currency) {
        this.currency = currency;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public Long getUsageLogId() { return usageLogId; }
    public void setUsageLogId(Long usageLogId) { this.usageLogId = usageLogId; }

    public Long getSharingAgreementId() { return sharingAgreementId; }
    public void setSharingAgreementId(Long sharingAgreementId) { this.sharingAgreementId = sharingAgreementId; }

    public String getAssetTag() { return assetTag; }
    public void setAssetTag(String assetTag) { this.assetTag = assetTag; }

    public Long getUserInstitutionId() { return userInstitutionId; }
    public void setUserInstitutionId(Long userInstitutionId) { this.userInstitutionId = userInstitutionId; }

    public String getUserInstitutionName() { return userInstitutionName; }
    public void setUserInstitutionName(String userInstitutionName) { this.userInstitutionName = userInstitutionName; }

    public LocalDate getChargeDate() { return chargeDate; }
    public void setChargeDate(LocalDate chargeDate) { this.chargeDate = chargeDate; }

    public String getChargePeriod() { return chargePeriod; }
    public void setChargePeriod(String chargePeriod) { this.chargePeriod = chargePeriod; }

    public Long getInvoiceId() { return invoiceId; }
    public void setInvoiceId(Long invoiceId) { this.invoiceId = invoiceId; }

    public String getInvoiceNumber() { return invoiceNumber; }
    public void setInvoiceNumber(String invoiceNumber) { this.invoiceNumber = invoiceNumber; }
}
