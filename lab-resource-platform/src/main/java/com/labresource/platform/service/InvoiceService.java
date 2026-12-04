package com.labresource.platform.service;

import com.labresource.platform.config.FinanceProperties;
import com.labresource.platform.dto.*;
import com.labresource.platform.entity.*;
import com.labresource.platform.repository.*;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.*;

@Service
public class InvoiceService {

    private final InvoiceRepository invoiceRepository;
    private final InvoiceChargeRepository invoiceChargeRepository;
    private final UsageChargeRepository usageChargeRepository;
    private final InstitutionRepository institutionRepository;
    private final DepartmentRepository departmentRepository;
    private final InvoiceNumberService invoiceNumberService;
    private final CostAnalyticsService costAnalyticsService;
    private final FinanceProperties financeProperties;
    private final ZoneId platformTimeZone;

    public InvoiceService(
            InvoiceRepository invoiceRepository,
            InvoiceChargeRepository invoiceChargeRepository,
            UsageChargeRepository usageChargeRepository,
            InstitutionRepository institutionRepository,
            DepartmentRepository departmentRepository,
            InvoiceNumberService invoiceNumberService,
            CostAnalyticsService costAnalyticsService,
            FinanceProperties financeProperties,
            ZoneId platformTimeZone) {
        this.invoiceRepository = invoiceRepository;
        this.invoiceChargeRepository = invoiceChargeRepository;
        this.usageChargeRepository = usageChargeRepository;
        this.institutionRepository = institutionRepository;
        this.departmentRepository = departmentRepository;
        this.invoiceNumberService = invoiceNumberService;
        this.costAnalyticsService = costAnalyticsService;
        this.financeProperties = financeProperties;
        this.platformTimeZone = platformTimeZone;
    }

    @Transactional
    public InvoiceDTO generateInvoice(User actor, InvoiceRequestDTO request) {
        requireInstitutionAdmin(actor);
        if (request == null || request.getInvoiceType() == null) {
            throw new IllegalArgumentException("Invoice type is required");
        }
        if (request.getPeriodStart() == null || request.getPeriodEnd() == null) {
            throw new IllegalArgumentException("Billing periodStart and periodEnd are required");
        }
        if (request.getPeriodEnd().isBefore(request.getPeriodStart())) {
            throw new IllegalArgumentException("Billing periodEnd cannot be before periodStart");
        }

        Long issuerId = actor.getInstitution().getId();
        if (request.getIssuerInstitutionId() != null && !request.getIssuerInstitutionId().equals(issuerId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Cannot generate invoices on behalf of another institution");
        }

        Institution issuer = institutionRepository.findById(issuerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Issuer institution not found"));

        InvoiceType invoiceType = parseInvoiceType(request.getInvoiceType());
        BigDecimal taxRate = resolveTaxRate(request.getTaxRate());
        LocalDate dueDate = request.getDueDate() != null
                ? request.getDueDate()
                : LocalDate.now(platformTimeZone).plusDays(financeProperties.getDefaultDueDays());

        BillingTarget target = resolveBillingTarget(
                invoiceType, issuer, request.getReceiverInstitutionId(), request.getDepartmentId());

        LocalDateTime utcStart = request.getPeriodStart().atStartOfDay(platformTimeZone)
                .withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();
        LocalDateTime utcEndExclusive = request.getPeriodEnd().plusDays(1).atStartOfDay(platformTimeZone)
                .withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();

        ChargeType requiredChargeType = invoiceType == InvoiceType.EXTERNAL
                ? ChargeType.EXTERNAL
                : ChargeType.INTERNAL;

        List<UsageCharge> candidates = usageChargeRepository.findEligiblePendingChargesForBillingLocked(
                ChargeStatus.PENDING, issuer.getId(), requiredChargeType, utcStart, utcEndExclusive);

        List<UsageCharge> eligible = filterEligibleCharges(
                candidates, invoiceType, target.receiverInstitution, target.department);

        if (eligible.isEmpty()) {
            throw new IllegalArgumentException("No eligible pending usage charges found for the selected billing criteria");
        }

        BigDecimal subtotal = BigDecimal.ZERO;
        for (UsageCharge uc : eligible) {
            subtotal = subtotal.add(uc.getAmount());
        }
        subtotal = subtotal.setScale(2, RoundingMode.HALF_UP);
        BigDecimal tax = subtotal.multiply(taxRate)
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        BigDecimal total = subtotal.add(tax).setScale(2, RoundingMode.HALF_UP);

        Invoice invoice = new Invoice();
        invoice.setInvoiceNumber(invoiceNumberService.generateNextInvoiceNumber());
        invoice.setInvoiceType(invoiceType);
        invoice.setInvoiceStatus(InvoiceStatus.DRAFT);
        invoice.setIssuerInstitution(issuer);
        invoice.setReceiverInstitution(target.receiverInstitution);
        invoice.setDepartment(target.department);
        invoice.setPeriodStart(request.getPeriodStart());
        invoice.setPeriodEnd(request.getPeriodEnd());
        invoice.setDueDate(dueDate);
        invoice.setTaxRate(taxRate);
        invoice.setSubtotal(subtotal);
        invoice.setTax(tax);
        invoice.setTotal(total);
        invoice.setCurrency(financeProperties.getCurrency());
        invoice.setCreatedBy(actor);

        Invoice savedInvoice = invoiceRepository.save(invoice);

        List<InvoiceCharge> links = new ArrayList<>();
        for (UsageCharge uc : eligible) {
            InvoiceCharge ic = new InvoiceCharge();
            ic.setInvoice(savedInvoice);
            ic.setUsageCharge(uc);
            links.add(ic);
        }
        invoiceChargeRepository.saveAll(links);

        return convertToDTO(savedInvoice, links, true);
    }

    @Transactional(readOnly = true)
    public InvoicePreviewDTO previewInvoice(
            User actor,
            String invoiceTypeRaw,
            Long receiverInstitutionId,
            Long departmentId,
            LocalDate periodStart,
            LocalDate periodEnd,
            BigDecimal requestedTaxRate) {

        requireInstitutionAdmin(actor);
        if (periodStart == null || periodEnd == null) {
            throw new IllegalArgumentException("Billing periodStart and periodEnd are required");
        }
        if (periodEnd.isBefore(periodStart)) {
            throw new IllegalArgumentException("Billing periodEnd cannot be before periodStart");
        }

        InvoiceType invoiceType = parseInvoiceType(invoiceTypeRaw);
        Institution issuer = institutionRepository.findById(actor.getInstitution().getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Issuer institution not found"));
        BigDecimal taxRate = resolveTaxRate(requestedTaxRate);
        BillingTarget target = resolveBillingTarget(invoiceType, issuer, receiverInstitutionId, departmentId);

        LocalDateTime utcStart = periodStart.atStartOfDay(platformTimeZone)
                .withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();
        LocalDateTime utcEndExclusive = periodEnd.plusDays(1).atStartOfDay(platformTimeZone)
                .withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();

        ChargeType requiredChargeType = invoiceType == InvoiceType.EXTERNAL
                ? ChargeType.EXTERNAL
                : ChargeType.INTERNAL;

        List<UsageCharge> allCandidates = usageChargeRepository.findAll((root, query, cb) -> cb.and(
                cb.equal(root.get("chargeStatus"), ChargeStatus.PENDING),
                cb.equal(root.get("institution").get("id"), issuer.getId()),
                cb.equal(root.get("chargeType"), requiredChargeType),
                cb.greaterThanOrEqualTo(root.get("createdAt"), utcStart),
                cb.lessThan(root.get("createdAt"), utcEndExclusive)
        ), Sort.by(Sort.Direction.ASC, "id"));

        List<UsageCharge> eligible = filterEligibleCharges(
                allCandidates, invoiceType, target.receiverInstitution, target.department);

        BigDecimal subtotal = BigDecimal.ZERO;
        List<InvoiceChargeDTO> chargeDTOs = new ArrayList<>();
        for (UsageCharge uc : eligible) {
            subtotal = subtotal.add(uc.getAmount());
            chargeDTOs.add(convertChargeToDTO(uc));
        }
        subtotal = subtotal.setScale(2, RoundingMode.HALF_UP);
        BigDecimal tax = subtotal.multiply(taxRate)
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        BigDecimal total = subtotal.add(tax).setScale(2, RoundingMode.HALF_UP);

        InvoicePreviewDTO dto = new InvoicePreviewDTO();
        dto.setInvoiceType(invoiceType.name());
        dto.setIssuerInstitutionId(issuer.getId());
        dto.setIssuerInstitutionName(issuer.getName());
        if (target.receiverInstitution != null) {
            dto.setReceiverInstitutionId(target.receiverInstitution.getId());
            dto.setReceiverInstitutionName(target.receiverInstitution.getName());
        }
        if (target.department != null) {
            dto.setDepartmentId(target.department.getId());
            dto.setDepartmentName(target.department.getName());
        }
        dto.setPeriodStart(periodStart);
        dto.setPeriodEnd(periodEnd);
        dto.setDefaultDueDate(LocalDate.now(platformTimeZone).plusDays(financeProperties.getDefaultDueDays()));
        dto.setTaxRate(taxRate);
        dto.setEligibleChargeCount(eligible.size());
        dto.setSubtotal(subtotal);
        dto.setEstimatedTax(tax);
        dto.setEstimatedTotal(total);
        dto.setCurrency(financeProperties.getCurrency());
        dto.setCharges(chargeDTOs);
        return dto;
    }

    @Transactional
    public InvoiceDTO issueInvoice(User actor, Long invoiceId) {
        requireInstitutionAdmin(actor);
        Invoice invoice = loadInvoiceForIssuerMutation(actor, invoiceId);

        if (invoice.getInvoiceStatus() != InvoiceStatus.DRAFT) {
            throw new IllegalStateException("Only DRAFT invoices can be issued");
        }

        List<InvoiceCharge> links = invoiceChargeRepository.findByInvoiceIdOrderByIdAsc(invoiceId);
        List<UsageCharge> toUpdate = new ArrayList<>();
        for (InvoiceCharge ic : links) {
            UsageCharge uc = ic.getUsageCharge();
            uc.setChargeStatus(ChargeStatus.INVOICED);
            toUpdate.add(uc);
        }
        usageChargeRepository.saveAll(toUpdate);

        invoice.setInvoiceStatus(InvoiceStatus.ISSUED);
        invoice.setIssuedAt(LocalDateTime.now(ZoneOffset.UTC));
        Invoice saved = invoiceRepository.save(invoice);

        return convertToDTO(saved, links, true);
    }

    @Transactional
    public InvoiceDTO markInvoicePaid(User actor, Long invoiceId) {
        requireInstitutionAdmin(actor);
        Invoice invoice = loadInvoiceForIssuerMutation(actor, invoiceId);

        if (invoice.getInvoiceStatus() != InvoiceStatus.ISSUED) {
            throw new IllegalStateException("Only ISSUED invoices can be marked as PAID");
        }

        List<InvoiceCharge> links = invoiceChargeRepository.findByInvoiceIdOrderByIdAsc(invoiceId);
        List<UsageCharge> toUpdate = new ArrayList<>();
        for (InvoiceCharge ic : links) {
            UsageCharge uc = ic.getUsageCharge();
            uc.setChargeStatus(ChargeStatus.PAID);
            toUpdate.add(uc);
        }
        usageChargeRepository.saveAll(toUpdate);

        invoice.setInvoiceStatus(InvoiceStatus.PAID);
        invoice.setPaidAt(LocalDateTime.now(ZoneOffset.UTC));
        Invoice saved = invoiceRepository.save(invoice);

        return convertToDTO(saved, links, true);
    }

    @Transactional
    public InvoiceDTO cancelInvoice(User actor, Long invoiceId) {
        requireInstitutionAdmin(actor);
        Invoice invoice = loadInvoiceForIssuerMutation(actor, invoiceId);

        if (invoice.getInvoiceStatus() == InvoiceStatus.PAID
                || invoice.getInvoiceStatus() == InvoiceStatus.CANCELLED) {
            throw new IllegalStateException("PAID or already CANCELLED invoices cannot be cancelled");
        }

        List<InvoiceCharge> links = invoiceChargeRepository.findByInvoiceIdOrderByIdAsc(invoiceId);
        List<UsageCharge> toReset = new ArrayList<>();
        for (InvoiceCharge ic : links) {
            UsageCharge uc = ic.getUsageCharge();
            uc.setChargeStatus(ChargeStatus.PENDING);
            toReset.add(uc);
        }

        invoiceChargeRepository.deleteByInvoiceId(invoiceId);
        invoiceChargeRepository.flush();
        if (!toReset.isEmpty()) {
            usageChargeRepository.saveAll(toReset);
        }

        invoice.setInvoiceStatus(InvoiceStatus.CANCELLED);
        invoice.setCancelledAt(LocalDateTime.now(ZoneOffset.UTC));
        Invoice saved = invoiceRepository.save(invoice);

        return convertToDTO(saved, Collections.emptyList(), true);
    }

    @Transactional(readOnly = true)
    public Page<InvoiceDTO> getAllInvoices(
            User actor,
            InvoiceStatus status,
            InvoiceType invoiceType,
            Long departmentId,
            String search,
            int page,
            int size,
            String sortBy,
            String sortDir) {

        validateInvoiceReadActor(actor);
        Pageable pageable = createPageable(page, size, sortBy, sortDir);

        Specification<Invoice> spec = buildScopedInvoiceSpec(
                actor, null, status, invoiceType, departmentId, search);
        Page<Invoice> result = invoiceRepository.findAll(spec, pageable);
        return result.map(inv -> convertSummaryRow(inv));
    }

    @Transactional(readOnly = true)
    public Page<InvoiceDTO> getIssuedInvoices(
            User actor,
            InvoiceStatus status,
            InvoiceType invoiceType,
            String search,
            int page,
            int size,
            String sortBy,
            String sortDir) {

        requireInstitutionAdmin(actor);
        Pageable pageable = createPageable(page, size, sortBy, sortDir);
        Specification<Invoice> spec = buildScopedInvoiceSpec(
                actor, "ISSUED", status, invoiceType, null, search);
        return invoiceRepository.findAll(spec, pageable).map(this::convertSummaryRow);
    }

    @Transactional(readOnly = true)
    public Page<InvoiceDTO> getReceivedInvoices(
            User actor,
            InvoiceStatus status,
            String search,
            int page,
            int size,
            String sortBy,
            String sortDir) {

        requireInstitutionAdmin(actor);
        if (status == InvoiceStatus.DRAFT) {
            return Page.empty(createPageable(page, size, sortBy, sortDir));
        }
        Pageable pageable = createPageable(page, size, sortBy, sortDir);
        Specification<Invoice> spec = buildScopedInvoiceSpec(
                actor, "RECEIVED", status, InvoiceType.EXTERNAL, null, search);
        return invoiceRepository.findAll(spec, pageable).map(this::convertSummaryRow);
    }

    @Transactional(readOnly = true)
    public Page<InvoiceDTO> getDraftInvoices(
            User actor,
            InvoiceType invoiceType,
            String search,
            int page,
            int size,
            String sortBy,
            String sortDir) {

        requireInstitutionAdmin(actor);
        Pageable pageable = createPageable(page, size, sortBy, sortDir);
        Specification<Invoice> spec = buildScopedInvoiceSpec(
                actor, "ISSUED", InvoiceStatus.DRAFT, invoiceType, null, search);
        return invoiceRepository.findAll(spec, pageable).map(this::convertSummaryRow);
    }

    @Transactional(readOnly = true)
    public InvoiceDTO getInvoiceById(User actor, Long invoiceId) {
        validateInvoiceReadActor(actor);
        Invoice invoice = invoiceRepository.findWithRelationsById(invoiceId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Invoice not found"));
        enforceInvoiceReadScope(actor, invoice);

        List<InvoiceCharge> links = invoiceChargeRepository.findByInvoiceIdOrderByIdAsc(invoiceId);
        return convertToDTO(invoice, links, true);
    }

    @Transactional(readOnly = true)
    public Page<InvoiceChargeDTO> getInvoiceCharges(User actor, Long invoiceId, int page, int size) {
        validateInvoiceReadActor(actor);
        if (page < 0 || size < 1 || size > 100) {
            throw new IllegalArgumentException("Page must be >= 0 and size between 1 and 100");
        }
        Invoice invoice = invoiceRepository.findWithRelationsById(invoiceId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Invoice not found"));
        enforceInvoiceReadScope(actor, invoice);

        List<InvoiceChargeDTO> all = invoiceChargeRepository.findByInvoiceIdOrderByIdAsc(invoiceId)
                .stream()
                .map(ic -> convertChargeToDTO(ic.getUsageCharge()))
                .toList();
        int from = Math.min(page * size, all.size());
        int to = Math.min(from + size, all.size());
        return new PageImpl<>(all.subList(from, to), PageRequest.of(page, size), all.size());
    }

    @Transactional(readOnly = true)
    public List<InvoiceDTO> getInvoicesByStatus(User actor, InvoiceStatus status) {
        return getAllInvoices(actor, status, null, null, null, 0, 100, "createdAt", "desc").getContent();
    }

    @Transactional(readOnly = true)
    public List<InvoiceDTO> getInvoicesByIssuer(User actor, Long institutionId) {
        requireInstitutionAdmin(actor);
        if (!actor.getInstitution().getId().equals(institutionId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Cannot access invoices issued by another institution");
        }
        return getIssuedInvoices(actor, null, null, null, 0, 100, "createdAt", "desc").getContent();
    }

    @Transactional(readOnly = true)
    public List<InvoiceDTO> getInvoicesByReceiver(User actor, Long institutionId) {
        requireInstitutionAdmin(actor);
        if (!actor.getInstitution().getId().equals(institutionId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Cannot access invoices received by another institution");
        }
        return getReceivedInvoices(actor, null, null, 0, 100, "createdAt", "desc").getContent();
    }

    @Transactional(readOnly = true)
    public List<InvoiceDTO> getInvoicesByDepartment(User actor, Long departmentId) {
        validateInvoiceReadActor(actor);
        if (actor.getRole() == Role.DEPARTMENT_HEAD) {
            if (actor.getDepartment() == null || !actor.getDepartment().getId().equals(departmentId)) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "Department Head can only access invoices for their own department");
            }
        } else {
            Department dept = departmentRepository.findById(departmentId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Department not found"));
            if (dept.getInstitution() == null || !dept.getInstitution().getId().equals(actor.getInstitution().getId())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "Cannot access invoices from another institution's department");
            }
        }
        return getAllInvoices(actor, null, InvoiceType.INTERNAL, departmentId, null, 0, 100, "createdAt", "desc")
                .getContent();
    }

    @Transactional(readOnly = true)
    public List<InvoiceDTO> getInvoicesByType(User actor, InvoiceType type) {
        if (actor.getRole() == Role.DEPARTMENT_HEAD && type != InvoiceType.INTERNAL) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Department Head can only access internal department invoices");
        }
        return getAllInvoices(actor, null, type, null, null, 0, 100, "createdAt", "desc").getContent();
    }

    @Transactional(readOnly = true)
    public FinancialSummaryDTO getFinancialSummary(User actor, LocalDate fromDate, LocalDate toDate) {
        requireInstitutionAdmin(actor);
        if (fromDate != null && toDate != null && toDate.isBefore(fromDate)) {
            throw new IllegalArgumentException("toDate cannot be before fromDate");
        }

        Long institutionId = actor.getInstitution().getId();
        return getFinancialSummaryForInstitution(institutionId, actor.getInstitution().getName(), fromDate, toDate);
    }

    @Transactional(readOnly = true)
    public FinancialSummaryDTO getFinancialSummaryForInstitution(Long institutionId, LocalDate fromDate, LocalDate toDate) {
        if (fromDate != null && toDate != null && toDate.isBefore(fromDate)) {
            throw new IllegalArgumentException("toDate cannot be before fromDate");
        }
        Institution inst = institutionRepository.findById(institutionId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Institution not found"));
        return getFinancialSummaryForInstitution(inst.getId(), inst.getName(), fromDate, toDate);
    }

    private FinancialSummaryDTO getFinancialSummaryForInstitution(
            Long institutionId,
            String institutionName,
            LocalDate fromDate,
            LocalDate toDate) {
        LocalDate today = LocalDate.now(platformTimeZone);

        List<Invoice> issuedInvoices = invoiceRepository.findByIssuerInstitution_Id(institutionId).stream()
                .filter(inv -> isInvoiceWithinRange(inv, fromDate, toDate))
                .toList();

        List<Invoice> receivedInvoices = invoiceRepository.findByReceiverInstitution_Id(institutionId).stream()
                .filter(inv -> inv.getInvoiceType() == InvoiceType.EXTERNAL)
                .filter(inv -> inv.getInvoiceStatus() != InvoiceStatus.DRAFT)
                .filter(inv -> isInvoiceWithinRange(inv, fromDate, toDate))
                .toList();

        FinancialSummaryDTO summary = new FinancialSummaryDTO();
        summary.setCurrency(financeProperties.getCurrency());
        summary.setInstitutionId(institutionId);
        summary.setInstitutionName(institutionName);
        summary.setFromDate(fromDate);
        summary.setToDate(toDate);

        BigDecimal issuedBilled = BigDecimal.ZERO;
        BigDecimal issuedPaid = BigDecimal.ZERO;
        BigDecimal issuedPending = BigDecimal.ZERO;
        BigDecimal issuedOverdue = BigDecimal.ZERO;
        BigDecimal issuedDraft = BigDecimal.ZERO;

        long totalCount = issuedInvoices.size();
        long paidCount = 0;
        long pendingCount = 0;
        long overdueCount = 0;
        long draftCount = 0;
        long cancelledCount = 0;

        for (Invoice inv : issuedInvoices) {
            BigDecimal amount = inv.getTotal() != null ? inv.getTotal() : BigDecimal.ZERO;
            InvoiceStatus status = inv.getInvoiceStatus();
            if (status == InvoiceStatus.DRAFT) {
                draftCount++;
                issuedDraft = issuedDraft.add(amount);
            } else if (status == InvoiceStatus.ISSUED) {
                issuedBilled = issuedBilled.add(amount);
                issuedPending = issuedPending.add(amount);
                pendingCount++;
                if (isOverdue(inv, today)) {
                    issuedOverdue = issuedOverdue.add(amount);
                    overdueCount++;
                }
            } else if (status == InvoiceStatus.PAID) {
                issuedBilled = issuedBilled.add(amount);
                issuedPaid = issuedPaid.add(amount);
                paidCount++;
            } else if (status == InvoiceStatus.CANCELLED) {
                cancelledCount++;
            }
        }

        BigDecimal receivedPayable = BigDecimal.ZERO;
        BigDecimal receivedPaid = BigDecimal.ZERO;
        BigDecimal receivedPending = BigDecimal.ZERO;
        BigDecimal receivedOverdue = BigDecimal.ZERO;

        for (Invoice inv : receivedInvoices) {
            BigDecimal amount = inv.getTotal() != null ? inv.getTotal() : BigDecimal.ZERO;
            InvoiceStatus status = inv.getInvoiceStatus();
            if (status == InvoiceStatus.ISSUED) {
                receivedPayable = receivedPayable.add(amount);
                receivedPending = receivedPending.add(amount);
                if (isOverdue(inv, today)) {
                    receivedOverdue = receivedOverdue.add(amount);
                }
            } else if (status == InvoiceStatus.PAID) {
                receivedPayable = receivedPayable.add(amount);
                receivedPaid = receivedPaid.add(amount);
            }
        }

        List<UsageCharge> instCharges = usageChargeRepository.findAll((root, query, cb) -> {
            List<Predicate> preds = new ArrayList<>();
            preds.add(cb.equal(root.get("institution").get("id"), institutionId));
            preds.add(cb.notEqual(root.get("chargeStatus"), ChargeStatus.CANCELLED));
            if (fromDate != null) {
                LocalDateTime utcStart = fromDate.atStartOfDay(platformTimeZone)
                        .withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();
                preds.add(cb.greaterThanOrEqualTo(root.get("createdAt"), utcStart));
            }
            if (toDate != null) {
                LocalDateTime utcEndExclusive = toDate.plusDays(1).atStartOfDay(platformTimeZone)
                        .withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();
                preds.add(cb.lessThan(root.get("createdAt"), utcEndExclusive));
            }
            return cb.and(preds.toArray(new Predicate[0]));
        });

        BigDecimal pendingTotal = BigDecimal.ZERO;
        BigDecimal pendingInternal = BigDecimal.ZERO;
        BigDecimal pendingExternal = BigDecimal.ZERO;
        BigDecimal unassignedTotal = BigDecimal.ZERO;

        for (UsageCharge uc : instCharges) {
            BigDecimal amt = uc.getAmount() != null ? uc.getAmount() : BigDecimal.ZERO;
            if (uc.getChargeType() == ChargeType.UNASSIGNED
                    || (uc.getChargeType() == ChargeType.INTERNAL && uc.getDepartment() == null)) {
                unassignedTotal = unassignedTotal.add(amt);
            }
            if (uc.getChargeStatus() == ChargeStatus.PENDING) {
                pendingTotal = pendingTotal.add(amt);
                if (uc.getChargeType() == ChargeType.INTERNAL && uc.getDepartment() != null) {
                    pendingInternal = pendingInternal.add(amt);
                } else if (uc.getChargeType() == ChargeType.EXTERNAL) {
                    pendingExternal = pendingExternal.add(amt);
                }
            }
        }

        EquipmentCostSummaryDTO costSummary = costAnalyticsService.getEquipmentCostSummaryForInstitution(
                institutionId, fromDate, toDate);

        summary.setTotalBilled(issuedBilled.setScale(2, RoundingMode.HALF_UP));
        summary.setTotalPaid(issuedPaid.setScale(2, RoundingMode.HALF_UP));
        summary.setTotalPending(issuedPending.setScale(2, RoundingMode.HALF_UP));
        summary.setTotalOverdue(issuedOverdue.setScale(2, RoundingMode.HALF_UP));

        summary.setIssuedBilledTotal(issuedBilled.setScale(2, RoundingMode.HALF_UP));
        summary.setIssuedPaidTotal(issuedPaid.setScale(2, RoundingMode.HALF_UP));
        summary.setIssuedPendingTotal(issuedPending.setScale(2, RoundingMode.HALF_UP));
        summary.setIssuedOverdueTotal(issuedOverdue.setScale(2, RoundingMode.HALF_UP));
        summary.setIssuedDraftTotal(issuedDraft.setScale(2, RoundingMode.HALF_UP));

        summary.setReceivedPayableTotal(receivedPayable.setScale(2, RoundingMode.HALF_UP));
        summary.setReceivedPaidTotal(receivedPaid.setScale(2, RoundingMode.HALF_UP));
        summary.setReceivedPendingTotal(receivedPending.setScale(2, RoundingMode.HALF_UP));
        summary.setReceivedOverdueTotal(receivedOverdue.setScale(2, RoundingMode.HALF_UP));
        summary.setReceivedInvoicesCount(receivedInvoices.size());

        summary.setTotalInvoices(totalCount);
        summary.setPaidInvoices(paidCount);
        summary.setPendingInvoices(pendingCount);
        summary.setOverdueInvoices(overdueCount);
        summary.setDraftInvoices(draftCount);
        summary.setCancelledInvoices(cancelledCount);

        summary.setPendingUsageChargesAmount(pendingTotal.setScale(2, RoundingMode.HALF_UP));
        summary.setPendingInternalChargesAmount(pendingInternal.setScale(2, RoundingMode.HALF_UP));
        summary.setPendingExternalChargesAmount(pendingExternal.setScale(2, RoundingMode.HALF_UP));
        summary.setUnassignedChargesAmount(unassignedTotal.setScale(2, RoundingMode.HALF_UP));

        summary.setTotalUsageCost(costSummary.getTotalUsageCost());
        summary.setTotalMaintenanceCost(costSummary.getTotalMaintenanceCost());

        return summary;
    }

    private void requireInstitutionAdmin(User actor) {
        if (actor == null || actor.getRole() != Role.INSTITUTION_ADMINISTRATOR || actor.getInstitution() == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Only Institution Administrators can manage or view institution invoices and financial summaries");
        }
    }

    private void validateInvoiceReadActor(User actor) {
        if (actor == null || actor.getInstitution() == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Institution access is required");
        }
        Role role = actor.getRole();
        if (role != Role.INSTITUTION_ADMINISTRATOR && role != Role.DEPARTMENT_HEAD) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "You are not authorized to access invoice records");
        }
        if (role == Role.DEPARTMENT_HEAD && actor.getDepartment() == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Department Head has no assigned department");
        }
    }

    private void enforceInvoiceReadScope(User actor, Invoice invoice) {
        Long instId = actor.getInstitution().getId();
        if (actor.getRole() == Role.INSTITUTION_ADMINISTRATOR) {
            boolean isIssuer = invoice.getIssuerInstitution() != null
                    && instId.equals(invoice.getIssuerInstitution().getId());
            boolean isReceiverVisible = invoice.getReceiverInstitution() != null
                    && instId.equals(invoice.getReceiverInstitution().getId())
                    && invoice.getInvoiceStatus() != InvoiceStatus.DRAFT;
            if (!isIssuer && !isReceiverVisible) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "Cannot view invoices belonging to another institution");
            }
            return;
        }

        if (actor.getRole() == Role.DEPARTMENT_HEAD) {
            Long deptId = actor.getDepartment().getId();
            boolean isIssuerInst = invoice.getIssuerInstitution() != null
                    && instId.equals(invoice.getIssuerInstitution().getId());
            boolean isOwnDept = invoice.getInvoiceType() == InvoiceType.INTERNAL
                    && invoice.getDepartment() != null
                    && deptId.equals(invoice.getDepartment().getId());
            if (!isIssuerInst || !isOwnDept) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "Department Head can only view internal invoices for their own department");
            }
            return;
        }

        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Unauthorized access");
    }

    private Invoice loadInvoiceForIssuerMutation(User actor, Long invoiceId) {
        Invoice invoice = invoiceRepository.findWithRelationsById(invoiceId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Invoice not found"));
        Long instId = actor.getInstitution().getId();
        if (invoice.getIssuerInstitution() == null || !instId.equals(invoice.getIssuerInstitution().getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Only the issuing institution administrator can modify this invoice");
        }
        return invoice;
    }

    private InvoiceType parseInvoiceType(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Invoice type is required");
        }
        try {
            return InvoiceType.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Invalid invoice type: " + raw + ". Allowed values: INTERNAL, EXTERNAL");
        }
    }

    private BigDecimal resolveTaxRate(BigDecimal requested) {
        BigDecimal rate = requested != null ? requested : financeProperties.getDefaultTaxRate();
        if (rate == null) {
            rate = BigDecimal.ZERO;
        }
        if (rate.compareTo(BigDecimal.ZERO) < 0 || rate.compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new IllegalArgumentException("taxRate must be between 0 and 100");
        }
        return rate.setScale(2, RoundingMode.HALF_UP);
    }

    private record BillingTarget(Institution receiverInstitution, Department department) {}

    private BillingTarget resolveBillingTarget(
            InvoiceType invoiceType,
            Institution issuer,
            Long receiverInstitutionId,
            Long departmentId) {

        if (invoiceType == InvoiceType.EXTERNAL) {
            if (receiverInstitutionId == null) {
                throw new IllegalArgumentException("receiverInstitutionId is required for EXTERNAL invoices");
            }
            if (issuer.getId().equals(receiverInstitutionId)) {
                throw new IllegalArgumentException("Receiver institution must be different from issuer institution for EXTERNAL invoices");
            }
            Institution receiver = institutionRepository.findById(receiverInstitutionId)
                    .orElseThrow(() -> new IllegalArgumentException("Receiver institution not found: " + receiverInstitutionId));
            return new BillingTarget(receiver, null);
        }

        if (departmentId == null) {
            throw new IllegalArgumentException("departmentId is required for INTERNAL invoices");
        }
        Department dept = departmentRepository.findById(departmentId)
                .orElseThrow(() -> new IllegalArgumentException("Department not found: " + departmentId));
        if (dept.getInstitution() == null || !dept.getInstitution().getId().equals(issuer.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Department does not belong to the issuing institution");
        }
        return new BillingTarget(null, dept);
    }

    private List<UsageCharge> filterEligibleCharges(
            List<UsageCharge> candidates,
            InvoiceType invoiceType,
            Institution receiverInstitution,
            Department department) {

        if (candidates.isEmpty()) {
            return Collections.emptyList();
        }
        List<Long> candidateIds = candidates.stream().map(UsageCharge::getId).toList();
        Set<Long> alreadyLinkedIds = new HashSet<>();
        for (InvoiceCharge existing : invoiceChargeRepository.findByUsageCharge_IdIn(candidateIds)) {
            if (existing.getUsageCharge() != null) {
                alreadyLinkedIds.add(existing.getUsageCharge().getId());
            }
        }

        List<UsageCharge> eligible = new ArrayList<>();
        for (UsageCharge uc : candidates) {
            if (alreadyLinkedIds.contains(uc.getId())) {
                continue;
            }
            if (uc.getChargeStatus() != ChargeStatus.PENDING) {
                continue;
            }
            if (invoiceType == InvoiceType.EXTERNAL) {
                if (uc.getChargeType() == ChargeType.EXTERNAL
                        && uc.getUserInstitution() != null
                        && receiverInstitution != null
                        && receiverInstitution.getId().equals(uc.getUserInstitution().getId())) {
                    eligible.add(uc);
                }
            } else {
                if (uc.getChargeType() == ChargeType.INTERNAL
                        && uc.getDepartment() != null
                        && department != null
                        && department.getId().equals(uc.getDepartment().getId())) {
                    eligible.add(uc);
                }
            }
        }
        return eligible;
    }

    private Specification<Invoice> buildScopedInvoiceSpec(
            User actor,
            String directionMode,
            InvoiceStatus status,
            InvoiceType invoiceType,
            Long departmentId,
            String search) {

        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            Long instId = actor.getInstitution().getId();

            if (actor.getRole() == Role.DEPARTMENT_HEAD) {
                predicates.add(cb.equal(root.get("issuerInstitution").get("id"), instId));
                predicates.add(cb.equal(root.get("invoiceType"), InvoiceType.INTERNAL));
                predicates.add(cb.equal(root.get("department").get("id"), actor.getDepartment().getId()));
            } else if ("ISSUED".equals(directionMode)) {
                predicates.add(cb.equal(root.get("issuerInstitution").get("id"), instId));
            } else if ("RECEIVED".equals(directionMode)) {
                predicates.add(cb.equal(root.get("receiverInstitution").get("id"), instId));
                predicates.add(cb.equal(root.get("invoiceType"), InvoiceType.EXTERNAL));
                predicates.add(cb.notEqual(root.get("invoiceStatus"), InvoiceStatus.DRAFT));
            } else {
                predicates.add(cb.or(
                        cb.equal(root.get("issuerInstitution").get("id"), instId),
                        cb.and(
                                cb.equal(root.get("receiverInstitution").get("id"), instId),
                                cb.notEqual(root.get("invoiceStatus"), InvoiceStatus.DRAFT)
                        )
                ));
            }

            if (status != null) {
                predicates.add(cb.equal(root.get("invoiceStatus"), status));
            }
            if (invoiceType != null) {
                predicates.add(cb.equal(root.get("invoiceType"), invoiceType));
            }
            if (departmentId != null) {
                if (actor.getRole() == Role.DEPARTMENT_HEAD
                        && !actor.getDepartment().getId().equals(departmentId)) {
                    throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                            "Cannot filter invoices for another department");
                }
                predicates.add(cb.equal(root.get("department").get("id"), departmentId));
            }
            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
                var issuerJoin = root.join("issuerInstitution", jakarta.persistence.criteria.JoinType.LEFT);
                var receiverJoin = root.join("receiverInstitution", jakarta.persistence.criteria.JoinType.LEFT);
                var deptJoin = root.join("department", jakarta.persistence.criteria.JoinType.LEFT);
                predicates.add(cb.or(
                        cb.like(cb.lower(cb.coalesce(root.get("invoiceNumber"), "")), pattern),
                        cb.like(cb.lower(cb.coalesce(issuerJoin.get("name"), "")), pattern),
                        cb.like(cb.lower(cb.coalesce(receiverJoin.get("name"), "")), pattern),
                        cb.like(cb.lower(cb.coalesce(deptJoin.get("name"), "")), pattern)
                ));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    private Pageable createPageable(int page, int size, String sortBy, String sortDir) {
        if (page < 0 || size < 1 || size > 100) {
            throw new IllegalArgumentException("Page must be >= 0 and size between 1 and 100");
        }
        String field = switch (sortBy == null ? "" : sortBy.trim()) {
            case "invoiceNumber" -> "invoiceNumber";
            case "total" -> "total";
            case "dueDate" -> "dueDate";
            case "issuedAt" -> "issuedAt";
            case "periodStart" -> "periodStart";
            default -> "createdAt";
        };
        Sort.Direction dir = "asc".equalsIgnoreCase(sortDir) ? Sort.Direction.ASC : Sort.Direction.DESC;
        return PageRequest.of(page, size, Sort.by(dir, field).and(Sort.by(dir, "id")));
    }

    private boolean isInvoiceWithinRange(Invoice inv, LocalDate fromDate, LocalDate toDate) {
        if (fromDate != null && inv.getPeriodEnd() != null && inv.getPeriodEnd().isBefore(fromDate)) {
            return false;
        }
        if (toDate != null && inv.getPeriodStart() != null && inv.getPeriodStart().isAfter(toDate)) {
            return false;
        }
        return true;
    }

    private boolean isOverdue(Invoice invoice, LocalDate today) {
        return invoice.getInvoiceStatus() == InvoiceStatus.ISSUED
                && invoice.getDueDate() != null
                && invoice.getDueDate().isBefore(today);
    }

    private InvoiceDTO convertSummaryRow(Invoice invoice) {
        List<InvoiceCharge> links = invoiceChargeRepository.findByInvoiceIdOrderByIdAsc(invoice.getId());
        return convertToDTO(invoice, links, false);
    }

    private InvoiceDTO convertToDTO(Invoice invoice, List<InvoiceCharge> links, boolean includeCharges) {
        InvoiceDTO dto = new InvoiceDTO();
        dto.setId(invoice.getId());
        dto.setInvoiceNumber(invoice.getInvoiceNumber());
        dto.setInvoiceType(invoice.getInvoiceType() != null ? invoice.getInvoiceType().name() : null);
        dto.setInvoiceStatus(invoice.getInvoiceStatus() != null ? invoice.getInvoiceStatus().name() : null);

        if (invoice.getIssuerInstitution() != null) {
            dto.setIssuerInstitutionId(invoice.getIssuerInstitution().getId());
            dto.setIssuerInstitutionName(invoice.getIssuerInstitution().getName());
        }
        if (invoice.getReceiverInstitution() != null) {
            dto.setReceiverInstitutionId(invoice.getReceiverInstitution().getId());
            dto.setReceiverInstitutionName(invoice.getReceiverInstitution().getName());
        }
        if (invoice.getDepartment() != null) {
            dto.setDepartmentId(invoice.getDepartment().getId());
            dto.setDepartmentName(invoice.getDepartment().getName());
        }

        dto.setPeriodStart(invoice.getPeriodStart());
        dto.setPeriodEnd(invoice.getPeriodEnd());
        dto.setSubtotal(invoice.getSubtotal());
        dto.setTaxRate(invoice.getTaxRate() != null ? invoice.getTaxRate() : BigDecimal.ZERO);
        dto.setTax(invoice.getTax());
        dto.setTotal(invoice.getTotal());
        dto.setCurrency(invoice.getCurrency() != null ? invoice.getCurrency() : financeProperties.getCurrency());
        dto.setDueDate(invoice.getDueDate());
        dto.setCreatedAt(invoice.getCreatedAt());
        dto.setIssuedAt(invoice.getIssuedAt());
        dto.setPaidAt(invoice.getPaidAt());
        dto.setCancelledAt(invoice.getCancelledAt());
        dto.setOverdue(isOverdue(invoice, LocalDate.now(platformTimeZone)));
        dto.setChargeCount(links != null ? links.size() : 0);

        if (includeCharges && links != null) {
            dto.setCharges(links.stream()
                    .map(ic -> convertChargeToDTO(ic.getUsageCharge()))
                    .toList());
        }
        return dto;
    }

    private InvoiceChargeDTO convertChargeToDTO(UsageCharge uc) {
        Long minutes = uc.getActualUsageMinutes() != null ? uc.getActualUsageMinutes() : 0L;
        InvoiceChargeDTO dto = new InvoiceChargeDTO(
                uc.getId(),
                uc.getBooking() != null ? uc.getBooking().getId() : null,
                uc.getEquipment() != null ? uc.getEquipment().getName() : null,
                uc.getEquipment() != null ? uc.getEquipment().getAssetTag() : null,
                uc.getChargeType() != null ? uc.getChargeType().name() : null,
                minutes,
                uc.getHourlyRate(),
                uc.getAmount(),
                uc.getDepartment() != null ? uc.getDepartment().getName() : null,
                uc.getChargeStatus() != null ? uc.getChargeStatus().name() : null,
                uc.getCreatedAt()
        );
        dto.setUsageHours(BigDecimal.valueOf(minutes).divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP));
        dto.setUserName(uc.getUser() != null ? uc.getUser().getFullName() : null);
        dto.setUserInstitutionName(uc.getUserInstitution() != null ? uc.getUserInstitution().getName() : null);
        dto.setChargeDate(uc.getChargeDate());
        return dto;
    }
}
