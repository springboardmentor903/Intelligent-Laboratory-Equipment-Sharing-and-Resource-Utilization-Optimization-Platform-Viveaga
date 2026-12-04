package com.labresource.platform.repository;

import com.labresource.platform.entity.UtilizationSnapshot;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface UtilizationSnapshotRepository extends JpaRepository<UtilizationSnapshot, Long> {

    @Query("""
        SELECT MAX(s.snapshotDate)
        FROM UtilizationSnapshot s
        WHERE s.institution.id = :institutionId
    """)
    Optional<LocalDate> findMaxSnapshotDateByInstitutionId(@Param("institutionId") Long institutionId);

    @Query("""
        SELECT s.yearMonth,
               COALESCE(SUM(s.usedHours), 0),
               COALESCE(SUM(s.availableHours), 0),
               AVG(s.targetPercentage),
               MAX(s.snapshotDate)
        FROM UtilizationSnapshot s
        WHERE s.institution.id = :institutionId
          AND s.snapshotDate >= :fromDate
        GROUP BY s.yearMonth
        ORDER BY s.yearMonth ASC
    """)
    List<Object[]> findMonthlyTrendsByInstitutionSince(
            @Param("institutionId") Long institutionId,
            @Param("fromDate") LocalDate fromDate
    );

    @Query("""
        SELECT s
        FROM UtilizationSnapshot s
        WHERE s.institution.id = :institutionId
          AND s.department IS NULL
          AND s.snapshotDate = :snapshotDate
    """)
    Optional<UtilizationSnapshot> findInstitutionLevelSnapshot(
            @Param("institutionId") Long institutionId,
            @Param("snapshotDate") LocalDate snapshotDate
    );

    Optional<UtilizationSnapshot> findByInstitution_IdAndDepartment_IdAndSnapshotDate(
            Long institutionId,
            Long departmentId,
            LocalDate snapshotDate
    );
}
