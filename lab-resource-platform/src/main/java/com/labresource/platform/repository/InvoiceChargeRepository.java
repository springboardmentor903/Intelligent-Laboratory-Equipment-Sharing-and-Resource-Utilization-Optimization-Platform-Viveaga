package com.labresource.platform.repository;

import com.labresource.platform.entity.InvoiceCharge;
import com.labresource.platform.entity.Invoice;
import com.labresource.platform.entity.UsageCharge;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface InvoiceChargeRepository extends JpaRepository<InvoiceCharge, Long> {

    List<InvoiceCharge> findByInvoice(Invoice invoice);

    Optional<InvoiceCharge> findByUsageCharge(UsageCharge usageCharge);

    boolean existsByUsageCharge(UsageCharge usageCharge);

    @EntityGraph(attributePaths = {
            "usageCharge", "usageCharge.booking", "usageCharge.equipment",
            "usageCharge.department", "usageCharge.user", "usageCharge.userInstitution", "invoice"
    })
    List<InvoiceCharge> findByInvoiceId(Long invoiceId);

    // Check whether a usage charge has already been invoiced
    boolean existsByUsageChargeId(Long usageChargeId);

    // Get all invoice-charge links for an invoice
    @EntityGraph(attributePaths = {
            "usageCharge", "usageCharge.booking", "usageCharge.equipment",
            "usageCharge.department", "usageCharge.user", "usageCharge.userInstitution", "invoice"
    })
    List<InvoiceCharge> findByInvoiceIdOrderByIdAsc(Long invoiceId);

    @EntityGraph(attributePaths = {"invoice", "usageCharge"})
    List<InvoiceCharge> findByUsageCharge_IdIn(Collection<Long> usageChargeIds);

    void deleteByInvoiceId(Long invoiceId);
}