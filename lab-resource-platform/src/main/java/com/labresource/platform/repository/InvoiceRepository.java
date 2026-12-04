package com.labresource.platform.repository;

import com.labresource.platform.entity.Invoice;
import com.labresource.platform.entity.InvoiceStatus;
import com.labresource.platform.entity.InvoiceType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface InvoiceRepository extends
        JpaRepository<Invoice, Long>,
        JpaSpecificationExecutor<Invoice> {

    Optional<Invoice> findByInvoiceNumber(String invoiceNumber);

    List<Invoice> findByInvoiceStatus(InvoiceStatus invoiceStatus);

    boolean existsByInvoiceNumber(String invoiceNumber);

    @EntityGraph(attributePaths = {"issuerInstitution", "receiverInstitution", "department"})
    Optional<Invoice> findWithRelationsById(Long id);

    @Override
    @EntityGraph(attributePaths = {"issuerInstitution", "receiverInstitution", "department"})
    Page<Invoice> findAll(Specification<Invoice> spec, Pageable pageable);

    @Override
    @EntityGraph(attributePaths = {"issuerInstitution", "receiverInstitution", "department"})
    List<Invoice> findAll(Specification<Invoice> spec);

    @Query("SELECT i.invoiceNumber FROM Invoice i WHERE i.invoiceNumber LIKE :prefix")
    List<String> findInvoiceNumbersByPrefix(@Param("prefix") String prefix);

    @EntityGraph(attributePaths = {"issuerInstitution", "receiverInstitution", "department"})
    List<Invoice> findByIssuerInstitution_Id(Long institutionId);

    @EntityGraph(attributePaths = {"issuerInstitution", "receiverInstitution", "department"})
    List<Invoice> findByReceiverInstitution_Id(Long institutionId);

    @EntityGraph(attributePaths = {"issuerInstitution", "receiverInstitution", "department"})
    List<Invoice> findByDepartment_Id(Long departmentId);

    List<Invoice> findByInvoiceType(InvoiceType invoiceType);
}
