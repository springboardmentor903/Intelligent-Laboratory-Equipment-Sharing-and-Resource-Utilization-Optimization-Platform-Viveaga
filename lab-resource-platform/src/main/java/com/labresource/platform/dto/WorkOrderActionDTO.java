
package com.labresource.platform.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public class WorkOrderActionDTO {

    private LocalDateTime expectedEndAt;

    @Size(max = 2000, message = "Resolution notes cannot exceed 2000 characters")
    private String resolutionNotes;

    @DecimalMin(value = "0.0", message = "Cost cannot be negative")
    private BigDecimal actualCost;

    @Size(max = 2000, message = "Notes cannot exceed 2000 characters")
    private String notes;

    // Calibration completion fields (when completing CALIBRATION work orders)
    private LocalDate calibrationDate;
    private LocalDate nextDueDate;

    @Size(max = 500, message = "Calibration results cannot exceed 500 characters")
    private String calibrationResults;

    @Size(max = 150, message = "Certificate number cannot exceed 150 characters")
    private String certificateNumber;

    @Size(max = 150, message = "Performed by cannot exceed 150 characters")
    private String performedBy;

    private Long certificateFileId;

    public LocalDateTime getExpectedEndAt() {
        return expectedEndAt;
    }

    public void setExpectedEndAt(LocalDateTime expectedEndAt) {
        this.expectedEndAt = expectedEndAt;
    }

    public String getResolutionNotes() {
        return resolutionNotes;
    }

    public void setResolutionNotes(String resolutionNotes) {
        this.resolutionNotes = resolutionNotes;
    }

    public BigDecimal getActualCost() {
        return actualCost;
    }

    public void setActualCost(BigDecimal actualCost) {
        this.actualCost = actualCost;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public LocalDate getCalibrationDate() {
        return calibrationDate;
    }

    public void setCalibrationDate(LocalDate calibrationDate) {
        this.calibrationDate = calibrationDate;
    }

    public LocalDate getNextDueDate() {
        return nextDueDate;
    }

    public void setNextDueDate(LocalDate nextDueDate) {
        this.nextDueDate = nextDueDate;
    }

    public String getCalibrationResults() {
        return calibrationResults;
    }

    public void setCalibrationResults(String calibrationResults) {
        this.calibrationResults = calibrationResults;
    }

    public String getCertificateNumber() {
        return certificateNumber;
    }

    public void setCertificateNumber(String certificateNumber) {
        this.certificateNumber = certificateNumber;
    }

    public String getPerformedBy() {
        return performedBy;
    }

    public void setPerformedBy(String performedBy) {
        this.performedBy = performedBy;
    }

    public Long getCertificateFileId() {
        return certificateFileId;
    }

    public void setCertificateFileId(Long certificateFileId) {
        this.certificateFileId = certificateFileId;
    }
}
