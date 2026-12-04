
package com.labresource.platform.repository;

import com.labresource.platform.entity.ServiceLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ServiceLogRepository extends JpaRepository<ServiceLog, Long> {

    @Query("""
        SELECT sl
        FROM ServiceLog sl
        JOIN FETCH sl.workOrder
        JOIN FETCH sl.performedBy
        WHERE sl.workOrder.id = :workOrderId
        ORDER BY sl.createdAt DESC
    """)
    List<ServiceLog> findServiceLogsWithDetails(
            @Param("workOrderId") Long workOrderId
    );

    List<ServiceLog> findByPerformedBy_IdOrderByCreatedAtDesc(Long userId);
}
