package com.labresource.platform.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public class InvoicePreviewDTO {

    private String invoiceType;
    private Long issuerInstitutionId;
    private String issuerInstitutionName;
    private Long receiverInstitutionId;
    private String receiverInstitutionName;
    private Long departmentId;
    private String departmentName;
    private LocalDate periodStart;
    private LocalDate periodEnd;
    private LocalDate defaultDueDate;
    private BigDecimal taxRate;
    private int eligibleChargeCount;
    private BigDecimal subtotal;
    private BigDecimal estimatedTax;
    private BigDecimal estimatedTotal;
    private String currency;
    private List<InvoiceChargeDTO> charges;

    public InvoicePreviewDTO() {}

    public String getInvoiceType() { return invoiceType; }
    public void setInvoiceType(String invoiceType) { this.invoiceType = invoiceType; }

    public Long getIssuerInstitutionId() { return issuerInstitutionId; }
    public void setIssuerInstitutionId(Long issuerInstitutionId) { this.issuerInstitutionId = issuerInstitutionId; }

    public String getIssuerInstitutionName() { return issuerInstitutionName; }
    public void setIssuerInstitutionName(String issuerInstitutionName) { this.issuerInstitutionName = issuerInstitutionName; }

    public Long getReceiverInstitutionId() { return receiverInstitutionId; }
    public void setReceiverInstitutionId(Long receiverInstitutionId) { this.receiverInstitutionId = receiverInstitutionId; }

    public String getReceiverInstitutionName() { return receiverInstitutionName; }
    public void setReceiverInstitutionName(String receiverInstitutionName) { this.receiverInstitutionName = receiverInstitutionName; }

    public Long getDepartmentId() { return departmentId; }
    public void setDepartmentId(Long departmentId) { this.departmentId = departmentId; }

    public String getDepartmentName() { return departmentName; }
    public void setDepartmentName(String departmentName) { this.departmentName = departmentName; }

    public LocalDate getPeriodStart() { return periodStart; }
    public void setPeriodStart(LocalDate periodStart) { this.periodStart = periodStart; }

    public LocalDate getPeriodEnd() { return periodEnd; }
    public void setPeriodEnd(LocalDate periodEnd) { this.periodEnd = periodEnd; }

    public LocalDate getDefaultDueDate() { return defaultDueDate; }
    public void setDefaultDueDate(LocalDate defaultDueDate) { this.defaultDueDate = defaultDueDate; }

    public BigDecimal getTaxRate() { return taxRate; }
    public void setTaxRate(BigDecimal taxRate) { this.taxRate = taxRate; }

    public int getEligibleChargeCount() { return eligibleChargeCount; }
    public void setEligibleChargeCount(int eligibleChargeCount) { this.eligibleChargeCount = eligibleChargeCount; }

    public BigDecimal getSubtotal() { return subtotal; }
    public void setSubtotal(BigDecimal subtotal) { this.subtotal = subtotal; }

    public BigDecimal getEstimatedTax() { return estimatedTax; }
    public void setEstimatedTax(BigDecimal estimatedTax) { this.estimatedTax = estimatedTax; }

    public BigDecimal getEstimatedTotal() { return estimatedTotal; }
    public void setEstimatedTotal(BigDecimal estimatedTotal) { this.estimatedTotal = estimatedTotal; }

    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }

    public List<InvoiceChargeDTO> getCharges() { return charges; }
    public void setCharges(List<InvoiceChargeDTO> charges) { this.charges = charges; }
}
