package com.labresource.platform.dto;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

public class UsageChargeSummaryDTO {

    private long totalRecords;
    private long totalUsageMinutes;
    private BigDecimal totalUsageHours = BigDecimal.ZERO;
    private BigDecimal totalAmount = BigDecimal.ZERO;
    private BigDecimal pendingAmount = BigDecimal.ZERO;
    private BigDecimal invoicedAmount = BigDecimal.ZERO;
    private BigDecimal paidAmount = BigDecimal.ZERO;
    private BigDecimal cancelledAmount = BigDecimal.ZERO;
    private String currency = "INR";
    private Map<String, ChargeTypeBreakdown> byChargeType = new LinkedHashMap<>();

    public long getTotalRecords() { return totalRecords; }
    public void setTotalRecords(long totalRecords) { this.totalRecords = totalRecords; }

    public long getTotalUsageMinutes() { return totalUsageMinutes; }
    public void setTotalUsageMinutes(long totalUsageMinutes) { this.totalUsageMinutes = totalUsageMinutes; }

    public BigDecimal getTotalUsageHours() { return totalUsageHours; }
    public void setTotalUsageHours(BigDecimal totalUsageHours) { this.totalUsageHours = totalUsageHours; }

    public BigDecimal getTotalAmount() { return totalAmount; }
    public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }

    public BigDecimal getPendingAmount() { return pendingAmount; }
    public void setPendingAmount(BigDecimal pendingAmount) { this.pendingAmount = pendingAmount; }

    public BigDecimal getInvoicedAmount() { return invoicedAmount; }
    public void setInvoicedAmount(BigDecimal invoicedAmount) { this.invoicedAmount = invoicedAmount; }

    public BigDecimal getPaidAmount() { return paidAmount; }
    public void setPaidAmount(BigDecimal paidAmount) { this.paidAmount = paidAmount; }

    public BigDecimal getCancelledAmount() { return cancelledAmount; }
    public void setCancelledAmount(BigDecimal cancelledAmount) { this.cancelledAmount = cancelledAmount; }

    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }

    public Map<String, ChargeTypeBreakdown> getByChargeType() { return byChargeType; }
    public void setByChargeType(Map<String, ChargeTypeBreakdown> byChargeType) { this.byChargeType = byChargeType; }

    public static class ChargeTypeBreakdown {
        private long count;
        private long totalMinutes;
        private BigDecimal totalHours = BigDecimal.ZERO;
        private BigDecimal totalAmount = BigDecimal.ZERO;

        public ChargeTypeBreakdown() {}

        public ChargeTypeBreakdown(long count, long totalMinutes, BigDecimal totalHours, BigDecimal totalAmount) {
            this.count = count;
            this.totalMinutes = totalMinutes;
            this.totalHours = totalHours;
            this.totalAmount = totalAmount;
        }

        public long getCount() { return count; }
        public void setCount(long count) { this.count = count; }

        public long getTotalMinutes() { return totalMinutes; }
        public void setTotalMinutes(long totalMinutes) { this.totalMinutes = totalMinutes; }

        public BigDecimal getTotalHours() { return totalHours; }
        public void setTotalHours(BigDecimal totalHours) { this.totalHours = totalHours; }

        public BigDecimal getTotalAmount() { return totalAmount; }
        public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }
    }
}
