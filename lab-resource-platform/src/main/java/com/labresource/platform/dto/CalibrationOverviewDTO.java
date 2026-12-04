package com.labresource.platform.dto;

import com.labresource.platform.entity.CalibrationStatus;
import java.time.LocalDate;

public class CalibrationOverviewDTO {

    private Long equipmentId;
    private String equipmentName;
    private String assetTag;
    private String model;
    private String manufacturer;
    private String equipmentStatus;

    private Long departmentId;
    private String departmentName;

    private Long latestRecordId;
    private LocalDate latestCalibrationDate;
    private LocalDate nextDueDate;
    private Long daysUntilDue;
    private CalibrationStatus calibrationStatus;
    private String latestCertificateNumber;
    private String latestPerformedBy;
    private String latestResults;
    private Long certificateFileId;
    private String certificateFileName;

    private Long activeWorkOrderId;
    private String activeWorkOrderNumber;
    private String activeWorkOrderStatus;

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

    public String getEquipmentStatus() { return equipmentStatus; }
    public void setEquipmentStatus(String equipmentStatus) { this.equipmentStatus = equipmentStatus; }

    public Long getDepartmentId() { return departmentId; }
    public void setDepartmentId(Long departmentId) { this.departmentId = departmentId; }

    public String getDepartmentName() { return departmentName; }
    public void setDepartmentName(String departmentName) { this.departmentName = departmentName; }

    public Long getLatestRecordId() { return latestRecordId; }
    public void setLatestRecordId(Long latestRecordId) { this.latestRecordId = latestRecordId; }

    public LocalDate getLatestCalibrationDate() { return latestCalibrationDate; }
    public void setLatestCalibrationDate(LocalDate latestCalibrationDate) { this.latestCalibrationDate = latestCalibrationDate; }

    public LocalDate getNextDueDate() { return nextDueDate; }
    public void setNextDueDate(LocalDate nextDueDate) { this.nextDueDate = nextDueDate; }

    public Long getDaysUntilDue() { return daysUntilDue; }
    public void setDaysUntilDue(Long daysUntilDue) { this.daysUntilDue = daysUntilDue; }

    public CalibrationStatus getCalibrationStatus() { return calibrationStatus; }
    public void setCalibrationStatus(CalibrationStatus calibrationStatus) { this.calibrationStatus = calibrationStatus; }

    public String getLatestCertificateNumber() { return latestCertificateNumber; }
    public void setLatestCertificateNumber(String latestCertificateNumber) { this.latestCertificateNumber = latestCertificateNumber; }

    public String getLatestPerformedBy() { return latestPerformedBy; }
    public void setLatestPerformedBy(String latestPerformedBy) { this.latestPerformedBy = latestPerformedBy; }

    public String getLatestResults() { return latestResults; }
    public void setLatestResults(String latestResults) { this.latestResults = latestResults; }

    public Long getCertificateFileId() { return certificateFileId; }
    public void setCertificateFileId(Long certificateFileId) { this.certificateFileId = certificateFileId; }

    public String getCertificateFileName() { return certificateFileName; }
    public void setCertificateFileName(String certificateFileName) { this.certificateFileName = certificateFileName; }

    public Long getActiveWorkOrderId() { return activeWorkOrderId; }
    public void setActiveWorkOrderId(Long activeWorkOrderId) { this.activeWorkOrderId = activeWorkOrderId; }

    public String getActiveWorkOrderNumber() { return activeWorkOrderNumber; }
    public void setActiveWorkOrderNumber(String activeWorkOrderNumber) { this.activeWorkOrderNumber = activeWorkOrderNumber; }

    public String getActiveWorkOrderStatus() { return activeWorkOrderStatus; }
    public void setActiveWorkOrderStatus(String activeWorkOrderStatus) { this.activeWorkOrderStatus = activeWorkOrderStatus; }
}
