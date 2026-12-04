package com.labresource.platform.service;

import com.labresource.platform.dto.NotificationResponseDTO;
import com.labresource.platform.dto.NotificationUnreadCountDTO;
import com.labresource.platform.entity.Notification;
import com.labresource.platform.entity.NotificationType;
import com.labresource.platform.entity.Role;
import com.labresource.platform.entity.User;
import com.labresource.platform.repository.NotificationRepository;
import com.labresource.platform.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.*;

@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final ZoneId platformTimeZone;

    public NotificationService(
            NotificationRepository notificationRepository,
            UserRepository userRepository,
            ApplicationEventPublisher eventPublisher,
            ZoneId platformTimeZone) {
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
        this.eventPublisher = eventPublisher;
        this.platformTimeZone = platformTimeZone;
    }

    @Transactional
    public Notification notifyUser(
            User recipient,
            NotificationType type,
            String title,
            String message,
            String referenceType,
            Long referenceId) {
        if (recipient == null || recipient.getId() == null) {
            return null;
        }
        return persistAndPublish(recipient, type, title, message, referenceType, referenceId, null);
    }

    @Transactional
    public List<Notification> notifyUsers(
            Collection<User> recipients,
            NotificationType type,
            String title,
            String message,
            String referenceType,
            Long referenceId) {
        if (recipients == null || recipients.isEmpty()) {
            return List.of();
        }
        Map<Long, User> uniqueRecipients = new LinkedHashMap<>();
        for (User user : recipients) {
            if (user != null && user.getId() != null) {
                uniqueRecipients.putIfAbsent(user.getId(), user);
            }
        }
        List<Notification> created = new ArrayList<>();
        for (User recipient : uniqueRecipients.values()) {
            Notification saved = persistAndPublish(
                    recipient, type, title, message, referenceType, referenceId, null);
            if (saved != null) {
                created.add(saved);
            }
        }
        return created;
    }

    @Transactional
    public boolean notifyUserOnce(
            User recipient,
            NotificationType type,
            String title,
            String message,
            String referenceType,
            Long referenceId,
            String eventKey) {
        if (recipient == null || recipient.getId() == null || eventKey == null || eventKey.isBlank()) {
            return false;
        }
        if (notificationRepository.existsByEventKey(eventKey)) {
            return false;
        }
        try {
            Notification saved = persistAndPublish(
                    recipient, type, title, message, referenceType, referenceId, eventKey);
            return saved != null;
        } catch (DataIntegrityViolationException ex) {
            log.debug("Skipped duplicate notification for eventKey {}", eventKey);
            return false;
        }
    }

    @Transactional
    public boolean notifyOncePerWindow(
            User recipient,
            NotificationType type,
            String title,
            String message,
            String referenceType,
            Long referenceId,
            String eventKey,
            LocalDateTime windowStartUtc) {
        if (recipient == null || recipient.getId() == null || eventKey == null || eventKey.isBlank()) {
            return false;
        }
        if (notificationRepository.existsByEventKey(eventKey)) {
            return false;
        }
        if (windowStartUtc != null && referenceType != null && referenceId != null
                && notificationRepository.existsByRecipient_IdAndNotificationTypeAndReferenceTypeAndReferenceIdAndCreatedAtGreaterThanEqual(
                        recipient.getId(), type, referenceType, referenceId, windowStartUtc)) {
            return false;
        }
        return notifyUserOnce(recipient, type, title, message, referenceType, referenceId, eventKey);
    }

    @Transactional(readOnly = true)
    public List<User> findInstitutionUsersByRoles(Long institutionId, List<Role> roles) {
        if (institutionId == null || roles == null || roles.isEmpty()) {
            return List.of();
        }
        return userRepository.findByInstitution_IdAndRoleInOrderByIdAsc(institutionId, roles);
    }

    @Transactional(readOnly = true)
    public Page<NotificationResponseDTO> getMyNotifications(
            String email,
            boolean unreadOnly,
            NotificationType type,
            int page,
            int size) {

        User user = getAuthenticatedUser(email);
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), 100);
        Pageable pageable = PageRequest.of(safePage, safeSize);

        return notificationRepository
                .findUserNotifications(user.getId(), unreadOnly, type, pageable)
                .map(this::toDTO);
    }

    @Transactional(readOnly = true)
    public NotificationUnreadCountDTO getUnreadCount(String email) {
        User user = getAuthenticatedUser(email);
        long count = notificationRepository.countByRecipient_IdAndReadStatusFalse(user.getId());
        return new NotificationUnreadCountDTO(count);
    }

    @Transactional
    public NotificationResponseDTO markAsRead(String email, Long notificationId) {
        User user = getAuthenticatedUser(email);
        Notification notification = notificationRepository.findById(notificationId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Notification not found"));

        if (!notification.getRecipient().getId().equals(user.getId())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "You cannot modify another user's notification");
        }

        if (!notification.isReadStatus()) {
            notification.setReadStatus(true);
            notification.setReadAt(LocalDateTime.now(ZoneOffset.UTC));
            notification = notificationRepository.save(notification);
            eventPublisher.publishEvent(new NotificationCountChangedEvent(user.getId(), user.getEmail()));
        }

        return toDTO(notification);
    }

    @Transactional
    public Map<String, Object> markAllAsRead(String email) {
        User user = getAuthenticatedUser(email);
        int updated = notificationRepository.markAllAsRead(user.getId(), LocalDateTime.now(ZoneOffset.UTC));
        if (updated > 0) {
            eventPublisher.publishEvent(new NotificationCountChangedEvent(user.getId(), user.getEmail()));
        }
        long remainingUnread = notificationRepository.countByRecipient_IdAndReadStatusFalse(user.getId());
        return Map.of(
                "updatedCount", updated,
                "unreadCount", remainingUnread
        );
    }

    private Notification persistAndPublish(
            User recipient,
            NotificationType type,
            String title,
            String message,
            String referenceType,
            Long referenceId,
            String eventKey) {

        Notification notification = new Notification();
        notification.setRecipient(recipient);
        notification.setNotificationType(type);
        notification.setTitle(truncate(title, 200));
        notification.setMessage(truncate(message, 1500));
        notification.setReferenceType(referenceType);
        notification.setReferenceId(referenceId);
        notification.setReadStatus(false);
        notification.setEventKey(eventKey);

        Notification saved = notificationRepository.saveAndFlush(notification);
        eventPublisher.publishEvent(
                new NotificationCreatedEvent(saved.getId(), recipient.getId(), recipient.getEmail())
        );
        return saved;
    }

    private NotificationResponseDTO toDTO(Notification notification) {
        NotificationResponseDTO dto = new NotificationResponseDTO();
        dto.setId(notification.getId());
        dto.setNotificationType(notification.getNotificationType());
        dto.setTitle(notification.getTitle());
        dto.setMessage(notification.getMessage());
        dto.setReferenceType(notification.getReferenceType());
        dto.setReferenceId(notification.getReferenceId());
        dto.setReadStatus(notification.isReadStatus());
        dto.setReadAt(toPlatformTime(notification.getReadAt()));
        dto.setCreatedAt(toPlatformTime(notification.getCreatedAt()));
        return dto;
    }

    private LocalDateTime toPlatformTime(LocalDateTime utcTime) {
        if (utcTime == null) {
            return null;
        }
        return utcTime.atZone(ZoneOffset.UTC)
                .withZoneSameInstant(platformTimeZone)
                .toLocalDateTime();
    }

    private String truncate(String value, int maxLen) {
        if (value == null) {
            return "";
        }
        String trimmed = value.trim();
        return trimmed.length() > maxLen ? trimmed.substring(0, maxLen) : trimmed;
    }

    private User getAuthenticatedUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "Authenticated user not found"));
    }
}
