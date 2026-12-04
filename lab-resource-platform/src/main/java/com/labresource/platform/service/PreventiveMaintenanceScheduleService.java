
package com.labresource.platform.service;

import com.labresource.platform.dto.PreventiveScheduleCreateDTO;
import com.labresource.platform.dto.PreventiveScheduleResponseDTO;
import com.labresource.platform.entity.*;
import com.labresource.platform.repository.EquipmentRepository;
import com.labresource.platform.repository.PreventiveMaintenanceScheduleRepository;
import com.labresource.platform.repository.ServiceLogRepository;
import com.labresource.platform.repository.UserRepository;
import com.labresource.platform.repository.WorkOrderRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

@Service
@Transactional
public class PreventiveMaintenanceScheduleService {

    private static final Logger log =
            LoggerFactory.getLogger(PreventiveMaintenanceScheduleService.class);

    private final PreventiveMaintenanceScheduleRepository scheduleRepository;
    private final EquipmentRepository equipmentRepository;
    private final UserRepository userRepository;
    private final WorkOrderRepository workOrderRepository;
    private final ServiceLogRepository serviceLogRepository;
    private final WorkOrderNumberService workOrderNumberService;
    private final NotificationService notificationService;
    private final ZoneId platformTimeZone;
    private final TransactionTemplate requiresNewTransactionTemplate;

    public PreventiveMaintenanceScheduleService(
            PreventiveMaintenanceScheduleRepository scheduleRepository,
            EquipmentRepository equipmentRepository,
            UserRepository userRepository,
            WorkOrderRepository workOrderRepository,
            ServiceLogRepository serviceLogRepository,
            WorkOrderNumberService workOrderNumberService,
            NotificationService notificationService,
            ZoneId platformTimeZone,
            PlatformTransactionManager transactionManager) {

        this.scheduleRepository = scheduleRepository;
        this.equipmentRepository = equipmentRepository;
        this.userRepository = userRepository;
        this.workOrderRepository = workOrderRepository;
        this.serviceLogRepository = serviceLogRepository;
        this.workOrderNumberService = workOrderNumberService;
        this.notificationService = notificationService;
        this.platformTimeZone = platformTimeZone;
        this.requiresNewTransactionTemplate = new TransactionTemplate(transactionManager);
        this.requiresNewTransactionTemplate.setPropagationBehavior(
                TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    // --------------------------------------------------
    // CREATE PREVENTIVE MAINTENANCE SCHEDULE
    // --------------------------------------------------

    public PreventiveScheduleResponseDTO createSchedule(
            PreventiveScheduleCreateDTO dto,
            Long userId) {

        User creator = getUser(userId);

        validateManagerRole(creator);

        Equipment equipment = getEquipment(dto.getEquipmentId());

        validateSameInstitution(creator, equipment);

        PreventiveMaintenanceSchedule schedule =
                new PreventiveMaintenanceSchedule();

        schedule.setEquipment(equipment);
        schedule.setCreatedBy(creator);
        schedule.setTitle(dto.getTitle());
        schedule.setDescription(dto.getDescription());
        schedule.setRepeatIntervalDays(dto.getRepeatIntervalDays());
        schedule.setLastCompletedDate(dto.getLastCompletedDate());
        schedule.setNextDueDate(dto.getNextDueDate());
        schedule.setStatus(PreventiveMaintenanceScheduleStatus.ACTIVE);

        PreventiveMaintenanceSchedule saved =
                scheduleRepository.save(schedule);

        return toResponseDTO(saved);
    }

    // --------------------------------------------------
    // UPDATE SCHEDULE
    // --------------------------------------------------

    public PreventiveScheduleResponseDTO updateSchedule(
            Long scheduleId,
            PreventiveScheduleCreateDTO dto,
            Long userId) {

        User user = getUser(userId);

        validateManagerRole(user);

        PreventiveMaintenanceSchedule schedule =
                getSchedule(scheduleId);

        validateSameInstitution(user, schedule.getEquipment());

        Equipment equipment = getEquipment(dto.getEquipmentId());

        validateSameInstitution(user, equipment);

        schedule.setEquipment(equipment);
        schedule.setTitle(dto.getTitle());
        schedule.setDescription(dto.getDescription());
        schedule.setRepeatIntervalDays(dto.getRepeatIntervalDays());
        schedule.setLastCompletedDate(dto.getLastCompletedDate());
        schedule.setNextDueDate(dto.getNextDueDate());
        schedule.setUpdatedAt(LocalDateTime.now(platformTimeZone));

        return toResponseDTO(scheduleRepository.save(schedule));
    }

    // --------------------------------------------------
    // DELETE SCHEDULE
    // --------------------------------------------------

    public void deleteSchedule(
            Long scheduleId,
            Long userId) {

        User user = getUser(userId);
        validateManagerRole(user);

        PreventiveMaintenanceSchedule schedule = getSchedule(scheduleId);
        validateSameInstitution(user, schedule.getEquipment());

        boolean hasActiveWorkOrders = workOrderRepository
                .existsByPreventiveSchedule_IdAndStatusIn(
                        scheduleId,
                        List.of(
                                WorkOrderStatus.OPEN,
                                WorkOrderStatus.ASSIGNED,
                                WorkOrderStatus.IN_PROGRESS
                        )
                );

        if (hasActiveWorkOrders) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Cannot delete schedule with active work orders. Cancel or complete them first, or deactivate the schedule."
            );
        }

        List<WorkOrder> linkedWorkOrders =
                workOrderRepository.findByPreventiveSchedule_IdOrderByCreatedAtDesc(scheduleId);

        for (WorkOrder wo : linkedWorkOrders) {
            wo.setPreventiveSchedule(null);
        }
        if (!linkedWorkOrders.isEmpty()) {
            workOrderRepository.saveAll(linkedWorkOrders);
        }

        scheduleRepository.delete(schedule);
    }

    // --------------------------------------------------
    // GET SCHEDULE BY ID
    // --------------------------------------------------

    @Transactional(readOnly = true)
    public PreventiveScheduleResponseDTO getScheduleById(
            Long scheduleId,
            Long userId) {

        User user = getUser(userId);

        PreventiveMaintenanceSchedule schedule =
                getSchedule(scheduleId);

        validateSameInstitution(user, schedule.getEquipment());

        return toResponseDTO(schedule);
    }

    // --------------------------------------------------
    // GET SCHEDULES BY EQUIPMENT
    // --------------------------------------------------

    @Transactional(readOnly = true)
    public List<PreventiveScheduleResponseDTO> getSchedulesByEquipment(
            Long equipmentId,
            Long userId) {

        User user = getUser(userId);

        Equipment equipment = getEquipment(equipmentId);

        validateSameInstitution(user, equipment);

        return scheduleRepository
                .findByEquipment_IdOrderByNextDueDateAsc(equipmentId)
                .stream()
                .map(this::toResponseDTO)
                .toList();
    }

    // --------------------------------------------------
    // GET SCHEDULES BY INSTITUTION
    // --------------------------------------------------

    @Transactional(readOnly = true)
    public List<PreventiveScheduleResponseDTO> getInstitutionSchedules(
            Long userId) {

        User user = getUser(userId);

        validateReadAccess(user);

        Long institutionId = user.getInstitution().getId();

        return scheduleRepository
                .findByEquipment_Department_Institution_IdOrderByNextDueDateAsc(
                        institutionId)
                .stream()
                .map(this::toResponseDTO)
                .toList();
    }

    // --------------------------------------------------
    // ACTIVATE SCHEDULE
    // --------------------------------------------------

    public PreventiveScheduleResponseDTO activateSchedule(
            Long scheduleId,
            Long userId) {

        User user = getUser(userId);

        validateManagerRole(user);

        PreventiveMaintenanceSchedule schedule =
                getSchedule(scheduleId);

        validateSameInstitution(user, schedule.getEquipment());

        schedule.setStatus(PreventiveMaintenanceScheduleStatus.ACTIVE);

        return toResponseDTO(scheduleRepository.save(schedule));
    }

    // --------------------------------------------------
    // DEACTIVATE SCHEDULE
    // --------------------------------------------------

    public PreventiveScheduleResponseDTO deactivateSchedule(
            Long scheduleId,
            Long userId) {

        User user = getUser(userId);

        validateManagerRole(user);

        PreventiveMaintenanceSchedule schedule =
                getSchedule(scheduleId);

        validateSameInstitution(user, schedule.getEquipment());

        schedule.setStatus(PreventiveMaintenanceScheduleStatus.INACTIVE);

        return toResponseDTO(scheduleRepository.save(schedule));
    }

    // --------------------------------------------------
    // AUTOMATIC PREVENTIVE WORK ORDER GENERATION
    // Runs every day at 1:00 AM
    // --------------------------------------------------

    @Scheduled(
            cron = "0 0 1 * * *",
            zone = "Asia/Kolkata")
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.NOT_SUPPORTED)
    public void generateDuePreventiveWorkOrders() {

        LocalDate today = LocalDate.now(platformTimeZone);
        LocalDate dueDateLimit = today.plusDays(7);

        List<PreventiveMaintenanceSchedule> dueSchedules =
                scheduleRepository
                        .findByStatusAndNextDueDateLessThanEqual(
                                PreventiveMaintenanceScheduleStatus.ACTIVE,
                                dueDateLimit
                        );

        for (PreventiveMaintenanceSchedule schedule : dueSchedules) {
            if (schedule.getNextDueDate() == null) {
                continue;
            }
            try {
                requiresNewTransactionTemplate.executeWithoutResult(status ->
                        processSingleDueSchedule(schedule.getId(), dueDateLimit)
                );
            } catch (Exception ex) {
                log.error(
                        "Failed to generate preventive work order for schedule {}: {}",
                        schedule.getId(),
                        ex.getMessage(),
                        ex
                );
            }
        }
    }

    private void processSingleDueSchedule(Long scheduleId, LocalDate dueDateLimit) {
        PreventiveMaintenanceSchedule schedule = scheduleRepository.findById(scheduleId).orElse(null);
        if (schedule == null
                || schedule.getStatus() != PreventiveMaintenanceScheduleStatus.ACTIVE
                || schedule.getNextDueDate() == null
                || schedule.getNextDueDate().isAfter(dueDateLimit)) {
            return;
        }

        boolean existingWorkOrder =
                workOrderRepository
                        .existsByPreventiveSchedule_IdAndStatusIn(
                                schedule.getId(),
                                List.of(
                                        WorkOrderStatus.OPEN,
                                        WorkOrderStatus.ASSIGNED,
                                        WorkOrderStatus.IN_PROGRESS
                                )
                        );

        if (existingWorkOrder) {
            return;
        }

        createPreventiveWorkOrder(schedule);
    }

    // --------------------------------------------------
    // CREATE AUTOMATIC PREVENTIVE WORK ORDER
    // --------------------------------------------------

    private void createPreventiveWorkOrder(
            PreventiveMaintenanceSchedule schedule) {

        WorkOrder workOrder = new WorkOrder();

        workOrder.setWorkOrderNumber(generateWorkOrderNumber());

        workOrder.setEquipment(schedule.getEquipment());

        workOrder.setPreventiveSchedule(schedule);

        workOrder.setCreatedBy(schedule.getCreatedBy());

        workOrder.setType(WorkOrderType.PREVENTIVE);

        workOrder.setStatus(WorkOrderStatus.OPEN);

        workOrder.setPriority(MaintenancePriority.MEDIUM);

        workOrder.setTitle(schedule.getTitle());

        workOrder.setDescription(schedule.getDescription());

        workOrder.setScheduledDate(schedule.getNextDueDate());

        WorkOrder savedWorkOrder =
                workOrderRepository.save(workOrder);

        ServiceLog log = new ServiceLog();

        log.setWorkOrder(savedWorkOrder);

        log.setPerformedBy(schedule.getCreatedBy());

        log.setAction("CREATED");

        log.setPreviousStatus(null);

        log.setNewStatus(WorkOrderStatus.OPEN);

        log.setNotes(
                "Preventive work order automatically generated from schedule."
        );

        serviceLogRepository.save(log);

        if (schedule.getEquipment() != null
                && schedule.getEquipment().getDepartment() != null
                && schedule.getEquipment().getDepartment().getInstitution() != null) {
            Long institutionId = schedule.getEquipment().getDepartment().getInstitution().getId();
            java.util.List<User> recipients = new java.util.ArrayList<>(
                    notificationService.findInstitutionUsersByRoles(institutionId, List.of(Role.LAB_MANAGER))
            );
            if (schedule.getCreatedBy() != null) {
                recipients.add(schedule.getCreatedBy());
            }
            notificationService.notifyUsers(
                    recipients,
                    NotificationType.PREVENTIVE_MAINTENANCE_WO,
                    "Preventive maintenance work order created: " + schedule.getEquipment().getName(),
                    String.format("Work order %s (%s) was generated for %s (scheduled %s).",
                            savedWorkOrder.getWorkOrderNumber(),
                            savedWorkOrder.getTitle(),
                            schedule.getEquipment().getName(),
                            savedWorkOrder.getScheduledDate()),
                    "MAINTENANCE",
                    savedWorkOrder.getId()
            );
        }
    }

    // --------------------------------------------------
    // WORK ORDER NUMBER GENERATION
    // --------------------------------------------------

    private String generateWorkOrderNumber() {
        return workOrderNumberService.generateWorkOrderNumber();
    }

    // --------------------------------------------------
    // DTO MAPPING
    // --------------------------------------------------

    private PreventiveScheduleResponseDTO toResponseDTO(
            PreventiveMaintenanceSchedule schedule) {

        PreventiveScheduleResponseDTO dto =
                new PreventiveScheduleResponseDTO();

        dto.setId(schedule.getId());

        Equipment equipment = schedule.getEquipment();
        dto.setEquipmentId(equipment.getId());
        dto.setEquipmentName(equipment.getName());
        dto.setEquipmentAssetTag(equipment.getAssetTag());
        if (equipment.getDepartment() != null) {
            dto.setDepartmentName(equipment.getDepartment().getName());
        }

        dto.setCreatedById(
                schedule.getCreatedBy().getId());

        dto.setCreatedByName(
                schedule.getCreatedBy().getFullName());

        dto.setTitle(schedule.getTitle());

        dto.setDescription(schedule.getDescription());

        dto.setRepeatIntervalDays(
                schedule.getRepeatIntervalDays());

        dto.setLastCompletedDate(
                schedule.getLastCompletedDate());

        dto.setNextDueDate(
                schedule.getNextDueDate());

        dto.setStatus(schedule.getStatus());

        dto.setCondition(calculateCondition(
                schedule.getNextDueDate()));

        List<WorkOrder> relatedWorkOrders =
                workOrderRepository.findByPreventiveSchedule_IdOrderByCreatedAtDesc(schedule.getId());
        if (!relatedWorkOrders.isEmpty()) {
            WorkOrder latest = relatedWorkOrders.get(0);
            dto.setLatestWorkOrderId(latest.getId());
            dto.setLatestWorkOrderNumber(latest.getWorkOrderNumber());
            dto.setLatestWorkOrderStatus(latest.getStatus() != null ? latest.getStatus().name() : null);

            relatedWorkOrders.stream()
                    .filter(wo -> wo.getStatus() == WorkOrderStatus.OPEN
                            || wo.getStatus() == WorkOrderStatus.ASSIGNED
                            || wo.getStatus() == WorkOrderStatus.IN_PROGRESS)
                    .findFirst()
                    .ifPresent(active -> {
                        dto.setActiveWorkOrderId(active.getId());
                        dto.setActiveWorkOrderNumber(active.getWorkOrderNumber());
                    });
        }

        dto.setCreatedAt(schedule.getCreatedAt());

        dto.setUpdatedAt(schedule.getUpdatedAt());

        return dto;
    }

    // --------------------------------------------------
    // SCHEDULE CONDITION
    // --------------------------------------------------

    private String calculateCondition(LocalDate nextDueDate) {

        if (nextDueDate == null) {
            return "OK";
        }

        LocalDate today = LocalDate.now(platformTimeZone);

        if (nextDueDate.isBefore(today)) {
            return "OVERDUE";
        }

        if (!nextDueDate.isAfter(today.plusDays(7))) {
            return "DUE_SOON";
        }

        return "OK";
    }

    // --------------------------------------------------
    // VALIDATION HELPERS
    // --------------------------------------------------

    private User getUser(Long userId) {

        return userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "User not found"
                ));
    }

    private Equipment getEquipment(Long equipmentId) {

        return equipmentRepository.findById(equipmentId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Equipment not found"
                ));
    }

    private PreventiveMaintenanceSchedule getSchedule(
            Long scheduleId) {

        return scheduleRepository.findById(scheduleId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Preventive maintenance schedule not found"
                ));
    }

    private void validateManagerRole(User user) {

        if (user.getRole() != Role.LAB_MANAGER) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only Lab Managers can manage preventive maintenance schedules"
            );
        }

        if (user.getInstitution() == null) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "User is not associated with an institution"
            );
        }
    }

    private void validateReadAccess(User user) {

        if (user.getRole() != Role.LAB_MANAGER
                && user.getRole() != Role.INSTITUTION_ADMINISTRATOR) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only Lab Managers and Institution Administrators can view institution schedules"
            );
        }

        if (user.getInstitution() == null) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "User is not associated with an institution"
            );
        }
    }

    private void validateSameInstitution(
            User user,
            Equipment equipment) {

        if (user.getInstitution() == null
                || equipment.getDepartment() == null
                || equipment.getDepartment().getInstitution() == null
                || !user.getInstitution().getId().equals(
                equipment.getDepartment()
                        .getInstitution()
                        .getId())) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You cannot access equipment outside your institution"
            );
        }
    }
}
