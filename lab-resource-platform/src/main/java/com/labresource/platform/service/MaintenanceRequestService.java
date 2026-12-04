
package com.labresource.platform.service;

import com.labresource.platform.dto.MaintenanceRequestCreateDTO;
import com.labresource.platform.dto.MaintenanceRequestResponseDTO;
import com.labresource.platform.entity.*;
import com.labresource.platform.repository.*;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;

@Service
@Transactional
public class MaintenanceRequestService {

    private static final Set<String> ALLOWED_SORT_FIELDS =
            Set.of("createdAt", "priority", "status", "title", "reviewedAt");

    private final MaintenanceRequestRepository maintenanceRequestRepository;
    private final EquipmentRepository equipmentRepository;
    private final UserRepository userRepository;
    private final WorkOrderRepository workOrderRepository;
    private final ServiceLogRepository serviceLogRepository;
    private final WorkOrderNumberService workOrderNumberService;

    public MaintenanceRequestService(
            MaintenanceRequestRepository maintenanceRequestRepository,
            EquipmentRepository equipmentRepository,
            UserRepository userRepository,
            WorkOrderRepository workOrderRepository,
            ServiceLogRepository serviceLogRepository,
            WorkOrderNumberService workOrderNumberService) {

        this.maintenanceRequestRepository = maintenanceRequestRepository;
        this.equipmentRepository = equipmentRepository;
        this.userRepository = userRepository;
        this.workOrderRepository = workOrderRepository;
        this.serviceLogRepository = serviceLogRepository;
        this.workOrderNumberService = workOrderNumberService;
    }

    // Submit a maintenance request.
    public MaintenanceRequestResponseDTO createRequest(
            Long requesterId,
            MaintenanceRequestCreateDTO request) {

        User requester = getUser(requesterId);

        validateRequesterRole(requester);

        Equipment equipment = equipmentRepository
                .findById(request.getEquipmentId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Equipment not found"
                ));

        validateSameInstitution(requester, equipment);

        MaintenanceRequest maintenanceRequest = new MaintenanceRequest();

        maintenanceRequest.setEquipment(equipment);
        maintenanceRequest.setRequester(requester);
        maintenanceRequest.setTitle(request.getTitle().trim());
        maintenanceRequest.setDescription(request.getDescription().trim());
        maintenanceRequest.setPriority(request.getPriority());
        maintenanceRequest.setStatus(MaintenanceRequestStatus.PENDING);

        MaintenanceRequest saved =
                maintenanceRequestRepository.save(maintenanceRequest);

        return toResponseDTO(saved);
    }

    // View authenticated user's maintenance requests.
    @Transactional(readOnly = true)
    public List<MaintenanceRequestResponseDTO> getMyRequests(
            Long requesterId) {

        User requester = getUser(requesterId);
        validateRequesterRole(requester);

        return maintenanceRequestRepository
                .findByRequester_IdOrderByCreatedAtDesc(requester.getId())
                .stream()
                .map(this::toResponseDTO)
                .toList();
    }

    // View authenticated user's maintenance requests with filters, sorting, and pagination.
    @Transactional(readOnly = true)
    public Page<MaintenanceRequestResponseDTO> getMyRequestsPaged(
            Long requesterId,
            MaintenanceRequestStatus status,
            MaintenancePriority priority,
            Long equipmentId,
            String search,
            int page,
            int size,
            String sortBy,
            String sortDir) {

        User requester = getUser(requesterId);
        validateRequesterRole(requester);

        validatePagination(page, size);

        Specification<MaintenanceRequest> specification =
                buildSpecification(null, requester.getId(), status, priority, equipmentId, search);

        Pageable pageable = PageRequest.of(
                page,
                size,
                resolveSort(sortBy, sortDir)
        );

        return maintenanceRequestRepository
                .findAll(specification, pageable)
                .map(this::toResponseDTO);
    }

    // View maintenance requests belonging to the manager's/admin's institution.
    @Transactional(readOnly = true)
    public Page<MaintenanceRequestResponseDTO> getManagerQueue(
            Long managerId,
            MaintenanceRequestStatus status,
            MaintenancePriority priority,
            Long equipmentId,
            String search,
            int page,
            int size,
            String sortBy,
            String sortDir) {

        User manager = getUser(managerId);

        validateManagerReadAccess(manager);

        validatePagination(page, size);

        Long institutionId = manager.getInstitution().getId();

        Specification<MaintenanceRequest> specification =
                buildSpecification(institutionId, null, status, priority, equipmentId, search);

        Pageable pageable = PageRequest.of(
                page,
                size,
                resolveSort(sortBy, sortDir)
        );

        return maintenanceRequestRepository
                .findAll(specification, pageable)
                .map(this::toResponseDTO);
    }

    private void validatePagination(int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid pagination values"
            );
        }
    }

    private Sort resolveSort(String sortBy, String sortDir) {
        String field = (sortBy != null && ALLOWED_SORT_FIELDS.contains(sortBy))
                ? sortBy
                : "createdAt";
        Sort.Direction direction = "asc".equalsIgnoreCase(sortDir)
                ? Sort.Direction.ASC
                : Sort.Direction.DESC;
        return Sort.by(direction, field);
    }

    private Specification<MaintenanceRequest> buildSpecification(
            Long institutionId,
            Long requesterId,
            MaintenanceRequestStatus status,
            MaintenancePriority priority,
            Long equipmentId,
            String search) {

        return (root, query, cb) -> {
            Join<MaintenanceRequest, Equipment> equipmentJoin =
                    root.join("equipment", JoinType.INNER);

            Join<Equipment, Department> departmentJoin =
                    equipmentJoin.join("department", JoinType.INNER);

            List<jakarta.persistence.criteria.Predicate> predicates =
                    new java.util.ArrayList<>();

            if (institutionId != null) {
                predicates.add(
                        cb.equal(
                                departmentJoin.get("institution").get("id"),
                                institutionId
                        )
                );
            }

            if (requesterId != null) {
                predicates.add(
                        cb.equal(root.get("requester").get("id"), requesterId)
                );
            }

            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }

            if (priority != null) {
                predicates.add(cb.equal(root.get("priority"), priority));
            }

            if (equipmentId != null) {
                predicates.add(cb.equal(equipmentJoin.get("id"), equipmentId));
            }

            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase() + "%";
                predicates.add(
                        cb.or(
                                cb.like(cb.lower(root.get("title")), pattern),
                                cb.like(cb.lower(root.get("description")), pattern),
                                cb.like(cb.lower(equipmentJoin.get("name")), pattern)
                        )
                );
            }

            return cb.and(
                    predicates.toArray(
                            new jakarta.persistence.criteria.Predicate[0]
                    )
            );
        };
    }

    // Approve request and automatically create corrective work order.
    public MaintenanceRequestResponseDTO approveRequest(
            Long requestId,
            Long managerId,
            String remarks) {

        User manager = getUser(managerId);

        validateLabManager(manager);

        MaintenanceRequest request = getRequest(requestId);

        validateManagerAccess(manager, request);

        if (request.getStatus() != MaintenanceRequestStatus.PENDING) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Only pending requests can be approved"
            );
        }

        if (workOrderRepository.existsByMaintenanceRequest_Id(requestId)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "A work order already exists for this request"
            );
        }

        request.setStatus(MaintenanceRequestStatus.APPROVED);
        request.setManagerRemarks(remarks);
        request.setReviewedBy(manager);
        request.setReviewedAt(LocalDateTime.now());

        maintenanceRequestRepository.save(request);

        WorkOrder workOrder = new WorkOrder();

        workOrder.setWorkOrderNumber(workOrderNumberService.generateWorkOrderNumber());
        workOrder.setEquipment(request.getEquipment());
        workOrder.setMaintenanceRequest(request);
        workOrder.setCreatedBy(manager);
        workOrder.setType(WorkOrderType.CORRECTIVE);
        workOrder.setStatus(WorkOrderStatus.OPEN);
        workOrder.setPriority(request.getPriority());
        workOrder.setTitle(request.getTitle());
        workOrder.setDescription(request.getDescription());

        WorkOrder savedWorkOrder = workOrderRepository.save(workOrder);

        // Record initial work-order creation in service history.
        ServiceLog log = new ServiceLog();

        log.setWorkOrder(savedWorkOrder);
        log.setPerformedBy(manager);
        log.setAction("CREATED");
        log.setPreviousStatus(null);
        log.setNewStatus(WorkOrderStatus.OPEN);
        log.setNotes(
                "Corrective work order created from approved maintenance request"
        );

        serviceLogRepository.save(log);

        return toResponseDTO(request);
    }

    // Reject a maintenance request.
    public MaintenanceRequestResponseDTO rejectRequest(
            Long requestId,
            Long managerId,
            String remarks) {

        User manager = getUser(managerId);

        validateLabManager(manager);

        MaintenanceRequest request = getRequest(requestId);

        validateManagerAccess(manager, request);

        if (request.getStatus() != MaintenanceRequestStatus.PENDING) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Only pending requests can be rejected"
            );
        }

        if (remarks == null || remarks.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Rejection remarks are required"
            );
        }

        request.setStatus(MaintenanceRequestStatus.REJECTED);
        request.setManagerRemarks(remarks.trim());
        request.setReviewedBy(manager);
        request.setReviewedAt(LocalDateTime.now());

        return toResponseDTO(
                maintenanceRequestRepository.save(request)
        );
    }

    // Retrieve a user.
    private User getUser(Long userId) {

        return userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "User not found"
                ));
    }

    // Retrieve a maintenance request.
    private MaintenanceRequest getRequest(Long requestId) {

        return maintenanceRequestRepository.findById(requestId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Maintenance request not found"
                ));
    }

    // Only these roles can submit maintenance requests.
    private void validateRequesterRole(User user) {

        Role role = user.getRole();

        if (role != Role.RESEARCHER_STUDENT
                && role != Role.DEPARTMENT_HEAD
                && role != Role.LAB_TECHNICIAN) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You are not allowed to submit maintenance requests"
            );
        }
    }

    // Only Lab Managers can approve or reject.
    private void validateLabManager(User manager) {

        if (manager.getRole() != Role.LAB_MANAGER) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only Lab Managers can review maintenance requests"
            );
        }

        if (manager.getInstitution() == null) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Manager is not associated with an institution"
            );
        }
    }

    private void validateManagerReadAccess(User user) {
        if (user.getRole() != Role.LAB_MANAGER
                && user.getRole() != Role.INSTITUTION_ADMINISTRATOR) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You are not authorized to view the institution maintenance request queue"
            );
        }

        if (user.getInstitution() == null) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "User is not associated with an institution"
            );
        }
    }

    // Ensure requester and equipment belong to same institution.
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
                    "You cannot submit a request for equipment outside your institution"
            );
        }
    }

    // Ensure manager belongs to the equipment's institution.
    private void validateManagerAccess(
            User manager,
            MaintenanceRequest request) {

        if (manager.getInstitution() == null
                || request.getEquipment().getDepartment() == null
                || request.getEquipment().getDepartment().getInstitution() == null
                || !manager.getInstitution().getId().equals(
                request.getEquipment()
                        .getDepartment()
                        .getInstitution()
                        .getId())) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You cannot manage requests belonging to another institution"
            );
        }
    }

    // Convert entity to response DTO.
    private MaintenanceRequestResponseDTO toResponseDTO(
            MaintenanceRequest request) {

        MaintenanceRequestResponseDTO dto =
                new MaintenanceRequestResponseDTO();

        dto.setId(request.getId());

        dto.setEquipmentId(request.getEquipment().getId());
        dto.setEquipmentName(request.getEquipment().getName());

        dto.setRequesterId(request.getRequester().getId());
        dto.setRequesterName(request.getRequester().getFullName());

        dto.setTitle(request.getTitle());
        dto.setDescription(request.getDescription());
        dto.setPriority(request.getPriority());
        dto.setStatus(request.getStatus());

        dto.setManagerRemarks(request.getManagerRemarks());

        if (request.getReviewedBy() != null) {
            dto.setReviewedById(request.getReviewedBy().getId());
            dto.setReviewedByName(request.getReviewedBy().getFullName());
        }

        dto.setReviewedAt(request.getReviewedAt());
        dto.setCreatedAt(request.getCreatedAt());

        // NEW: Include work order completion details.
        workOrderRepository
                .findByMaintenanceRequest_Id(request.getId())
                .ifPresent(workOrder -> {

                    dto.setWorkOrderId(workOrder.getId());
                    dto.setWorkOrderNumber(
                            workOrder.getWorkOrderNumber()
                    );

                    dto.setWorkOrderStatus(
                            workOrder.getStatus() != null
                                    ? workOrder.getStatus().name()
                                    : null
                    );

                    dto.setResolutionNotes(
                            workOrder.getResolutionNotes()
                    );

                    dto.setWorkOrderCompletedAt(
                            workOrder.getActualEndAt()
                    );

                    dto.setEquipmentStatus(
                            workOrder.getEquipment() != null
                                    && workOrder.getEquipment().getStatus() != null
                                    ? workOrder.getEquipment().getStatus().name()
                                    : null
                    );
                });

        return dto;
    }
}
