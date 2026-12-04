package com.labresource.platform.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public class CalibrationCreateDTO {

    @NotNull(message = "Calibration date is required")
    private LocalDate calibrationDate;

    @NotNull(message = "Next due date is required")
    private LocalDate nextDueDate;

    @NotBlank(message = "Certificate number is required")
    @Size(max = 150)
    private String certificateNumber;

    @Size(max = 150)
    private String performedBy;

    @NotBlank(message = "Calibration results are required")
    @Size(max = 500)
    private String results;

    @Size(max = 2000)
    private String notes;

    private Long certificateFileId;

    @Size(max = 1000)
    private String certificateUrl;

    public LocalDate getCalibrationDate() { return calibrationDate; }
    public void setCalibrationDate(LocalDate calibrationDate) { this.calibrationDate = calibrationDate; }

    public LocalDate getNextDueDate() { return nextDueDate; }
    public void setNextDueDate(LocalDate nextDueDate) { this.nextDueDate = nextDueDate; }

    public String getCertificateNumber() { return certificateNumber; }
    public void setCertificateNumber(String certificateNumber) { this.certificateNumber = certificateNumber; }

    public String getPerformedBy() { return performedBy; }
    public void setPerformedBy(String performedBy) { this.performedBy = performedBy; }

    public String getResults() { return results; }
    public void setResults(String results) { this.results = results; }

    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }

    public Long getCertificateFileId() { return certificateFileId; }
    public void setCertificateFileId(Long certificateFileId) { this.certificateFileId = certificateFileId; }

    public String getCertificateUrl() { return certificateUrl; }
    public void setCertificateUrl(String certificateUrl) { this.certificateUrl = certificateUrl; }
}
