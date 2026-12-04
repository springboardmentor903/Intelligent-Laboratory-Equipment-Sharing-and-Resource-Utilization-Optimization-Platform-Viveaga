package com.labresource.platform.service;

import com.labresource.platform.dto.CalibrationCreateDTO;
import com.labresource.platform.dto.CalibrationOverviewDTO;
import com.labresource.platform.dto.CalibrationRecordDTO;
import com.labresource.platform.entity.*;
import com.labresource.platform.repository.*;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class CalibrationService {

    private static final Logger log = LoggerFactory.getLogger(CalibrationService.class);
    private static final int DUE_SOON_DAYS = 30;
    private static final List<WorkOrderStatus> ACTIVE_WO_STATUSES = List.of(
            WorkOrderStatus.OPEN,
            WorkOrderStatus.ASSIGNED,
            WorkOrderStatus.IN_PROGRESS
    );

    private final EquipmentRepository equipmentRepository;
    private final CalibrationRecordRepository calibrationRecordRepository;
    private final WorkOrderRepository workOrderRepository;
    private final ServiceLogRepository serviceLogRepository;
    private final StoredFileRepository storedFileRepository;
    private final UserRepository userRepository;
    private final WorkOrderNumberService workOrderNumberService;
    private final NotificationService notificationService;
    private final ZoneId platformTimeZone;
    private final TransactionTemplate requiresNewTransactionTemplate;

    public CalibrationService(
            EquipmentRepository equipmentRepository,
            CalibrationRecordRepository calibrationRecordRepository,
            WorkOrderRepository workOrderRepository,
            ServiceLogRepository serviceLogRepository,
            StoredFileRepository storedFileRepository,
            UserRepository userRepository,
            WorkOrderNumberService workOrderNumberService,
            NotificationService notificationService,
            ZoneId platformTimeZone,
            PlatformTransactionManager transactionManager) {

        this.equipmentRepository = equipmentRepository;
        this.calibrationRecordRepository = calibrationRecordRepository;
        this.workOrderRepository = workOrderRepository;
        this.serviceLogRepository = serviceLogRepository;
        this.storedFileRepository = storedFileRepository;
        this.userRepository = userRepository;
        this.workOrderNumberService = workOrderNumberService;
        this.notificationService = notificationService;
        this.platformTimeZone = platformTimeZone;
        this.requiresNewTransactionTemplate = new TransactionTemplate(transactionManager);
        this.requiresNewTransactionTemplate.setPropagationBehavior(
                TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @Transactional(readOnly = true)
    public Page<CalibrationOverviewDTO> getInstitutionCalibrationOverview(
            Long userId,
            Long departmentId,
            CalibrationStatus status,
            String keyword,
            int page,
            int size,
            String sortBy,
            String sortDir) {

        if (page < 0 || size < 1 || size > 100) {
            throw new IllegalArgumentException("Page must be >= 0 and size between 1 and 100");
        }

        User user = getUser(userId);
        validateCalibrationReadAccess(user);

        Long institutionId = user.getInstitution().getId();
        Long scopedDepartmentId = resolveScopedDepartmentId(user, departmentId);

        List<CalibrationOverviewDTO> allItems = buildInstitutionOverviewList(institutionId);

        String search = keyword == null ? "" : keyword.trim().toLowerCase(Locale.ROOT);

        List<CalibrationOverviewDTO> filtered = allItems.stream()
                .filter(item -> scopedDepartmentId == null
                        || scopedDepartmentId.equals(item.getDepartmentId()))
                .filter(item -> status == null || item.getCalibrationStatus() == status)
                .filter(item -> search.isEmpty() || matchesKeyword(item, search))
                .sorted(resolveOverviewComparator(sortBy, sortDir))
                .toList();

        int fromIndex = Math.min(page * size, filtered.size());
        int toIndex = Math.min(fromIndex + size, filtered.size());
        List<CalibrationOverviewDTO> pageContent = filtered.subList(fromIndex, toIndex);

        return new PageImpl<>(pageContent, PageRequest.of(page, size), filtered.size());
    }

    @Transactional(readOnly = true)
    public List<CalibrationOverviewDTO> getRenewalReminders(Long userId, Long departmentId) {
        User user = getUser(userId);
        validateCalibrationReadAccess(user);

        Long institutionId = user.getInstitution().getId();
        Long scopedDepartmentId = resolveScopedDepartmentId(user, departmentId);

        return buildInstitutionOverviewList(institutionId).stream()
                .filter(item -> scopedDepartmentId == null
                        || scopedDepartmentId.equals(item.getDepartmentId()))
                .filter(item -> item.getCalibrationStatus() == CalibrationStatus.EXPIRED
                        || item.getCalibrationStatus() == CalibrationStatus.DUE_SOON)
                .sorted(Comparator.comparing(
                        CalibrationOverviewDTO::getDaysUntilDue,
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<CalibrationRecordDTO> getEquipmentCalibrations(Long equipmentId, Long userId) {
        User user = getUser(userId);
        validateCalibrationReadAccess(user);

        Equipment equipment = equipmentRepository.findById(equipmentId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Equipment not found"));
        validateSameInstitution(user, equipment);
        if (user.getRole() == Role.DEPARTMENT_HEAD) {
            if (user.getDepartment() == null
                    || equipment.getDepartment() == null
                    || !user.getDepartment().getId().equals(equipment.getDepartment().getId())) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Department Heads can only view calibration history for their own department");
            }
        }

        LocalDate today = LocalDate.now(platformTimeZone);
        return calibrationRecordRepository
                .findByEquipment_IdOrderByCalibrationDateDescIdDesc(equipmentId)
                .stream()
                .map(record -> toRecordDTO(record, today))
                .toList();
    }

    @Transactional
    public CalibrationRecordDTO recordCalibration(
            Long equipmentId,
            CalibrationCreateDTO dto,
            Long userId) {

        User user = getUser(userId);
        if (user.getRole() != Role.LAB_MANAGER && user.getRole() != Role.LAB_TECHNICIAN) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only Lab Managers and Lab Technicians can record calibrations");
        }

        Equipment equipment = equipmentRepository.findById(equipmentId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Equipment not found"));
        validateSameInstitution(user, equipment);

        if (dto.getNextDueDate().isBefore(dto.getCalibrationDate())) {
            throw new IllegalArgumentException("Next due date cannot be before calibration date");
        }

        CalibrationRecord record = new CalibrationRecord();
        record.setEquipment(equipment);
        record.setCalibrationDate(dto.getCalibrationDate());
        record.setNextDueDate(dto.getNextDueDate());
        record.setCertificateNumber(dto.getCertificateNumber().trim());
        record.setPerformedBy(
                dto.getPerformedBy() == null || dto.getPerformedBy().isBlank()
                        ? user.getFullName()
                        : dto.getPerformedBy().trim()
        );
        record.setResults(dto.getResults().trim());
        record.setNotes(dto.getNotes() == null ? null : dto.getNotes().trim());
        record.setCertificateUrl(dto.getCertificateUrl());

        if (dto.getCertificateFileId() != null) {
            StoredFile storedFile = storedFileRepository.findDetailedById(dto.getCertificateFileId())
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND, "Certificate file not found"));
            if (!storedFile.getInstitution().getId().equals(user.getInstitution().getId())) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN, "Certificate file belongs to another institution");
            }
            record.setCertificateFile(storedFile);
            if (record.getCertificateUrl() == null || record.getCertificateUrl().isBlank()) {
                record.setCertificateUrl("/api/files/" + storedFile.getId() + "/download-link");
            }
        }

        CalibrationRecord saved = calibrationRecordRepository.save(record);

        if (saved.getCertificateFile() != null) {
            StoredFile file = saved.getCertificateFile();
            file.setCalibrationRecord(saved);
            file.setEquipment(equipment);
            storedFileRepository.save(file);
        }

        return toRecordDTO(saved, LocalDate.now(platformTimeZone));
    }

    @Transactional
    public WorkOrder createCalibrationWorkOrder(Long equipmentId, Long managerId) {
        User manager = getUser(managerId);
        if (manager.getRole() != Role.LAB_MANAGER) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only Lab Managers can create calibration work orders");
        }

        Equipment equipment = equipmentRepository.findById(equipmentId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Equipment not found"));
        validateSameInstitution(manager, equipment);

        if (equipment.getStatus() == EquipmentStatus.RETIRED
                || equipment.getStatus() == EquipmentStatus.OUT_OF_SERVICE) {
            throw new IllegalArgumentException(
                    "Cannot create calibration work order for retired or out-of-service equipment");
        }

        boolean activeExists = workOrderRepository.existsByEquipment_IdAndTypeAndStatusIn(
                equipmentId,
                WorkOrderType.CALIBRATION,
                ACTIVE_WO_STATUSES
        );
        if (activeExists) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "An active calibration work order already exists for this equipment");
        }

        LocalDate today = LocalDate.now(platformTimeZone);
        List<CalibrationRecord> records = calibrationRecordRepository
                .findByEquipment_IdOrderByCalibrationDateDescIdDesc(equipmentId);
        CalibrationRecord latest = records.isEmpty() ? null : records.get(0);
        CalibrationStatus calStatus = calculateStatus(latest, today);

        WorkOrder wo = createCalibrationWorkOrderEntity(equipment, manager, latest, calStatus, today,
                "Calibration work order created manually");
        return workOrderRepository.findDetailedById(wo.getId()).orElse(wo);
    }

    // Runs daily at 1:15 AM
    @Scheduled(cron = "0 15 1 * * *", zone = "Asia/Kolkata")
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public void generateDueCalibrationWorkOrders() {
        LocalDate today = LocalDate.now(platformTimeZone);
        List<Equipment> activeEquipment = equipmentRepository.findByStatusNotIn(
                List.of(EquipmentStatus.RETIRED, EquipmentStatus.OUT_OF_SERVICE)
        );
        if (activeEquipment.isEmpty()) {
            return;
        }

        List<Long> equipmentIds = activeEquipment.stream().map(Equipment::getId).toList();
        Map<Long, CalibrationRecord> latestByEquipment = new HashMap<>();
        for (CalibrationRecord rec : calibrationRecordRepository
                .findByEquipment_IdInOrderByCalibrationDateDescIdDesc(equipmentIds)) {
            latestByEquipment.putIfAbsent(rec.getEquipment().getId(), rec);
        }

        for (Equipment eq : activeEquipment) {
            CalibrationRecord latest = latestByEquipment.get(eq.getId());
            CalibrationStatus status = calculateStatus(latest, today);
            if (status != CalibrationStatus.DUE_SOON && status != CalibrationStatus.EXPIRED) {
                continue;
            }
            try {
                requiresNewTransactionTemplate.executeWithoutResult(tx ->
                        processSingleDueCalibration(eq.getId(), today)
                );
            } catch (Exception ex) {
                log.error(
                        "Failed to generate calibration work order for equipment {}: {}",
                        eq.getId(),
                        ex.getMessage(),
                        ex
                );
            }
        }
    }

    private void processSingleDueCalibration(Long equipmentId, LocalDate today) {
        Equipment eq = equipmentRepository.findById(equipmentId).orElse(null);
        if (eq == null
                || eq.getStatus() == EquipmentStatus.RETIRED
                || eq.getStatus() == EquipmentStatus.OUT_OF_SERVICE) {
            return;
        }

        boolean activeExists = workOrderRepository.existsByEquipment_IdAndTypeAndStatusIn(
                equipmentId,
                WorkOrderType.CALIBRATION,
                ACTIVE_WO_STATUSES
        );
        if (activeExists) {
            return;
        }

        List<CalibrationRecord> records = calibrationRecordRepository
                .findByEquipment_IdOrderByCalibrationDateDescIdDesc(equipmentId);
        CalibrationRecord latest = records.isEmpty() ? null : records.get(0);
        CalibrationStatus calStatus = calculateStatus(latest, today);
        if (calStatus != CalibrationStatus.DUE_SOON && calStatus != CalibrationStatus.EXPIRED) {
            return;
        }

        Long institutionId = eq.getDepartment().getInstitution().getId();
        User creator = userRepository
                .findFirstByInstitution_IdAndRoleOrderByIdAsc(institutionId, Role.LAB_MANAGER)
                .or(() -> userRepository.findFirstByInstitution_IdAndRoleOrderByIdAsc(
                        institutionId, Role.INSTITUTION_ADMINISTRATOR))
                .orElse(null);

        if (creator == null) {
            log.warn("No manager or administrator found for institution {} to own scheduled calibration WO",
                    institutionId);
            return;
        }

        createCalibrationWorkOrderEntity(eq, creator, latest, calStatus, today,
                "Calibration work order automatically generated by scheduler");
    }

    private WorkOrder createCalibrationWorkOrderEntity(
            Equipment equipment,
            User creator,
            CalibrationRecord latest,
            CalibrationStatus calStatus,
            LocalDate today,
            String logNotes) {

        WorkOrder wo = new WorkOrder();
        wo.setWorkOrderNumber(workOrderNumberService.generateWorkOrderNumber());
        wo.setEquipment(equipment);
        wo.setCreatedBy(creator);
        wo.setType(WorkOrderType.CALIBRATION);
        wo.setStatus(WorkOrderStatus.OPEN);
        wo.setPriority(calStatus == CalibrationStatus.EXPIRED
                ? MaintenancePriority.HIGH
                : MaintenancePriority.MEDIUM);
        wo.setTitle("Calibration: " + equipment.getName());
        wo.setDescription(latest == null
                ? "Equipment calibration required."
                : "Calibration renewal required (due date: " + latest.getNextDueDate() + ").");
        wo.setScheduledDate(latest != null && latest.getNextDueDate() != null
                ? latest.getNextDueDate()
                : today);

        WorkOrder saved = workOrderRepository.save(wo);

        ServiceLog serviceLog = new ServiceLog();
        serviceLog.setWorkOrder(saved);
        serviceLog.setPerformedBy(creator);
        serviceLog.setAction("CREATED");
        serviceLog.setPreviousStatus(null);
        serviceLog.setNewStatus(WorkOrderStatus.OPEN);
        serviceLog.setNotes(logNotes);
        serviceLogRepository.save(serviceLog);

        if (equipment != null
                && equipment.getDepartment() != null
                && equipment.getDepartment().getInstitution() != null) {
            Long institutionId = equipment.getDepartment().getInstitution().getId();
            List<User> labManagers = notificationService.findInstitutionUsersByRoles(
                    institutionId, List.of(Role.LAB_MANAGER));
            notificationService.notifyUsers(
                    labManagers,
                    NotificationType.CALIBRATION_WO_CREATED,
                    "Calibration work order created: " + equipment.getName(),
                    String.format("Calibration work order %s (%s) created for %s (%s).",
                            saved.getWorkOrderNumber(),
                            calStatus.name(),
                            equipment.getName(),
                            equipment.getAssetTag()),
                    "CALIBRATION",
                    saved.getId()
            );
        }

        return saved;
    }

    @Transactional(readOnly = true)
    public List<CalibrationOverviewDTO> buildInstitutionOverviewList(Long institutionId) {
        LocalDate today = LocalDate.now(platformTimeZone);

        List<Equipment> equipmentList =
                equipmentRepository.findByDepartment_Institution_IdOrderByNameAsc(institutionId);

        Map<Long, CalibrationRecord> latestByEquipment = new HashMap<>();
        for (CalibrationRecord rec : calibrationRecordRepository
                .findByEquipment_Department_Institution_IdOrderByCalibrationDateDescIdDesc(institutionId)) {
            latestByEquipment.putIfAbsent(rec.getEquipment().getId(), rec);
        }

        Map<Long, WorkOrder> activeCalibrationWoByEquipment = new HashMap<>();
        for (WorkOrder wo : workOrderRepository
                .findByEquipment_Department_Institution_IdAndTypeAndStatusIn(
                        institutionId, WorkOrderType.CALIBRATION, ACTIVE_WO_STATUSES)) {
            activeCalibrationWoByEquipment.putIfAbsent(wo.getEquipment().getId(), wo);
        }

        List<CalibrationOverviewDTO> result = new ArrayList<>(equipmentList.size());
        for (Equipment eq : equipmentList) {
            CalibrationRecord latest = latestByEquipment.get(eq.getId());
            WorkOrder activeWo = activeCalibrationWoByEquipment.get(eq.getId());
            CalibrationStatus status = calculateStatus(latest, today);

            CalibrationOverviewDTO dto = new CalibrationOverviewDTO();
            dto.setEquipmentId(eq.getId());
            dto.setEquipmentName(eq.getName());
            dto.setAssetTag(eq.getAssetTag());
            dto.setModel(eq.getModel());
            dto.setManufacturer(eq.getManufacturer());
            dto.setEquipmentStatus(eq.getStatus() != null ? eq.getStatus().name() : null);
            if (eq.getDepartment() != null) {
                dto.setDepartmentId(eq.getDepartment().getId());
                dto.setDepartmentName(eq.getDepartment().getName());
            }

            dto.setCalibrationStatus(status);

            if (latest != null) {
                dto.setLatestRecordId(latest.getId());
                dto.setLatestCalibrationDate(latest.getCalibrationDate());
                dto.setNextDueDate(latest.getNextDueDate());
                if (latest.getNextDueDate() != null) {
                    dto.setDaysUntilDue(ChronoUnit.DAYS.between(today, latest.getNextDueDate()));
                }
                dto.setLatestCertificateNumber(latest.getCertificateNumber());
                dto.setLatestPerformedBy(latest.getPerformedBy());
                dto.setLatestResults(latest.getResults());
                if (latest.getCertificateFile() != null) {
                    dto.setCertificateFileId(latest.getCertificateFile().getId());
                    dto.setCertificateFileName(latest.getCertificateFile().getOriginalFilename());
                }
            }

            if (activeWo != null) {
                dto.setActiveWorkOrderId(activeWo.getId());
                dto.setActiveWorkOrderNumber(activeWo.getWorkOrderNumber());
                dto.setActiveWorkOrderStatus(activeWo.getStatus() != null ? activeWo.getStatus().name() : null);
            }

            result.add(dto);
        }
        return result;
    }

    public CalibrationStatus calculateStatus(CalibrationRecord latest, LocalDate today) {
        if (latest == null || latest.getNextDueDate() == null) {
            return CalibrationStatus.NONE;
        }
        LocalDate due = latest.getNextDueDate();
        if (due.isBefore(today)) {
            return CalibrationStatus.EXPIRED;
        }
        if (!due.isAfter(today.plusDays(DUE_SOON_DAYS))) {
            return CalibrationStatus.DUE_SOON;
        }
        return CalibrationStatus.VALID;
    }

    private CalibrationRecordDTO toRecordDTO(CalibrationRecord record, LocalDate today) {
        CalibrationRecordDTO dto = new CalibrationRecordDTO();
        dto.setId(record.getId());
        if (record.getEquipment() != null) {
            dto.setEquipmentId(record.getEquipment().getId());
            dto.setEquipmentName(record.getEquipment().getName());
            dto.setAssetTag(record.getEquipment().getAssetTag());
        }
        dto.setCalibrationDate(record.getCalibrationDate());
        dto.setNextDueDate(record.getNextDueDate());
        dto.setPerformedBy(record.getPerformedBy());
        dto.setCertificateNumber(record.getCertificateNumber());
        dto.setCertificateUrl(record.getCertificateUrl());
        if (record.getCertificateFile() != null) {
            dto.setCertificateFileId(record.getCertificateFile().getId());
            dto.setCertificateFileName(record.getCertificateFile().getOriginalFilename());
        }
        dto.setResults(record.getResults());
        dto.setNotes(record.getNotes());
        if (record.getWorkOrder() != null) {
            dto.setWorkOrderId(record.getWorkOrder().getId());
            dto.setWorkOrderNumber(record.getWorkOrder().getWorkOrderNumber());
        }
        dto.setCalibrationStatus(calculateStatus(record, today));
        if (record.getNextDueDate() != null) {
            dto.setDaysUntilDue(ChronoUnit.DAYS.between(today, record.getNextDueDate()));
        }
        return dto;
    }

    private boolean matchesKeyword(CalibrationOverviewDTO item, String search) {
        return contains(item.getEquipmentName(), search)
                || contains(item.getAssetTag(), search)
                || contains(item.getModel(), search)
                || contains(item.getDepartmentName(), search)
                || contains(item.getLatestCertificateNumber(), search);
    }

    private boolean contains(String field, String search) {
        return field != null && field.toLowerCase(Locale.ROOT).contains(search);
    }

    private Comparator<CalibrationOverviewDTO> resolveOverviewComparator(String sortBy, String sortDir) {
        boolean asc = !"desc".equalsIgnoreCase(sortDir);
        Comparator<CalibrationOverviewDTO> cmp;
        String key = sortBy == null ? "daysUntilDue" : sortBy;

        cmp = switch (key) {
            case "equipmentName" -> Comparator.comparing(
                    CalibrationOverviewDTO::getEquipmentName,
                    Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER));
            case "departmentName" -> Comparator.comparing(
                    CalibrationOverviewDTO::getDepartmentName,
                    Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER));
            case "latestCalibrationDate" -> Comparator.comparing(
                    CalibrationOverviewDTO::getLatestCalibrationDate,
                    Comparator.nullsLast(Comparator.naturalOrder()));
            case "nextDueDate" -> Comparator.comparing(
                    CalibrationOverviewDTO::getNextDueDate,
                    Comparator.nullsLast(Comparator.naturalOrder()));
            case "calibrationStatus" -> Comparator.comparing(
                    dto -> dto.getCalibrationStatus() != null ? dto.getCalibrationStatus().name() : "ZZZ",
                    String::compareTo);
            default -> Comparator.comparing(
                    CalibrationOverviewDTO::getDaysUntilDue,
                    Comparator.nullsLast(Comparator.naturalOrder()));
        };

        return asc ? cmp : cmp.reversed();
    }

    private void validateCalibrationReadAccess(User user) {
        Role role = user.getRole();
        if (role != Role.LAB_MANAGER
                && role != Role.INSTITUTION_ADMINISTRATOR
                && role != Role.DEPARTMENT_HEAD
                && role != Role.LAB_TECHNICIAN) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You are not authorized to access calibration data");
        }
        if (user.getInstitution() == null) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "User institution is missing");
        }
    }

    private Long resolveScopedDepartmentId(User user, Long requestedDepartmentId) {
        if (user.getRole() == Role.DEPARTMENT_HEAD) {
            if (user.getDepartment() == null) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Department Head is not assigned to a department");
            }
            return user.getDepartment().getId();
        }
        return requestedDepartmentId;
    }

    private void validateSameInstitution(User user, Equipment equipment) {
        if (user.getInstitution() == null
                || equipment.getDepartment() == null
                || equipment.getDepartment().getInstitution() == null
                || !user.getInstitution().getId().equals(
                        equipment.getDepartment().getInstitution().getId())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You cannot access equipment outside your institution");
        }
    }

    private User getUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "User not found"));
    }
}
