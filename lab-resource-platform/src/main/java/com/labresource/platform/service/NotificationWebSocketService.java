package com.labresource.platform.service;

import com.labresource.platform.dto.NotificationUnreadCountDTO;
import com.labresource.platform.repository.NotificationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

@Service
public class NotificationWebSocketService {

    private static final Logger log = LoggerFactory.getLogger(NotificationWebSocketService.class);

    private final SimpMessagingTemplate messagingTemplate;
    private final NotificationRepository notificationRepository;

    public NotificationWebSocketService(
            SimpMessagingTemplate messagingTemplate,
            NotificationRepository notificationRepository) {
        this.messagingTemplate = messagingTemplate;
        this.notificationRepository = notificationRepository;
    }

    public void pushUnreadCount(Long recipientId, String recipientEmail) {
        if (recipientId == null || recipientEmail == null || recipientEmail.isBlank()) {
            return;
        }
        try {
            long unreadCount = notificationRepository.countByRecipient_IdAndReadStatusFalse(recipientId);
            messagingTemplate.convertAndSendToUser(
                    recipientEmail,
                    "/queue/notification-count",
                    new NotificationUnreadCountDTO(unreadCount)
            );
        } catch (Exception ex) {
            log.warn("Failed to push unread notification count over WebSocket for user {}: {}",
                    recipientEmail, ex.getMessage());
        }
    }
}
