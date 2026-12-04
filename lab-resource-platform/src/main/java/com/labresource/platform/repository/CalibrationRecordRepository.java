
package com.labresource.platform.repository;

import com.labresource.platform.entity.CalibrationRecord;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface CalibrationRecordRepository
        extends JpaRepository<CalibrationRecord, Long> {

    List<CalibrationRecord> findByEquipment_Id(Long equipmentId);

    @EntityGraph(attributePaths = {"equipment", "equipment.department", "workOrder", "certificateFile"})
    List<CalibrationRecord> findByEquipment_IdOrderByCalibrationDateDescIdDesc(Long equipmentId);

    @EntityGraph(attributePaths = {"equipment", "equipment.department", "certificateFile"})
    List<CalibrationRecord> findByEquipment_Department_Institution_IdOrderByCalibrationDateDescIdDesc(
            Long institutionId
    );

    @EntityGraph(attributePaths = {"equipment", "certificateFile"})
    List<CalibrationRecord> findByEquipment_IdInOrderByCalibrationDateDescIdDesc(
            Collection<Long> equipmentIds
    );

    Optional<CalibrationRecord> findFirstByWorkOrder_Id(Long workOrderId);

    List<CalibrationRecord> findByNextDueDateBefore(LocalDate date);
}
