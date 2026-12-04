
package com.labresource.platform.repository;

import com.labresource.platform.entity.Equipment;
import com.labresource.platform.entity.EquipmentAccessGrant;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface EquipmentAccessGrantRepository
        extends JpaRepository<EquipmentAccessGrant, Long> {

    Optional<EquipmentAccessGrant> findByAgreementId(Long agreementId);

    List<EquipmentAccessGrant> findByPartnerInstitutionIdAndActiveTrue(
            Long institutionId
    );

    List<EquipmentAccessGrant> findByEquipmentIdAndActiveTrue(
            Long equipmentId
    );

    boolean existsByEquipmentIdAndPartnerInstitutionIdAndActiveTrue(
            Long equipmentId,
            Long institutionId
    );

    Optional<EquipmentAccessGrant>
    findFirstByEquipmentIdAndPartnerInstitutionIdAndActiveTrue(
            Long equipmentId,
            Long institutionId
    );

    @Query("""
        SELECT DISTINCT g.equipment.id
        FROM EquipmentAccessGrant g
        JOIN g.agreement a
        JOIN a.equipmentSharing es
        WHERE g.partnerInstitution.id = :institutionId
          AND g.active = true
          AND g.validFrom <= :today
          AND g.validUntil >= :today
          AND a.status = com.labresource.platform.entity.AgreementStatus.APPROVED
          AND a.startDate <= :today
          AND a.endDate >= :today
          AND es.status = com.labresource.platform.entity.SharingStatus.ACTIVE
          AND es.startDate <= :today
          AND es.endDate >= :today
    """)
    List<Long> findActiveGrantedEquipmentIdsForInstitution(
            @Param("institutionId") Long institutionId,
            @Param("today") LocalDate today
    );

    @Query("""
        SELECT DISTINCT e
        FROM EquipmentAccessGrant g
        JOIN g.equipment e
        JOIN FETCH e.category
        JOIN FETCH e.department d
        JOIN FETCH d.institution
        JOIN g.agreement a
        JOIN a.equipmentSharing es
        WHERE g.partnerInstitution.id = :institutionId
          AND g.active = true
          AND g.validFrom <= :today
          AND g.validUntil >= :today
          AND a.status = com.labresource.platform.entity.AgreementStatus.APPROVED
          AND a.startDate <= :today
          AND a.endDate >= :today
          AND es.status = com.labresource.platform.entity.SharingStatus.ACTIVE
          AND es.startDate <= :today
          AND es.endDate >= :today
    """)
    List<Equipment> findActiveGrantedEquipmentForInstitution(
            @Param("institutionId") Long institutionId,
            @Param("today") LocalDate today
    );
}
