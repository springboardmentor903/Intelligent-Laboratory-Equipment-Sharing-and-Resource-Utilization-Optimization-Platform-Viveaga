package com.labresource.platform.dto;

import com.labresource.platform.entity.AgreementStatus;

import java.math.BigDecimal;
import java.time.LocalDate;

public class SharingAgreementDTO {

    private Long id;
    private Long equipmentId;
    private String equipmentName;
    private String assetTag;
    private Long ownerInstitutionId;
    private String ownerInstitutionName;
    private Long partnerInstitutionId;
    private String partnerInstitutionName;
    private LocalDate startDate;
    private LocalDate endDate;
    private BigDecimal hourlyFee;
    private AgreementStatus status;
    private Long grantId;
    private boolean grantActive;

    public SharingAgreementDTO() {
    }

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

    public String getAssetTag() {
        return assetTag;
    }

    public void setAssetTag(String assetTag) {
        this.assetTag = assetTag;
    }

    public Long getOwnerInstitutionId() {
        return ownerInstitutionId;
    }

    public void setOwnerInstitutionId(Long ownerInstitutionId) {
        this.ownerInstitutionId = ownerInstitutionId;
    }

    public String getOwnerInstitutionName() {
        return ownerInstitutionName;
    }

    public void setOwnerInstitutionName(String ownerInstitutionName) {
        this.ownerInstitutionName = ownerInstitutionName;
    }

    public Long getPartnerInstitutionId() {
        return partnerInstitutionId;
    }

    public void setPartnerInstitutionId(Long partnerInstitutionId) {
        this.partnerInstitutionId = partnerInstitutionId;
    }

    public String getPartnerInstitutionName() {
        return partnerInstitutionName;
    }

    public void setPartnerInstitutionName(String partnerInstitutionName) {
        this.partnerInstitutionName = partnerInstitutionName;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public void setStartDate(LocalDate startDate) {
        this.startDate = startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public void setEndDate(LocalDate endDate) {
        this.endDate = endDate;
    }

    public BigDecimal getHourlyFee() {
        return hourlyFee;
    }

    public void setHourlyFee(BigDecimal hourlyFee) {
        this.hourlyFee = hourlyFee;
    }

    public AgreementStatus getStatus() {
        return status;
    }

    public void setStatus(AgreementStatus status) {
        this.status = status;
    }

    public Long getGrantId() {
        return grantId;
    }

    public void setGrantId(Long grantId) {
        this.grantId = grantId;
    }

    public boolean isGrantActive() {
        return grantActive;
    }

    public void setGrantActive(boolean grantActive) {
        this.grantActive = grantActive;
    }
}
