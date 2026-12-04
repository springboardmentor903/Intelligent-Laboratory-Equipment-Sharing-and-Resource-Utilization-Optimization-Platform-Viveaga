
package com.labresource.platform.repository;

import com.labresource.platform.entity.WorkOrder;
import com.labresource.platform.entity.WorkOrderStatus;
import com.labresource.platform.entity.WorkOrderType;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface WorkOrderRepository
        extends JpaRepository<WorkOrder, Long>,
        JpaSpecificationExecutor<WorkOrder> {

    Optional<WorkOrder> findByWorkOrderNumber(String workOrderNumber);

    @Query("""
        SELECT w.workOrderNumber
        FROM WorkOrder w
        WHERE w.workOrderNumber LIKE :prefixPattern
        ORDER BY w.workOrderNumber DESC
    """)
    List<String> findWorkOrderNumbersByPrefix(@Param("prefixPattern") String prefixPattern);

    @Override
    @EntityGraph(attributePaths = {
            "equipment",
            "equipment.department",
            "equipment.department.institution",
            "assignedTechnician",
            "createdBy",
            "maintenanceRequest",
            "preventiveSchedule"
    })
    Page<WorkOrder> findAll(Specification<WorkOrder> spec, Pageable pageable);

    @EntityGraph(attributePaths = {
            "equipment",
            "equipment.department",
            "equipment.department.institution",
            "assignedTechnician",
            "createdBy",
            "maintenanceRequest",
            "preventiveSchedule"
    })
    Optional<WorkOrder> findDetailedById(Long id);

    // FIX: Fetch relationships required by DTO mapping
    @EntityGraph(attributePaths = {
            "equipment",
            "equipment.department",
            "assignedTechnician",
            "createdBy",
            "maintenanceRequest",
            "preventiveSchedule"
    })
    List<WorkOrder> findAll();

    @EntityGraph(attributePaths = {
            "equipment",
            "equipment.department",
            "assignedTechnician",
            "createdBy",
            "maintenanceRequest",
            "preventiveSchedule"
    })
    List<WorkOrder> findByEquipment_IdOrderByCreatedAtDesc(Long equipmentId);

    @EntityGraph(attributePaths = {
            "equipment",
            "equipment.department",
            "assignedTechnician",
            "createdBy",
            "maintenanceRequest",
            "preventiveSchedule"
    })
    List<WorkOrder> findByAssignedTechnician_IdOrderByCreatedAtDesc(
            Long technicianId);

    @EntityGraph(attributePaths = {
            "equipment",
            "equipment.department",
            "assignedTechnician",
            "createdBy",
            "maintenanceRequest",
            "preventiveSchedule"
    })
    List<WorkOrder> findByStatusOrderByCreatedAtDesc(
            WorkOrderStatus status);

    @EntityGraph(attributePaths = {
            "equipment",
            "equipment.department",
            "equipment.category",
            "assignedTechnician",
            "createdBy"
    })
    List<WorkOrder>
    findByEquipment_Department_Institution_IdOrderByCreatedAtDesc(
            Long institutionId);

    Optional<WorkOrder> findFirstByEquipment_IdAndStatusOrderByActualStartAtDesc(
            Long equipmentId,
            WorkOrderStatus status);

    List<WorkOrder> findByPreventiveSchedule_IdOrderByCreatedAtDesc(Long scheduleId);

    boolean existsByEquipment_IdAndTypeAndStatusIn(
            Long equipmentId,
            WorkOrderType type,
            Collection<WorkOrderStatus> statuses);

    @EntityGraph(attributePaths = {"equipment", "equipment.department"})
    List<WorkOrder> findByEquipment_Department_Institution_IdAndTypeAndStatusIn(
            Long institutionId,
            WorkOrderType type,
            Collection<WorkOrderStatus> statuses);

    @EntityGraph(attributePaths = {"equipment", "equipment.department"})
    List<WorkOrder> findByAssignedTechnician_IdInAndStatusInOrderByScheduledDateAscCreatedAtDesc(
            Collection<Long> technicianIds,
            Collection<WorkOrderStatus> statuses);

    @Query("""
        SELECT w.assignedTechnician.id, w.status, COUNT(w), MIN(w.scheduledDate)
        FROM WorkOrder w
        WHERE w.assignedTechnician.id IN :technicianIds
        GROUP BY w.assignedTechnician.id, w.status
    """)
    List<Object[]> countGroupedByTechnicianAndStatus(
            @Param("technicianIds") Collection<Long> technicianIds);

    @Query("""
        SELECT w.assignedTechnician.id, COUNT(w)
        FROM WorkOrder w
        WHERE w.assignedTechnician.id IN :technicianIds
          AND w.status IN :activeStatuses
          AND w.scheduledDate IS NOT NULL
          AND w.scheduledDate < :today
        GROUP BY w.assignedTechnician.id
    """)
    List<Object[]> countOverdueGroupedByTechnician(
            @Param("technicianIds") Collection<Long> technicianIds,
            @Param("activeStatuses") Collection<WorkOrderStatus> activeStatuses,
            @Param("today") java.time.LocalDate today);

    boolean existsByMaintenanceRequest_Id(Long maintenanceRequestId);

    boolean existsByEquipment_IdAndStatus(
            Long equipmentId,
            WorkOrderStatus status);

    boolean existsByPreventiveSchedule_IdAndStatusIn(
            Long scheduleId,
            List<WorkOrderStatus> statuses);

    Optional<WorkOrder> findByMaintenanceRequest_Id(Long maintenanceRequestId);

    boolean existsByEquipment_IdAndStatusAndIdNot(
            Long equipmentId,
            WorkOrderStatus status,
            Long id
    );

    @Query("""
        SELECT w.status, COUNT(w)
        FROM WorkOrder w
        WHERE w.equipment.id IN :equipmentIds
          AND w.status IN :statuses
        GROUP BY w.status
    """)
    List<Object[]> countGroupedByStatusForEquipmentIds(
            @Param("equipmentIds") Collection<Long> equipmentIds,
            @Param("statuses") Collection<WorkOrderStatus> statuses
    );

    @EntityGraph(attributePaths = {"equipment", "equipment.department", "assignedTechnician"})
    List<WorkOrder> findByEquipment_IdInAndStatusInOrderByScheduledDateAscCreatedAtDesc(
            Collection<Long> equipmentIds,
            Collection<WorkOrderStatus> statuses
    );

    @Query("""
        SELECT w.equipment.id, COUNT(w)
        FROM WorkOrder w
        WHERE w.equipment.department.institution.id = :institutionId
        GROUP BY w.equipment.id
    """)
    List<Object[]> countTotalWorkOrdersByEquipmentForInstitution(@Param("institutionId") Long institutionId);

    @Query("""
        SELECT w.equipment.id, COUNT(w), COALESCE(SUM(w.actualCost), 0)
        FROM WorkOrder w
        WHERE w.equipment.department.institution.id = :institutionId
          AND w.status = com.labresource.platform.entity.WorkOrderStatus.COMPLETED
        GROUP BY w.equipment.id
    """)
    List<Object[]> sumCompletedMaintenanceCostByEquipmentForInstitution(@Param("institutionId") Long institutionId);

    @Query("""
        SELECT w.equipment.id, COALESCE(SUM(w.actualCost), 0)
        FROM WorkOrder w
        WHERE w.equipment.department.institution.id = :institutionId
          AND w.status = com.labresource.platform.entity.WorkOrderStatus.COMPLETED
          AND COALESCE(w.actualEndAt, w.createdAt) >= :sinceUtc
        GROUP BY w.equipment.id
    """)
    List<Object[]> sumCompletedMaintenanceCostByEquipmentSince(
            @Param("institutionId") Long institutionId,
            @Param("sinceUtc") LocalDateTime sinceUtc
    );

    @Query("""
        SELECT w
        FROM WorkOrder w
        JOIN FETCH w.equipment e
        WHERE e.department.institution.id = :institutionId
          AND w.downtimeStartAt IS NOT NULL
    """)
    List<WorkOrder> findDowntimeWorkOrdersForInstitution(@Param("institutionId") Long institutionId);
}
