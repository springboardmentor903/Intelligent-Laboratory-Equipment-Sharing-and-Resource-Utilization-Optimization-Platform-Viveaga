package com.labresource.platform.dto;

import com.labresource.platform.entity.CalibrationStatus;
import java.time.LocalDate;

public class CalibrationRecordDTO {

    private Long id;
    private Long equipmentId;
    private String equipmentName;
    private String assetTag;
    private LocalDate calibrationDate;
    private LocalDate nextDueDate;
    private String performedBy;
    private String certificateNumber;
    private String certificateUrl;
    private Long certificateFileId;
    private String certificateFileName;
    private String results;
    private String notes;
    private Long workOrderId;
    private String workOrderNumber;
    private CalibrationStatus calibrationStatus;
    private Long daysUntilDue;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getEquipmentId() { return equipmentId; }
    public void setEquipmentId(Long equipmentId) { this.equipmentId = equipmentId; }

    public String getEquipmentName() { return equipmentName; }
    public void setEquipmentName(String equipmentName) { this.equipmentName = equipmentName; }

    public String getAssetTag() { return assetTag; }
    public void setAssetTag(String assetTag) { this.assetTag = assetTag; }

    public LocalDate getCalibrationDate() { return calibrationDate; }
    public void setCalibrationDate(LocalDate calibrationDate) { this.calibrationDate = calibrationDate; }

    public LocalDate getNextDueDate() { return nextDueDate; }
    public void setNextDueDate(LocalDate nextDueDate) { this.nextDueDate = nextDueDate; }

    public String getPerformedBy() { return performedBy; }
    public void setPerformedBy(String performedBy) { this.performedBy = performedBy; }

    public String getCertificateNumber() { return certificateNumber; }
    public void setCertificateNumber(String certificateNumber) { this.certificateNumber = certificateNumber; }

    public String getCertificateUrl() { return certificateUrl; }
    public void setCertificateUrl(String certificateUrl) { this.certificateUrl = certificateUrl; }

    public Long getCertificateFileId() { return certificateFileId; }
    public void setCertificateFileId(Long certificateFileId) { this.certificateFileId = certificateFileId; }

    public String getCertificateFileName() { return certificateFileName; }
    public void setCertificateFileName(String certificateFileName) { this.certificateFileName = certificateFileName; }

    public String getResults() { return results; }
    public void setResults(String results) { this.results = results; }

    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }

    public Long getWorkOrderId() { return workOrderId; }
    public void setWorkOrderId(Long workOrderId) { this.workOrderId = workOrderId; }

    public String getWorkOrderNumber() { return workOrderNumber; }
    public void setWorkOrderNumber(String workOrderNumber) { this.workOrderNumber = workOrderNumber; }

    public CalibrationStatus getCalibrationStatus() { return calibrationStatus; }
    public void setCalibrationStatus(CalibrationStatus calibrationStatus) { this.calibrationStatus = calibrationStatus; }

    public Long getDaysUntilDue() { return daysUntilDue; }
    public void setDaysUntilDue(Long daysUntilDue) { this.daysUntilDue = daysUntilDue; }
}
