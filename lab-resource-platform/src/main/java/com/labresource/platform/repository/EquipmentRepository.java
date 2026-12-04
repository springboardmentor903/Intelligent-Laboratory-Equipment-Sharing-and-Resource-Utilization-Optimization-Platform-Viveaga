
package com.labresource.platform.repository;

import com.labresource.platform.entity.Equipment;
import com.labresource.platform.entity.EquipmentStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface EquipmentRepository
        extends JpaRepository<Equipment, Long>,
        JpaSpecificationExecutor<Equipment> {

    Optional<Equipment> findByAssetTag(String assetTag);

    boolean existsByAssetTag(String assetTag);

    long countByDepartment_Institution_Id(Long institutionId);

    @EntityGraph(attributePaths = {"department", "department.institution", "category"})
    List<Equipment> findByDepartment_Institution_IdOrderByNameAsc(Long institutionId);

    @EntityGraph(attributePaths = {"department", "department.institution", "category"})
    List<Equipment> findByDepartment_IdOrderByNameAsc(Long departmentId);

    @EntityGraph(attributePaths = {"department", "department.institution", "category"})
    List<Equipment> findByDepartment_Institution_IdAndStatusOrderByNameAsc(
            Long institutionId,
            EquipmentStatus status
    );

    @EntityGraph(attributePaths = {"department", "department.institution"})
    List<Equipment> findByStatusNotIn(Collection<EquipmentStatus> excludedStatuses);

    @Query("""
        SELECT e.status, COUNT(e)
        FROM Equipment e
        WHERE e.department.institution.id = :institutionId
        GROUP BY e.status
    """)
    List<Object[]> countGroupedByStatusForInstitution(@Param("institutionId") Long institutionId);

    @Query("""
        SELECT e.status, COUNT(e)
        FROM Equipment e
        WHERE e.department.institution.id = :institutionId
           OR e.id IN :grantedEquipmentIds
        GROUP BY e.status
    """)
    List<Object[]> countGroupedByStatusForAccessibleEquipment(
            @Param("institutionId") Long institutionId,
            @Param("grantedEquipmentIds") Collection<Long> grantedEquipmentIds
    );

    @EntityGraph(attributePaths = {"department", "department.institution", "category"})
    @Query("""
        SELECT e
        FROM Equipment e
        WHERE e.status = com.labresource.platform.entity.EquipmentStatus.AVAILABLE
          AND e.category.id IN :categoryIds
          AND (e.department.institution.id = :institutionId OR e.id IN :grantedEquipmentIds)
    """)
    List<Equipment> findAvailableBookableByCategoryIds(
            @Param("institutionId") Long institutionId,
            @Param("grantedEquipmentIds") Collection<Long> grantedEquipmentIds,
            @Param("categoryIds") Collection<Long> categoryIds
    );
}
