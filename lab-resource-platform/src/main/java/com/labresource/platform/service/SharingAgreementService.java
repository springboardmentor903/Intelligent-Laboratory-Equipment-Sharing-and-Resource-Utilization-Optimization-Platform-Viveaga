package com.labresource.platform.service;

import com.labresource.platform.dto.SharingAgreementDTO;
import com.labresource.platform.entity.*;
import com.labresource.platform.repository.EquipmentAccessGrantRepository;
import com.labresource.platform.repository.SharingAgreementRepository;
import com.labresource.platform.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;

@Service
public class SharingAgreementService {

    private final SharingAgreementRepository agreementRepository;
    private final EquipmentAccessGrantRepository grantRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;

    public SharingAgreementService(
            SharingAgreementRepository agreementRepository,
            EquipmentAccessGrantRepository grantRepository,
            UserRepository userRepository,
            NotificationService notificationService) {
        this.agreementRepository = agreementRepository;
        this.grantRepository = grantRepository;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
    }

    @Transactional(readOnly = true)
    public List<SharingAgreementDTO> getMyInstitutionAgreements(String email) {
        User user = getAuthenticatedUser(email);
        if (user.getInstitution() == null) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "User has no institution assigned");
        }
        Long instId = user.getInstitution().getId();
        return agreementRepository.findByOwnerInstitutionIdOrPartnerInstitutionId(instId, instId)
                .stream()
                .map(this::toDTO)
                .toList();
    }

    @Transactional
    public SharingAgreementDTO revokeAgreement(Long agreementId, String email, String reason) {
        User actor = getAuthorizedAdmin(email);
        SharingAgreement agreement = agreementRepository.findById(agreementId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Sharing agreement not found"));

        Long actorInstId = actor.getInstitution().getId();
        Long ownerInstId = agreement.getOwnerInstitution().getId();
        Long partnerInstId = agreement.getPartnerInstitution().getId();

        if (!actorInstId.equals(ownerInstId) && !actorInstId.equals(partnerInstId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You can only revoke agreements belonging to your institution"
            );
        }

        if (agreement.getStatus() == AgreementStatus.REVOKED) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Sharing agreement is already revoked");
        }
        if (agreement.getStatus() != AgreementStatus.APPROVED) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Only active approved agreements can be revoked"
            );
        }

        agreement.setStatus(AgreementStatus.REVOKED);
        SharingAgreement savedAgreement = agreementRepository.save(agreement);

        grantRepository.findByAgreementId(savedAgreement.getId()).ifPresent(grant -> {
            if (grant.isActive()) {
                grant.setActive(false);
                grantRepository.save(grant);
            }
        });

        List<User> recipients = collectAgreementStakeholders(savedAgreement, actor);
        String equipmentName = savedAgreement.getEquipmentSharing().getEquipment().getName();
        String reasonSuffix = (reason != null && !reason.isBlank()) ? " Reason: " + reason.trim() : "";

        notificationService.notifyUsers(
                recipients,
                NotificationType.AGREEMENT_REVOKED,
                "Sharing agreement revoked: " + equipmentName,
                String.format("The sharing agreement for %s between %s and %s was revoked by %s.%s",
                        equipmentName,
                        savedAgreement.getOwnerInstitution().getName(),
                        savedAgreement.getPartnerInstitution().getName(),
                        actor.getFullName(),
                        reasonSuffix),
                "AGREEMENT",
                savedAgreement.getId()
        );

        return toDTO(savedAgreement);
    }

    @Transactional
    public SharingAgreementDTO revokeAccessGrant(Long grantId, String email, String reason) {
        User actor = getAuthorizedGrantRevoker(email);
        EquipmentAccessGrant grant = grantRepository.findById(grantId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Equipment access grant not found"));

        SharingAgreement agreement = grant.getAgreement();
        Long actorInstId = actor.getInstitution().getId();
        Long ownerInstId = agreement.getOwnerInstitution().getId();
        Long partnerInstId = grant.getPartnerInstitution().getId();

        if (!actorInstId.equals(ownerInstId) && !actorInstId.equals(partnerInstId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You can only revoke access grants involving your institution"
            );
        }

        if (!grant.isActive()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Equipment access grant is already revoked"
            );
        }

        grant.setActive(false);
        grantRepository.save(grant);

        List<User> recipients = collectAgreementStakeholders(agreement, actor);
        String equipmentName = grant.getEquipment().getName();
        String reasonSuffix = (reason != null && !reason.isBlank()) ? " Reason: " + reason.trim() : "";

        notificationService.notifyUsers(
                recipients,
                NotificationType.ACCESS_GRANT_REVOKED,
                "Equipment access grant revoked: " + equipmentName,
                String.format("Cross-institution access grant for %s (%s) was revoked by %s.%s",
                        equipmentName,
                        grant.getPartnerInstitution().getName(),
                        actor.getFullName(),
                        reasonSuffix),
                "AGREEMENT",
                agreement.getId()
        );

        return toDTO(agreement);
    }

    private List<User> collectAgreementStakeholders(SharingAgreement agreement, User actor) {
        List<User> recipients = new ArrayList<>();
        Long ownerInstId = agreement.getOwnerInstitution().getId();
        Long partnerInstId = agreement.getPartnerInstitution().getId();

        recipients.addAll(notificationService.findInstitutionUsersByRoles(
                partnerInstId, List.of(Role.INSTITUTION_ADMINISTRATOR)));
        recipients.addAll(notificationService.findInstitutionUsersByRoles(
                ownerInstId, List.of(Role.INSTITUTION_ADMINISTRATOR, Role.LAB_MANAGER)));

        if (agreement.getInstitutionSharingRequest() != null
                && agreement.getInstitutionSharingRequest().getRequestedBy() != null) {
            recipients.add(agreement.getInstitutionSharingRequest().getRequestedBy());
        }

        return recipients.stream()
                .filter(u -> u != null && !u.getId().equals(actor.getId()))
                .toList();
    }

    private SharingAgreementDTO toDTO(SharingAgreement agreement) {
        SharingAgreementDTO dto = new SharingAgreementDTO();
        dto.setId(agreement.getId());
        if (agreement.getEquipmentSharing() != null && agreement.getEquipmentSharing().getEquipment() != null) {
            Equipment eq = agreement.getEquipmentSharing().getEquipment();
            dto.setEquipmentId(eq.getId());
            dto.setEquipmentName(eq.getName());
            dto.setAssetTag(eq.getAssetTag());
        }
        if (agreement.getOwnerInstitution() != null) {
            dto.setOwnerInstitutionId(agreement.getOwnerInstitution().getId());
            dto.setOwnerInstitutionName(agreement.getOwnerInstitution().getName());
        }
        if (agreement.getPartnerInstitution() != null) {
            dto.setPartnerInstitutionId(agreement.getPartnerInstitution().getId());
            dto.setPartnerInstitutionName(agreement.getPartnerInstitution().getName());
        }
        dto.setStartDate(agreement.getStartDate());
        dto.setEndDate(agreement.getEndDate());
        dto.setHourlyFee(agreement.getHourlyFee());
        dto.setStatus(agreement.getStatus());

        grantRepository.findByAgreementId(agreement.getId()).ifPresent(grant -> {
            dto.setGrantId(grant.getId());
            dto.setGrantActive(grant.isActive());
        });
        return dto;
    }

    private User getAuthorizedAdmin(String email) {
        User user = getAuthenticatedUser(email);
        if (user.getInstitution() == null || user.getRole() != Role.INSTITUTION_ADMINISTRATOR) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only Institution Administrators can manage sharing agreements"
            );
        }
        return user;
    }

    private User getAuthorizedGrantRevoker(String email) {
        User user = getAuthenticatedUser(email);
        if (user.getInstitution() == null
                || (user.getRole() != Role.INSTITUTION_ADMINISTRATOR && user.getRole() != Role.LAB_MANAGER)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only Institution Administrators or Lab Managers can revoke equipment access grants"
            );
        }
        return user;
    }

    private User getAuthenticatedUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "Authenticated user not found"));
    }
}
