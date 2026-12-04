package com.labresource.platform.service;

import com.labresource.platform.config.DashboardProperties;
import com.labresource.platform.dto.DepartmentUtilizationDTO;
import com.labresource.platform.entity.Department;
import com.labresource.platform.entity.Equipment;
import com.labresource.platform.entity.Institution;
import com.labresource.platform.entity.UtilizationSnapshot;
import com.labresource.platform.repository.DepartmentRepository;
import com.labresource.platform.repository.EquipmentRepository;
import com.labresource.platform.repository.InstitutionRepository;
import com.labresource.platform.repository.UtilizationSnapshotRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class UtilizationSnapshotService {

    private static final Logger log = LoggerFactory.getLogger(UtilizationSnapshotService.class);

    private final InstitutionRepository institutionRepository;
    private final DepartmentRepository departmentRepository;
    private final EquipmentRepository equipmentRepository;
    private final UtilizationSnapshotRepository snapshotRepository;
    private final UtilizationService utilizationService;
    private final DashboardProperties dashboardProperties;
    private final ZoneId platformTimeZone;

    public UtilizationSnapshotService(
            InstitutionRepository institutionRepository,
            DepartmentRepository departmentRepository,
            EquipmentRepository equipmentRepository,
            UtilizationSnapshotRepository snapshotRepository,
            UtilizationService utilizationService,
            DashboardProperties dashboardProperties,
            ZoneId platformTimeZone) {
        this.institutionRepository = institutionRepository;
        this.departmentRepository = departmentRepository;
        this.equipmentRepository = equipmentRepository;
        this.snapshotRepository = snapshotRepository;
        this.utilizationService = utilizationService;
        this.dashboardProperties = dashboardProperties;
        this.platformTimeZone = platformTimeZone;
    }

    @Scheduled(cron = "0 15 1 * * *", zone = "Asia/Kolkata")
    @Transactional
    public void captureDailySnapshots() {
        LocalDate snapshotDate = LocalDate.now(platformTimeZone).minusDays(1);
        for (Institution institution : institutionRepository.findAll()) {
            try {
                captureSnapshotForInstitution(institution, snapshotDate);
            } catch (Exception ex) {
                log.error("Failed to capture utilization snapshot for institution {}: {}",
                        institution.getId(), ex.getMessage(), ex);
            }
        }
    }

    @Transactional
    public void captureSnapshotForInstitution(Institution institution, LocalDate snapshotDate) {
        if (institution == null || institution.getId() == null || snapshotDate == null) {
            return;
        }
        Long institutionId = institution.getId();
        List<Equipment> instEquipment = equipmentRepository
                .findByDepartment_Institution_IdOrderByNameAsc(institutionId);
        List<Department> departments = departmentRepository.findByInstitution_Id(institutionId);

        Map<Long, DepartmentUtilizationDTO> deptUtils = utilizationService
                .calculateDepartmentUtilizationForEquipment(instEquipment, snapshotDate, snapshotDate)
                .stream()
                .collect(Collectors.toMap(DepartmentUtilizationDTO::getDepartmentId, d -> d));

        String yearMonth = YearMonth.from(snapshotDate).toString();
        BigDecimal defaultTarget = dashboardProperties.getDefaultTargetUtilization();

        for (Department dept : departments) {
            DepartmentUtilizationDTO util = deptUtils.get(dept.getId());
            BigDecimal used = util != null && util.getActualUsageHours() != null ? util.getActualUsageHours() : BigDecimal.ZERO;
            BigDecimal available = util != null && util.getAvailableHours() != null ? util.getAvailableHours() : BigDecimal.ZERO;
            BigDecimal pct = util != null && util.getUtilizationPercentage() != null
                    ? util.getUtilizationPercentage() : BigDecimal.ZERO;
            BigDecimal target = dept.getTargetUtilization() != null ? dept.getTargetUtilization() : defaultTarget;

            UtilizationSnapshot snapshot = snapshotRepository
                    .findByInstitution_IdAndDepartment_IdAndSnapshotDate(institutionId, dept.getId(), snapshotDate)
                    .orElseGet(UtilizationSnapshot::new);
            snapshot.setInstitution(institution);
            snapshot.setDepartment(dept);
            snapshot.setSnapshotDate(snapshotDate);
            snapshot.setYearMonth(yearMonth);
            snapshot.setUsedHours(used.setScale(2, RoundingMode.HALF_UP));
            snapshot.setAvailableHours(available.setScale(2, RoundingMode.HALF_UP));
            snapshot.setUtilizationPercentage(pct.setScale(2, RoundingMode.HALF_UP));
            snapshot.setTargetPercentage(target.setScale(2, RoundingMode.HALF_UP));
            snapshotRepository.save(snapshot);
        }
    }
}
