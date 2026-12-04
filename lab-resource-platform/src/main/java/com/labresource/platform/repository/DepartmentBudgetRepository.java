
package com.labresource.platform.repository;

import com.labresource.platform.entity.DepartmentBudget;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface DepartmentBudgetRepository
        extends JpaRepository<DepartmentBudget, Long> {

    List<DepartmentBudget> findByDepartment_Institution_IdAndFiscalYear(
            Long institutionId,
            Integer fiscalYear
    );

    Optional<DepartmentBudget> findByDepartment_IdAndFiscalYear(
            Long departmentId,
            Integer fiscalYear
    );
}
