
package com.labresource.platform.repository;

import com.labresource.platform.entity.SharingAccessRequest;
import com.labresource.platform.entity.SharingAccessRequestStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface SharingAccessRequestRepository
        extends JpaRepository<SharingAccessRequest, Long> {

    List<SharingAccessRequest> findByRequestingInstitutionId(Long institutionId);

    List<SharingAccessRequest> findByEquipmentSharingId(Long equipmentSharingId);

    List<SharingAccessRequest> findByStatus(
            SharingAccessRequestStatus status
    );


    List<SharingAccessRequest> findByEquipmentSharingInstitutionId(Long institutionId);


    boolean existsByEquipmentSharingIdAndRequestingInstitutionIdAndStatus(
            Long equipmentSharingId,
            Long institutionId,
            SharingAccessRequestStatus status
    );

    @Query("""
        SELECT r
        FROM SharingAccessRequest r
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
    List<SharingAccessRequest> findRelatedToDepartment(@Param("departmentId") Long departmentId);
}
