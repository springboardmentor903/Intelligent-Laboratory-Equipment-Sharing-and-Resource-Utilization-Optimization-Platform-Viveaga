package com.labresource.platform.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

public class FinancialSummaryDTO {

    private String currency = "INR";
    private Long institutionId;
    private String institutionName;
    private LocalDate fromDate;
    private LocalDate toDate;

    // Issued invoices summary (no double-counting with received invoices)
    private BigDecimal totalBilled = BigDecimal.ZERO;
    private BigDecimal totalPaid = BigDecimal.ZERO;
    private BigDecimal totalPending = BigDecimal.ZERO;
    private BigDecimal totalOverdue = BigDecimal.ZERO;

    private BigDecimal issuedBilledTotal = BigDecimal.ZERO;
    private BigDecimal issuedPaidTotal = BigDecimal.ZERO;
    private BigDecimal issuedPendingTotal = BigDecimal.ZERO;
    private BigDecimal issuedOverdueTotal = BigDecimal.ZERO;
    private BigDecimal issuedDraftTotal = BigDecimal.ZERO;

    // Received external invoices summary (payable by this institution)
    private BigDecimal receivedPayableTotal = BigDecimal.ZERO;
    private BigDecimal receivedPaidTotal = BigDecimal.ZERO;
    private BigDecimal receivedPendingTotal = BigDecimal.ZERO;
    private BigDecimal receivedOverdueTotal = BigDecimal.ZERO;
    private long receivedInvoicesCount;

    // Invoice counts (issued invoices)
    private long totalInvoices;
    private long paidInvoices;
    private long pendingInvoices;
    private long overdueInvoices;
    private long draftInvoices;
    private long cancelledInvoices;

    // Pending usage charges awaiting billing & unassigned charges
    private BigDecimal pendingUsageChargesAmount = BigDecimal.ZERO;
    private BigDecimal pendingInternalChargesAmount = BigDecimal.ZERO;
    private BigDecimal pendingExternalChargesAmount = BigDecimal.ZERO;
    private BigDecimal unassignedChargesAmount = BigDecimal.ZERO;

    // Separate usage vs maintenance cost totals
    private BigDecimal totalUsageCost = BigDecimal.ZERO;
    private BigDecimal totalMaintenanceCost = BigDecimal.ZERO;

    public FinancialSummaryDTO() {
    }

    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }

    public Long getInstitutionId() { return institutionId; }
    public void setInstitutionId(Long institutionId) { this.institutionId = institutionId; }

    public String getInstitutionName() { return institutionName; }
    public void setInstitutionName(String institutionName) { this.institutionName = institutionName; }

    public LocalDate getFromDate() { return fromDate; }
    public void setFromDate(LocalDate fromDate) { this.fromDate = fromDate; }

    public LocalDate getToDate() { return toDate; }
    public void setToDate(LocalDate toDate) { this.toDate = toDate; }

    public BigDecimal getTotalBilled() { return totalBilled; }
    public void setTotalBilled(BigDecimal totalBilled) { this.totalBilled = totalBilled; }

    public BigDecimal getTotalPaid() { return totalPaid; }
    public void setTotalPaid(BigDecimal totalPaid) { this.totalPaid = totalPaid; }

    public BigDecimal getTotalPending() { return totalPending; }
    public void setTotalPending(BigDecimal totalPending) { this.totalPending = totalPending; }

    public BigDecimal getTotalOverdue() { return totalOverdue; }
    public void setTotalOverdue(BigDecimal totalOverdue) { this.totalOverdue = totalOverdue; }

    public BigDecimal getIssuedBilledTotal() { return issuedBilledTotal; }
    public void setIssuedBilledTotal(BigDecimal issuedBilledTotal) { this.issuedBilledTotal = issuedBilledTotal; }

    public BigDecimal getIssuedPaidTotal() { return issuedPaidTotal; }
    public void setIssuedPaidTotal(BigDecimal issuedPaidTotal) { this.issuedPaidTotal = issuedPaidTotal; }

    public BigDecimal getIssuedPendingTotal() { return issuedPendingTotal; }
    public void setIssuedPendingTotal(BigDecimal issuedPendingTotal) { this.issuedPendingTotal = issuedPendingTotal; }

    public BigDecimal getIssuedOverdueTotal() { return issuedOverdueTotal; }
    public void setIssuedOverdueTotal(BigDecimal issuedOverdueTotal) { this.issuedOverdueTotal = issuedOverdueTotal; }

    public BigDecimal getIssuedDraftTotal() { return issuedDraftTotal; }
    public void setIssuedDraftTotal(BigDecimal issuedDraftTotal) { this.issuedDraftTotal = issuedDraftTotal; }

    public BigDecimal getReceivedPayableTotal() { return receivedPayableTotal; }
    public void setReceivedPayableTotal(BigDecimal receivedPayableTotal) { this.receivedPayableTotal = receivedPayableTotal; }

    public BigDecimal getReceivedPaidTotal() { return receivedPaidTotal; }
    public void setReceivedPaidTotal(BigDecimal receivedPaidTotal) { this.receivedPaidTotal = receivedPaidTotal; }

    public BigDecimal getReceivedPendingTotal() { return receivedPendingTotal; }
    public void setReceivedPendingTotal(BigDecimal receivedPendingTotal) { this.receivedPendingTotal = receivedPendingTotal; }

    public BigDecimal getReceivedOverdueTotal() { return receivedOverdueTotal; }
    public void setReceivedOverdueTotal(BigDecimal receivedOverdueTotal) { this.receivedOverdueTotal = receivedOverdueTotal; }

    public long getReceivedInvoicesCount() { return receivedInvoicesCount; }
    public void setReceivedInvoicesCount(long receivedInvoicesCount) { this.receivedInvoicesCount = receivedInvoicesCount; }

    public long getTotalInvoices() { return totalInvoices; }
    public void setTotalInvoices(long totalInvoices) { this.totalInvoices = totalInvoices; }

    public long getPaidInvoices() { return paidInvoices; }
    public void setPaidInvoices(long paidInvoices) { this.paidInvoices = paidInvoices; }

    public long getPendingInvoices() { return pendingInvoices; }
    public void setPendingInvoices(long pendingInvoices) { this.pendingInvoices = pendingInvoices; }

    public long getOverdueInvoices() { return overdueInvoices; }
    public void setOverdueInvoices(long overdueInvoices) { this.overdueInvoices = overdueInvoices; }

    public long getDraftInvoices() { return draftInvoices; }
    public void setDraftInvoices(long draftInvoices) { this.draftInvoices = draftInvoices; }

    public long getCancelledInvoices() { return cancelledInvoices; }
    public void setCancelledInvoices(long cancelledInvoices) { this.cancelledInvoices = cancelledInvoices; }

    public BigDecimal getPendingUsageChargesAmount() { return pendingUsageChargesAmount; }
    public void setPendingUsageChargesAmount(BigDecimal pendingUsageChargesAmount) { this.pendingUsageChargesAmount = pendingUsageChargesAmount; }

    public BigDecimal getPendingInternalChargesAmount() { return pendingInternalChargesAmount; }
    public void setPendingInternalChargesAmount(BigDecimal pendingInternalChargesAmount) { this.pendingInternalChargesAmount = pendingInternalChargesAmount; }

    public BigDecimal getPendingExternalChargesAmount() { return pendingExternalChargesAmount; }
    public void setPendingExternalChargesAmount(BigDecimal pendingExternalChargesAmount) { this.pendingExternalChargesAmount = pendingExternalChargesAmount; }

    public BigDecimal getUnassignedChargesAmount() { return unassignedChargesAmount; }
    public void setUnassignedChargesAmount(BigDecimal unassignedChargesAmount) { this.unassignedChargesAmount = unassignedChargesAmount; }

    public BigDecimal getTotalUsageCost() { return totalUsageCost; }
    public void setTotalUsageCost(BigDecimal totalUsageCost) { this.totalUsageCost = totalUsageCost; }

    public BigDecimal getTotalMaintenanceCost() { return totalMaintenanceCost; }
    public void setTotalMaintenanceCost(BigDecimal totalMaintenanceCost) { this.totalMaintenanceCost = totalMaintenanceCost; }
}
