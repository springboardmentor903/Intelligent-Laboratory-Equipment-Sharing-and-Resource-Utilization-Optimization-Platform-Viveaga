package com.labresource.platform.repository;

import com.labresource.platform.entity.ChargeStatus;
import com.labresource.platform.entity.ChargeType;
import com.labresource.platform.entity.UsageCharge;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface UsageChargeRepository extends
        JpaRepository<UsageCharge, Long>,
        JpaSpecificationExecutor<UsageCharge> {

    boolean existsByBookingId(Long bookingId);

    Optional<UsageCharge> findByBookingId(Long bookingId);

    @Override
    @EntityGraph(attributePaths = {
            "booking", "usageLog", "sharingAgreement",
            "equipment", "equipment.department", "equipment.department.institution",
            "user", "institution", "userInstitution", "department"
    })
    Page<UsageCharge> findAll(Specification<UsageCharge> spec, Pageable pageable);

    @Override
    @EntityGraph(attributePaths = {
            "booking", "usageLog", "sharingAgreement",
            "equipment", "equipment.department", "equipment.department.institution",
            "user", "institution", "userInstitution", "department"
    })
    List<UsageCharge> findAll(Specification<UsageCharge> spec);

    @Override
    @EntityGraph(attributePaths = {
            "booking", "usageLog", "sharingAgreement",
            "equipment", "equipment.department", "equipment.department.institution",
            "user", "institution", "userInstitution", "department"
    })
    List<UsageCharge> findAll(Specification<UsageCharge> spec, Sort sort);

    Page<UsageCharge> findByUserId(Long userId, Pageable pageable);

    Page<UsageCharge> findByInstitutionId(Long institutionId, Pageable pageable);

    Page<UsageCharge> findByInstitutionIdAndChargeType(
            Long institutionId,
            ChargeType chargeType,
            Pageable pageable
    );

    Page<UsageCharge> findByInstitutionIdAndChargeStatus(
            Long institutionId,
            ChargeStatus chargeStatus,
            Pageable pageable
    );

    Page<UsageCharge> findByInstitutionIdAndChargeTypeAndChargeStatus(
            Long institutionId,
            ChargeType chargeType,
            ChargeStatus chargeStatus,
            Pageable pageable
    );

    List<UsageCharge> findByDepartment_IdAndCreatedAtBetweenAndChargeStatusNot(
            Long departmentId,
            LocalDateTime startDate,
            LocalDateTime endDate,
            ChargeStatus excludedStatus
    );

    @Query("""
        SELECT uc
        FROM UsageCharge uc
        WHERE uc.department.id = :departmentId
          AND uc.createdAt >= :startDate
          AND uc.createdAt < :endExclusive
          AND uc.chargeStatus <> :excludedStatus
    """)
    List<UsageCharge> findDepartmentChargesInWindow(
            @Param("departmentId") Long departmentId,
            @Param("startDate") LocalDateTime startDate,
            @Param("endExclusive") LocalDateTime endExclusive,
            @Param("excludedStatus") ChargeStatus excludedStatus
    );

    List<UsageCharge> findByChargeStatusAndCreatedAtBetween(
            ChargeStatus chargeStatus,
            LocalDateTime startDate,
            LocalDateTime endDate
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT uc
        FROM UsageCharge uc
        WHERE uc.chargeStatus = :status
          AND uc.institution.id = :issuerInstitutionId
          AND uc.chargeType = :chargeType
          AND uc.createdAt >= :startDateTime
          AND uc.createdAt < :endDateTimeExclusive
        ORDER BY uc.id ASC
    """)
    List<UsageCharge> findEligiblePendingChargesForBillingLocked(
            @Param("status") ChargeStatus status,
            @Param("issuerInstitutionId") Long issuerInstitutionId,
            @Param("chargeType") ChargeType chargeType,
            @Param("startDateTime") LocalDateTime startDateTime,
            @Param("endDateTimeExclusive") LocalDateTime endDateTimeExclusive
    );

    @EntityGraph(attributePaths = {"equipment", "equipment.department", "department", "institution", "userInstitution"})
    List<UsageCharge> findByInstitution_IdOrUserInstitution_Id(Long institutionId, Long userInstitutionId);

    @Query("""
        SELECT COALESCE(SUM(uc.amount), 0)
        FROM UsageCharge uc
        WHERE uc.user.id = :userId
          AND uc.chargeStatus <> :excludedStatus
          AND uc.createdAt >= :startUtc
          AND uc.createdAt < :endUtc
    """)
    BigDecimal sumUserChargesInWindow(
            @Param("userId") Long userId,
            @Param("startUtc") LocalDateTime startUtc,
            @Param("endUtc") LocalDateTime endUtc,
            @Param("excludedStatus") ChargeStatus excludedStatus
    );

    @Query("""
        SELECT uc.equipment.id, COALESCE(SUM(uc.amount), 0)
        FROM UsageCharge uc
        WHERE uc.institution.id = :institutionId
          AND uc.chargeStatus <> :excludedStatus
        GROUP BY uc.equipment.id
    """)
    List<Object[]> sumNonCancelledAmountByEquipmentForInstitution(
            @Param("institutionId") Long institutionId,
            @Param("excludedStatus") ChargeStatus excludedStatus
    );
}
