
package com.labresource.platform.repository;

import com.labresource.platform.entity.MaintenanceRecord;
import com.labresource.platform.entity.MaintenanceStatus;
import com.labresource.platform.entity.MaintenanceType;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public interface MaintenanceRecordRepository
        extends JpaRepository<MaintenanceRecord, Long> {

    List<MaintenanceRecord> findByEquipmentId(Long equipmentId);

    List<MaintenanceRecord> findByStatus(MaintenanceStatus status);

    List<MaintenanceRecord> findByMaintenanceType(MaintenanceType type);

    List<MaintenanceRecord> findByScheduledDateBetween(
            LocalDateTime start,
            LocalDateTime end
    );

    List<MaintenanceRecord> findByEquipmentIdOrderByScheduledDateDesc(
            Long equipmentId
    );

    List<MaintenanceRecord>
    findByStatusAndScheduledDateAfterOrderByScheduledDateAsc(
            MaintenanceStatus status,
            LocalDateTime date
    );

    List<MaintenanceRecord> findByTechnicianNameIgnoreCase(
            String technicianName
    );

    // Check if equipment already has maintenance in progress
    boolean existsByEquipmentIdAndStatusIn(
            Long equipmentId,
            Collection<MaintenanceStatus> statuses
    );

    // Get scheduled and in-progress maintenance for specific equipment
    List<MaintenanceRecord> findByEquipmentIdAndStatusIn(
            Long equipmentId,
            Collection<MaintenanceStatus> statuses
    );
}
