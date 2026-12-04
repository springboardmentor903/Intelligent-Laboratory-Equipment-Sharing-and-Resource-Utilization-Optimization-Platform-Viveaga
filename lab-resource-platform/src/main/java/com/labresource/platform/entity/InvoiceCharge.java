package com.labresource.platform.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "invoice_charges",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_invoice_usage_charge",
                        columnNames = {"usage_charge_id"}
                )
        }
)
public class InvoiceCharge {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "invoice_id", nullable = false)
    private Invoice invoice;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "usage_charge_id", nullable = false, unique = true)
    private UsageCharge usageCharge;

    @Column(name = "linked_at", nullable = false)
    private LocalDateTime linkedAt = LocalDateTime.now();

    public InvoiceCharge() {}

    public Long getId() {
        return id;
    }

    public Invoice getInvoice() {
        return invoice;
    }

    public void setInvoice(Invoice invoice) {
        this.invoice = invoice;
    }

    public UsageCharge getUsageCharge() {
        return usageCharge;
    }

    public void setUsageCharge(UsageCharge usageCharge) {
        this.usageCharge = usageCharge;
    }

    public LocalDateTime getLinkedAt() {
        return linkedAt;
    }
}