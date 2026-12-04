package com.labresource.platform.service;

import com.labresource.platform.config.FinanceProperties;
import com.labresource.platform.dto.UsageChargeDTO;
import com.labresource.platform.dto.UsageChargeSummaryDTO;
import com.labresource.platform.entity.*;
import com.labresource.platform.repository.EquipmentAccessGrantRepository;
import com.labresource.platform.repository.InvoiceChargeRepository;
import com.labresource.platform.repository.UsageChargeRepository;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.*;

@Service
public class UsageChargeService {

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "createdAt", "amount", "actualUsageMinutes", "hourlyRate", "chargeType", "chargeStatus", "chargeDate"
    );

    private final UsageChargeRepository usageChargeRepository;
    private final EquipmentAccessGrantRepository accessGrantRepository;
    private final InvoiceChargeRepository invoiceChargeRepository;
    private final FinanceProperties financeProperties;
    private final ZoneId platformTimeZone;

    public UsageChargeService(
            UsageChargeRepository usageChargeRepository,
            EquipmentAccessGrantRepository accessGrantRepository,
            InvoiceChargeRepository invoiceChargeRepository,
            FinanceProperties financeProperties,
            ZoneId platformTimeZone) {
        this.usageChargeRepository = usageChargeRepository;
        this.accessGrantRepository = accessGrantRepository;
        this.invoiceChargeRepository = invoiceChargeRepository;
        this.financeProperties = financeProperties;
        this.platformTimeZone = platformTimeZone;
    }

    // =========================
    // CREATE USAGE CHARGE
    // =========================
    @Transactional
    public UsageCharge createCharge(Booking booking, UsageLog usageLog) {
        if (booking == null || booking.getStatus() != BookingStatus.COMPLETED) {
            return null;
        }

        if (usageChargeRepository.existsByBookingId(booking.getId())) {
            return null;
        }

        if (usageLog == null) {
            return null;
        }

        Long actualMinutes = usageLog.getActualDuration();
        if (actualMinutes == null || actualMinutes <= 0) {
            return null;
        }

        User user = booking.getUser();
        Equipment equipment = booking.getEquipment();
        EquipmentSharing sharing = booking.getSharing();

        Institution userInstitution = user != null ? user.getInstitution() : null;
        Institution ownerInstitution;

        if (sharing != null && sharing.getInstitution() != null) {
            ownerInstitution = sharing.getInstitution();
        } else if (equipment != null && equipment.getDepartment() != null) {
            ownerInstitution = equipment.getDepartment().getInstitution();
        } else {
            ownerInstitution = null;
        }

        ChargeType chargeType;
        Department assignedDepartment = null;

        if (userInstitution == null || ownerInstitution == null) {
            chargeType = ChargeType.UNASSIGNED;
        } else if (userInstitution.getId().equals(ownerInstitution.getId())) {
            chargeType = ChargeType.INTERNAL;
            assignedDepartment = user.getDepartment();
        } else {
            chargeType = ChargeType.EXTERNAL;
            assignedDepartment = equipment != null ? equipment.getDepartment() : null;
        }

        SharingAgreement agreement = null;
        BigDecimal hourlyRate = null;

        if (chargeType == ChargeType.EXTERNAL && equipment != null && userInstitution != null) {
            Optional<EquipmentAccessGrant> grantOpt = accessGrantRepository
                    .findFirstByEquipmentIdAndPartnerInstitutionIdAndActiveTrue(
                            equipment.getId(),
                            userInstitution.getId()
                    );
            if (grantOpt.isPresent()) {
                agreement = grantOpt.get().getAgreement();
                if (agreement != null && agreement.getHourlyFee() != null) {
                    hourlyRate = agreement.getHourlyFee();
                }
            }
        }

        if (hourlyRate == null && sharing != null && sharing.getHourlyCost() != null) {
            hourlyRate = BigDecimal.valueOf(sharing.getHourlyCost());
        }

        if (hourlyRate == null) {
            hourlyRate = (equipment != null && equipment.getHourlyCost() != null)
                    ? equipment.getHourlyCost()
                    : BigDecimal.ZERO;
        }

        BigDecimal rateSnapshot = hourlyRate.setScale(2, RoundingMode.HALF_UP);
        BigDecimal amount = hourlyRate
                .multiply(BigDecimal.valueOf(actualMinutes))
                .divide(BigDecimal.valueOf(60), 8, RoundingMode.HALF_UP)
                .setScale(2, RoundingMode.HALF_UP);

        LocalDate todayLocal = LocalDate.now(platformTimeZone);
        String period = String.format("%04d-%02d", todayLocal.getYear(), todayLocal.getMonthValue());

        UsageCharge charge = new UsageCharge();
        charge.setBooking(booking);
        charge.setUsageLog(usageLog);
        charge.setUser(user);
        charge.setEquipment(equipment);
        charge.setInstitution(ownerInstitution);
        charge.setUserInstitution(userInstitution);
        charge.setSharingAgreement(agreement);
        charge.setDepartment(assignedDepartment);
        charge.setChargeType(chargeType);
        charge.setChargeStatus(ChargeStatus.PENDING);
        charge.setActualUsageMinutes(actualMinutes);
        charge.setHourlyRate(rateSnapshot);
        charge.setAmount(amount);
        charge.setCurrency(financeProperties.getCurrency());
        charge.setChargeDate(todayLocal);
        charge.setChargePeriod(period);

        return usageChargeRepository.save(charge);
    }

    // =========================
    // FILTERED SEARCH & SUMMARIES
    // =========================
    @Transactional(readOnly = true)
    public Page<UsageChargeDTO> searchUserCharges(
            Long userId,
            LocalDate fromDate,
            LocalDate toDate,
            Long equipmentId,
            ChargeType chargeType,
            ChargeStatus chargeStatus,
            String search,
            int page,
            int size,
            String sortBy,
            String sortDir) {

        validateDateRange(fromDate, toDate);
        Pageable pageable = createPageable(page, size, sortBy, sortDir);
        Specification<UsageCharge> spec = buildSpec(
                userId, null, fromDate, toDate, equipmentId, null, chargeType, chargeStatus, search
        );
        Page<UsageCharge> results = usageChargeRepository.findAll(spec, pageable);
        Map<Long, Invoice> invoiceMap = loadInvoiceMap(results.getContent());
        return results.map(c -> convertToDTO(c, invoiceMap.get(c.getId())));
    }

    @Transactional(readOnly = true)
    public UsageChargeSummaryDTO getUserChargesSummary(
            Long userId,
            LocalDate fromDate,
            LocalDate toDate,
            Long equipmentId,
            ChargeType chargeType,
            ChargeStatus chargeStatus,
            String search) {

        validateDateRange(fromDate, toDate);
        Specification<UsageCharge> spec = buildSpec(
                userId, null, fromDate, toDate, equipmentId, null, chargeType, chargeStatus, search
        );
        return buildSummary(usageChargeRepository.findAll(spec));
    }

    @Transactional(readOnly = true)
    public Page<UsageChargeDTO> searchInstitutionCharges(
            Long institutionId,
            LocalDate fromDate,
            LocalDate toDate,
            Long equipmentId,
            Long departmentId,
            Long userId,
            ChargeType chargeType,
            ChargeStatus chargeStatus,
            String search,
            int page,
            int size,
            String sortBy,
            String sortDir) {

        validateDateRange(fromDate, toDate);
        Pageable pageable = createPageable(page, size, sortBy, sortDir);
        Specification<UsageCharge> spec = buildSpec(
                userId, institutionId, fromDate, toDate, equipmentId, departmentId, chargeType, chargeStatus, search
        );
        Page<UsageCharge> results = usageChargeRepository.findAll(spec, pageable);
        Map<Long, Invoice> invoiceMap = loadInvoiceMap(results.getContent());
        return results.map(c -> convertToDTO(c, invoiceMap.get(c.getId())));
    }

    @Transactional(readOnly = true)
    public UsageChargeSummaryDTO getInstitutionChargesSummary(
            Long institutionId,
            LocalDate fromDate,
            LocalDate toDate,
            Long equipmentId,
            Long departmentId,
            Long userId,
            ChargeType chargeType,
            ChargeStatus chargeStatus,
            String search) {

        validateDateRange(fromDate, toDate);
        Specification<UsageCharge> spec = buildSpec(
                userId, institutionId, fromDate, toDate, equipmentId, departmentId, chargeType, chargeStatus, search
        );
        return buildSummary(usageChargeRepository.findAll(spec));
    }

    private UsageChargeSummaryDTO buildSummary(List<UsageCharge> charges) {
        UsageChargeSummaryDTO summary = new UsageChargeSummaryDTO();
        summary.setCurrency(financeProperties.getCurrency());
        summary.setTotalRecords(charges.size());

        long totalMinutes = 0L;
        BigDecimal totalAmount = BigDecimal.ZERO;
        BigDecimal pendingAmount = BigDecimal.ZERO;
        BigDecimal invoicedAmount = BigDecimal.ZERO;
        BigDecimal paidAmount = BigDecimal.ZERO;
        BigDecimal cancelledAmount = BigDecimal.ZERO;
        Map<String, List<UsageCharge>> grouped = new LinkedHashMap<>();
        for (ChargeType ct : ChargeType.values()) {
            grouped.put(ct.name(), new ArrayList<>());
        }

        for (UsageCharge uc : charges) {
            long mins = uc.getActualUsageMinutes() != null ? uc.getActualUsageMinutes() : 0L;
            BigDecimal amt = uc.getAmount() != null ? uc.getAmount() : BigDecimal.ZERO;
            totalMinutes += mins;
            totalAmount = totalAmount.add(amt);
            if (uc.getChargeStatus() == ChargeStatus.PENDING) {
                pendingAmount = pendingAmount.add(amt);
            } else if (uc.getChargeStatus() == ChargeStatus.INVOICED) {
                invoicedAmount = invoicedAmount.add(amt);
            } else if (uc.getChargeStatus() == ChargeStatus.PAID) {
                paidAmount = paidAmount.add(amt);
            } else if (uc.getChargeStatus() == ChargeStatus.CANCELLED) {
                cancelledAmount = cancelledAmount.add(amt);
            }
            if (uc.getChargeType() != null) {
                grouped.computeIfAbsent(uc.getChargeType().name(), k -> new ArrayList<>()).add(uc);
            }
        }

        summary.setTotalUsageMinutes(totalMinutes);
        summary.setTotalUsageHours(BigDecimal.valueOf(totalMinutes)
                .divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP));
        summary.setTotalAmount(totalAmount.setScale(2, RoundingMode.HALF_UP));
        summary.setPendingAmount(pendingAmount.setScale(2, RoundingMode.HALF_UP));
        summary.setInvoicedAmount(invoicedAmount.setScale(2, RoundingMode.HALF_UP));
        summary.setPaidAmount(paidAmount.setScale(2, RoundingMode.HALF_UP));
        summary.setCancelledAmount(cancelledAmount.setScale(2, RoundingMode.HALF_UP));

        Map<String, UsageChargeSummaryDTO.ChargeTypeBreakdown> breakdown = new LinkedHashMap<>();
        for (Map.Entry<String, List<UsageCharge>> entry : grouped.entrySet()) {
            long mins = entry.getValue().stream()
                    .mapToLong(c -> c.getActualUsageMinutes() != null ? c.getActualUsageMinutes() : 0L)
                    .sum();
            BigDecimal amt = entry.getValue().stream()
                    .map(UsageCharge::getAmount)
                    .filter(Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add)
                    .setScale(2, RoundingMode.HALF_UP);
            BigDecimal hrs = BigDecimal.valueOf(mins)
                    .divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP);
            breakdown.put(entry.getKey(),
                    new UsageChargeSummaryDTO.ChargeTypeBreakdown(entry.getValue().size(), mins, hrs, amt));
        }
        summary.setByChargeType(breakdown);
        return summary;
    }

    private Specification<UsageCharge> buildSpec(
            Long userId,
            Long institutionId,
            LocalDate fromDate,
            LocalDate toDate,
            Long equipmentId,
            Long departmentId,
            ChargeType chargeType,
            ChargeStatus chargeStatus,
            String search) {

        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (userId != null) {
                predicates.add(cb.equal(root.get("user").get("id"), userId));
            }
            if (institutionId != null) {
                predicates.add(cb.equal(root.get("institution").get("id"), institutionId));
            }
            if (equipmentId != null) {
                predicates.add(cb.equal(root.get("equipment").get("id"), equipmentId));
            }
            if (departmentId != null) {
                predicates.add(cb.equal(root.get("department").get("id"), departmentId));
            }
            if (chargeType != null) {
                predicates.add(cb.equal(root.get("chargeType"), chargeType));
            }
            if (chargeStatus != null) {
                predicates.add(cb.equal(root.get("chargeStatus"), chargeStatus));
            }
            if (fromDate != null) {
                LocalDateTime utcStart = fromDate.atStartOfDay(platformTimeZone)
                        .withZoneSameInstant(ZoneOffset.UTC)
                        .toLocalDateTime();
                predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), utcStart));
            }
            if (toDate != null) {
                LocalDateTime utcEndExclusive = toDate.plusDays(1).atStartOfDay(platformTimeZone)
                        .withZoneSameInstant(ZoneOffset.UTC)
                        .toLocalDateTime();
                predicates.add(cb.lessThan(root.get("createdAt"), utcEndExclusive));
            }
            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
                Join<UsageCharge, Equipment> eqJoin = root.join("equipment", JoinType.LEFT);
                Join<UsageCharge, User> userJoin = root.join("user", JoinType.LEFT);
                Join<UsageCharge, Department> deptJoin = root.join("department", JoinType.LEFT);
                predicates.add(cb.or(
                        cb.like(cb.lower(cb.coalesce(eqJoin.get("name"), "")), pattern),
                        cb.like(cb.lower(cb.coalesce(eqJoin.get("assetTag"), "")), pattern),
                        cb.like(cb.lower(cb.coalesce(userJoin.get("fullName"), "")), pattern),
                        cb.like(cb.lower(cb.coalesce(deptJoin.get("name"), "")), pattern)
                ));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    private void validateDateRange(LocalDate fromDate, LocalDate toDate) {
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw new IllegalArgumentException("fromDate cannot be after toDate");
        }
    }

    private Pageable createPageable(int page, int size, String sortBy, String sortDir) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 100);
        String field = (sortBy != null && ALLOWED_SORT_FIELDS.contains(sortBy)) ? sortBy : "createdAt";
        Sort.Direction dir = "asc".equalsIgnoreCase(sortDir) ? Sort.Direction.ASC : Sort.Direction.DESC;
        return PageRequest.of(safePage, safeSize, Sort.by(dir, field));
    }

    private Map<Long, Invoice> loadInvoiceMap(List<UsageCharge> charges) {
        if (charges == null || charges.isEmpty()) {
            return Collections.emptyMap();
        }
        List<Long> ids = charges.stream().map(UsageCharge::getId).toList();
        Map<Long, Invoice> map = new HashMap<>();
        for (InvoiceCharge ic : invoiceChargeRepository.findByUsageCharge_IdIn(ids)) {
            if (ic.getUsageCharge() != null && ic.getInvoice() != null) {
                map.putIfAbsent(ic.getUsageCharge().getId(), ic.getInvoice());
            }
        }
        return map;
    }

    // =========================
    // BACKWARD-COMPATIBLE READERS
    // =========================
    @Transactional(readOnly = true)
    public Page<UsageChargeDTO> getUserCharges(Long userId, Pageable pageable) {
        Page<UsageCharge> results = usageChargeRepository.findByUserId(userId, pageable);
        Map<Long, Invoice> invoiceMap = loadInvoiceMap(results.getContent());
        return results.map(c -> convertToDTO(c, invoiceMap.get(c.getId())));
    }

    @Transactional(readOnly = true)
    public Page<UsageChargeDTO> getInstitutionCharges(Long institutionId, Pageable pageable) {
        Page<UsageCharge> results = usageChargeRepository.findByInstitutionId(institutionId, pageable);
        Map<Long, Invoice> invoiceMap = loadInvoiceMap(results.getContent());
        return results.map(c -> convertToDTO(c, invoiceMap.get(c.getId())));
    }

    @Transactional(readOnly = true)
    public Page<UsageChargeDTO> getInstitutionChargesByType(
            Long institutionId, ChargeType chargeType, Pageable pageable) {
        Page<UsageCharge> results = usageChargeRepository.findByInstitutionIdAndChargeType(institutionId, chargeType, pageable);
        Map<Long, Invoice> invoiceMap = loadInvoiceMap(results.getContent());
        return results.map(c -> convertToDTO(c, invoiceMap.get(c.getId())));
    }

    @Transactional(readOnly = true)
    public Page<UsageChargeDTO> getInstitutionChargesByStatus(
            Long institutionId, ChargeStatus chargeStatus, Pageable pageable) {
        Page<UsageCharge> results = usageChargeRepository.findByInstitutionIdAndChargeStatus(institutionId, chargeStatus, pageable);
        Map<Long, Invoice> invoiceMap = loadInvoiceMap(results.getContent());
        return results.map(c -> convertToDTO(c, invoiceMap.get(c.getId())));
    }

    @Transactional(readOnly = true)
    public Page<UsageChargeDTO> getInstitutionChargesByTypeAndStatus(
            Long institutionId, ChargeType chargeType, ChargeStatus chargeStatus, Pageable pageable) {
        Page<UsageCharge> results = usageChargeRepository.findByInstitutionIdAndChargeTypeAndChargeStatus(
                institutionId, chargeType, chargeStatus, pageable);
        Map<Long, Invoice> invoiceMap = loadInvoiceMap(results.getContent());
        return results.map(c -> convertToDTO(c, invoiceMap.get(c.getId())));
    }

    public UsageChargeDTO convertToDTO(UsageCharge charge, Invoice linkedInvoice) {
        UsageChargeDTO dto = new UsageChargeDTO();
        dto.setId(charge.getId());

        if (charge.getBooking() != null) {
            dto.setBookingId(charge.getBooking().getId());
        }
        if (charge.getUsageLog() != null) {
            dto.setUsageLogId(charge.getUsageLog().getId());
        }
        if (charge.getSharingAgreement() != null) {
            dto.setSharingAgreementId(charge.getSharingAgreement().getId());
        }
        if (charge.getEquipment() != null) {
            dto.setEquipmentId(charge.getEquipment().getId());
            dto.setEquipmentName(charge.getEquipment().getName());
            dto.setAssetTag(charge.getEquipment().getAssetTag());
        }
        if (charge.getUser() != null) {
            dto.setUserId(charge.getUser().getId());
            dto.setUserName(charge.getUser().getFullName());
        }
        if (charge.getInstitution() != null) {
            dto.setInstitutionId(charge.getInstitution().getId());
            dto.setInstitutionName(charge.getInstitution().getName());
        }
        if (charge.getUserInstitution() != null) {
            dto.setUserInstitutionId(charge.getUserInstitution().getId());
            dto.setUserInstitutionName(charge.getUserInstitution().getName());
        }
        if (charge.getDepartment() != null) {
            dto.setDepartmentId(charge.getDepartment().getId());
            dto.setDepartmentName(charge.getDepartment().getName());
        }
        if (linkedInvoice != null) {
            dto.setInvoiceId(linkedInvoice.getId());
            dto.setInvoiceNumber(linkedInvoice.getInvoiceNumber());
        }

        dto.setChargeType(charge.getChargeType() != null ? charge.getChargeType().name() : null);
        dto.setChargeStatus(charge.getChargeStatus() != null ? charge.getChargeStatus().name() : null);
        dto.setActualUsageMinutes(charge.getActualUsageMinutes());

        double hours = charge.getActualUsageMinutes() != null
                ? charge.getActualUsageMinutes() / 60.0
                : 0.0;
        dto.setUsageHours(Math.round(hours * 100.0) / 100.0);

        dto.setHourlyRate(charge.getHourlyRate());
        dto.setAmount(charge.getAmount());
        dto.setCurrency(charge.getCurrency());

        LocalDate chargeDate = charge.getChargeDate();
        if (chargeDate == null && charge.getCreatedAt() != null) {
            chargeDate = charge.getCreatedAt().atZone(ZoneOffset.UTC)
                    .withZoneSameInstant(platformTimeZone).toLocalDate();
        }
        dto.setChargeDate(chargeDate);
        dto.setChargePeriod(charge.getChargePeriod());
        if (charge.getCreatedAt() != null) {
            dto.setCreatedAt(charge.getCreatedAt().atZone(ZoneOffset.UTC)
                    .withZoneSameInstant(platformTimeZone).toLocalDateTime());
        }
        return dto;
    }
}
