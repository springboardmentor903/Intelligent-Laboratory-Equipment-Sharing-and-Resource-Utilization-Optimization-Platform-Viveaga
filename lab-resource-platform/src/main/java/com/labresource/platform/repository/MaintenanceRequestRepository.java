package com.labresource.platform.repository;

import com.labresource.platform.entity.MaintenanceRequest;
import com.labresource.platform.entity.MaintenanceRequestStatus;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;

public interface MaintenanceRequestRepository
        extends JpaRepository<MaintenanceRequest, Long>,
        JpaSpecificationExecutor<MaintenanceRequest> {

    @Override
    @EntityGraph(attributePaths = {
            "equipment",
            "equipment.department",
            "requester",
            "reviewedBy"
    })
    Page<MaintenanceRequest> findAll(Specification<MaintenanceRequest> spec, Pageable pageable);

    // Find requests submitted by a particular user.
    List<MaintenanceRequest> findByRequester_IdOrderByCreatedAtDesc(
            Long requesterId
    );

    // Find requests for a particular equipment.
    List<MaintenanceRequest> findByEquipment_IdOrderByCreatedAtDesc(
            Long equipmentId
    );

    // Find requests by status.
    List<MaintenanceRequest> findByStatusOrderByCreatedAtDesc(
            MaintenanceRequestStatus status
    );

    // Find requests belonging to an institution.
    List<MaintenanceRequest>
    findByEquipment_Department_Institution_IdOrderByCreatedAtDesc(
            Long institutionId
    );

    // Check whether a pending request exists for equipment.
    boolean existsByEquipment_IdAndStatus(
            Long equipmentId,
            MaintenanceRequestStatus status
    );
}