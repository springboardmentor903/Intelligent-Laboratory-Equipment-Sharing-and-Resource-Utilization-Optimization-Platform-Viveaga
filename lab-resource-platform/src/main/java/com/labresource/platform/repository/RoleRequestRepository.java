package com.labresource.platform.repository;

import com.labresource.platform.entity.Role;
import com.labresource.platform.entity.RoleRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface RoleRequestRepository
        extends JpaRepository<RoleRequest, Long> {

    List<RoleRequest> findByStatus(String status);

    @Query("""
        SELECT r
        FROM RoleRequest r
        JOIN FETCH r.user u
        LEFT JOIN FETCH u.institution
        LEFT JOIN FETCH u.department
        WHERE r.status = :status
          AND r.requestedRole = :role
          AND u.institution.id = :institutionId
        ORDER BY r.createdAt DESC, r.id DESC
    """)
    List<RoleRequest> findByInstitutionAndRequestedRoleAndStatus(
            @Param("institutionId") Long institutionId,
            @Param("role") Role role,
            @Param("status") String status
    );
}