
package com.labresource.platform.repository;

import com.labresource.platform.entity.InstitutionSharingRequest;
import com.labresource.platform.entity.AgreementStatus;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface InstitutionSharingRequestRepository
        extends JpaRepository<InstitutionSharingRequest, Long> {

    List<InstitutionSharingRequest>
    findByRequestingInstitutionId(Long institutionId);

    List<InstitutionSharingRequest>
    findByEquipmentSharingInstitutionId(Long institutionId);

    List<InstitutionSharingRequest>
    findByStatus(AgreementStatus status);

    boolean existsByEquipmentSharingIdAndRequestingInstitutionIdAndStatus(
            Long equipmentSharingId,
            Long institutionId,
            AgreementStatus status
    );

    @Query("""
        SELECT r
        FROM InstitutionSharingRequest r
        JOIN FETCH r.equipmentSharing es
        JOIN FETCH es.equipment e
        JOIN FETCH e.department ed
        JOIN FETCH es.institution ownerInst
        JOIN FETCH r.requestingInstitution reqInst
        JOIN FETCH r.requestedBy reqUser
        LEFT JOIN FETCH reqUser.department reqDept
        WHERE ed.id = :departmentId
           OR reqDept.id = :departmentId
        ORDER BY r.requestedAt DESC, r.id DESC
    """)
    List<InstitutionSharingRequest> findRelatedToDepartment(@Param("departmentId") Long departmentId);
}
