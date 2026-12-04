package com.labresource.platform.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public class InvoiceDTO {

    private Long id;
    private String invoiceNumber;
    private String invoiceType;
    private String invoiceStatus;

    private Long issuerInstitutionId;
    private String issuerInstitutionName;
    private Long receiverInstitutionId;
    private String receiverInstitutionName;
    private Long departmentId;
    private String departmentName;

    private LocalDate periodStart;
    private LocalDate periodEnd;

    private BigDecimal subtotal;
    private BigDecimal taxRate;
    private BigDecimal tax;
    private BigDecimal total;
    private String currency;

    private LocalDate dueDate;
    private LocalDateTime createdAt;
    private LocalDateTime issuedAt;
    private LocalDateTime paidAt;
    private LocalDateTime cancelledAt;

    private boolean overdue;
    private int chargeCount;
    private List<InvoiceChargeDTO> charges;

    public InvoiceDTO() {}

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getInvoiceNumber() { return invoiceNumber; }
    public void setInvoiceNumber(String invoiceNumber) { this.invoiceNumber = invoiceNumber; }

    public String getInvoiceType() { return invoiceType; }
    public void setInvoiceType(String invoiceType) { this.invoiceType = invoiceType; }

    public String getInvoiceStatus() { return invoiceStatus; }
    public void setInvoiceStatus(String invoiceStatus) { this.invoiceStatus = invoiceStatus; }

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

    public BigDecimal getSubtotal() { return subtotal; }
    public void setSubtotal(BigDecimal subtotal) { this.subtotal = subtotal; }

    public BigDecimal getTaxRate() { return taxRate; }
    public void setTaxRate(BigDecimal taxRate) { this.taxRate = taxRate; }

    public BigDecimal getTax() { return tax; }
    public void setTax(BigDecimal tax) { this.tax = tax; }

    public BigDecimal getTotal() { return total; }
    public void setTotal(BigDecimal total) { this.total = total; }

    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }

    public LocalDate getDueDate() { return dueDate; }
    public void setDueDate(LocalDate dueDate) { this.dueDate = dueDate; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getIssuedAt() { return issuedAt; }
    public void setIssuedAt(LocalDateTime issuedAt) { this.issuedAt = issuedAt; }

    public LocalDateTime getPaidAt() { return paidAt; }
    public void setPaidAt(LocalDateTime paidAt) { this.paidAt = paidAt; }

    public LocalDateTime getCancelledAt() { return cancelledAt; }
    public void setCancelledAt(LocalDateTime cancelledAt) { this.cancelledAt = cancelledAt; }

    public boolean isOverdue() { return overdue; }
    public void setOverdue(boolean overdue) { this.overdue = overdue; }

    public int getChargeCount() { return chargeCount; }
    public void setChargeCount(int chargeCount) { this.chargeCount = chargeCount; }

    public List<InvoiceChargeDTO> getCharges() { return charges; }
    public void setCharges(List<InvoiceChargeDTO> charges) { this.charges = charges; }
}
