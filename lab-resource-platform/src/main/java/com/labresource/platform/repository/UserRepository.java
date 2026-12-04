package com.labresource.platform.repository;

import com.labresource.platform.entity.User;
import com.labresource.platform.entity.Role;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    @EntityGraph(attributePaths = {"institution", "department"})
    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    long countByInstitution_IdAndRole(Long institutionId, Role role);

    // Find the global System Administrator
    Optional<User> findFirstByRoleOrderByIdAsc(Role role);

    // Find the Institution Administrator of a particular institution
    Optional<User> findFirstByInstitution_IdAndRoleOrderByIdAsc(
            Long institutionId,
            Role role
    );
    List<User> findByRoleAndInstitution_Id(Role role, Long institutionId);

    List<User> findByInstitution_IdAndRoleInOrderByIdAsc(Long institutionId, List<Role> roles);

    @EntityGraph(attributePaths = {"institution", "department"})
    List<User> findByInstitution_IdOrderByIdAsc(Long institutionId);

    @Query("""
        SELECT u.active, COUNT(u)
        FROM User u
        WHERE u.institution.id = :institutionId
        GROUP BY u.active
    """)
    List<Object[]> countGroupedByActiveForInstitution(@Param("institutionId") Long institutionId);
}