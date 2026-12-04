
package com.labresource.platform.repository;

import com.labresource.platform.entity.PreventiveMaintenanceSchedule;
import com.labresource.platform.entity.PreventiveMaintenanceScheduleStatus;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface PreventiveMaintenanceScheduleRepository
        extends JpaRepository<PreventiveMaintenanceSchedule, Long> {

    List<PreventiveMaintenanceSchedule>
    findByEquipment_IdOrderByNextDueDateAsc(Long equipmentId);

    List<PreventiveMaintenanceSchedule>
    findByStatusAndNextDueDateLessThanEqual(
            PreventiveMaintenanceScheduleStatus status,
            LocalDate date
    );

    @EntityGraph(attributePaths = {"equipment", "equipment.department", "createdBy"})
    List<PreventiveMaintenanceSchedule>
    findByEquipment_Department_Institution_IdOrderByNextDueDateAsc(
            Long institutionId
    );

    @EntityGraph(attributePaths = {"equipment", "equipment.department", "createdBy"})
    List<PreventiveMaintenanceSchedule>
    findByEquipment_Department_Institution_IdAndStatusOrderByNextDueDateAsc(
            Long institutionId,
            PreventiveMaintenanceScheduleStatus status
    );

    List<PreventiveMaintenanceSchedule>
    findByStatusOrderByNextDueDateAsc(
            PreventiveMaintenanceScheduleStatus status
    );
}
