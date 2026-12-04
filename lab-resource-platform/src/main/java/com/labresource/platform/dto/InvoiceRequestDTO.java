package com.labresource.platform.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public class InvoiceRequestDTO {

    private String invoiceType;

    private Long issuerInstitutionId;
    private Long receiverInstitutionId;
    private Long departmentId;

    private LocalDate periodStart;
    private LocalDate periodEnd;
    private LocalDate dueDate;

    private BigDecimal taxRate;

    public InvoiceRequestDTO() {
    }

    public String getInvoiceType() {
        return invoiceType;
    }

    public void setInvoiceType(String invoiceType) {
        this.invoiceType = invoiceType;
    }

    public Long getIssuerInstitutionId() {
        return issuerInstitutionId;
    }

    public void setIssuerInstitutionId(Long issuerInstitutionId) {
        this.issuerInstitutionId = issuerInstitutionId;
    }

    public Long getReceiverInstitutionId() {
        return receiverInstitutionId;
    }

    public void setReceiverInstitutionId(Long receiverInstitutionId) {
        this.receiverInstitutionId = receiverInstitutionId;
    }

    public Long getDepartmentId() {
        return departmentId;
    }

    public void setDepartmentId(Long departmentId) {
        this.departmentId = departmentId;
    }

    public LocalDate getPeriodStart() {
        return periodStart;
    }

    public void setPeriodStart(LocalDate periodStart) {
        this.periodStart = periodStart;
    }

    public LocalDate getPeriodEnd() {
        return periodEnd;
    }

    public void setPeriodEnd(LocalDate periodEnd) {
        this.periodEnd = periodEnd;
    }

    public LocalDate getDueDate() {
        return dueDate;
    }

    public void setDueDate(LocalDate dueDate) {
        this.dueDate = dueDate;
    }

    public BigDecimal getTaxRate() {
        return taxRate;
    }

    public void setTaxRate(BigDecimal taxRate) {
        this.taxRate = taxRate;
    }
}