package com.labresource.platform.repository;

import com.labresource.platform.entity.FileCategory;
import com.labresource.platform.entity.StoredFile;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface StoredFileRepository extends JpaRepository<StoredFile, Long> {

    @EntityGraph(attributePaths = {"institution", "equipment", "workOrder", "calibrationRecord", "uploadedBy"})
    Optional<StoredFile> findDetailedById(Long id);

    @EntityGraph(attributePaths = {"uploadedBy", "equipment", "workOrder"})
    List<StoredFile> findByEquipment_IdOrderByCreatedAtDesc(Long equipmentId);

    @EntityGraph(attributePaths = {"uploadedBy", "equipment", "workOrder"})
    List<StoredFile> findByWorkOrder_IdOrderByCreatedAtDesc(Long workOrderId);

    @EntityGraph(attributePaths = {"uploadedBy", "equipment", "workOrder"})
    List<StoredFile> findByEquipment_IdAndCategoryOrderByCreatedAtDesc(
            Long equipmentId,
            FileCategory category
    );
}
