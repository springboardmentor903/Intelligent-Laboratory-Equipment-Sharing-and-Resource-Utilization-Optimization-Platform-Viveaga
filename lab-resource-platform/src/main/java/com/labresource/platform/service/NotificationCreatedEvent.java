package com.labresource.platform.service;

public record NotificationCreatedEvent(
        Long notificationId,
        Long recipientId,
        String recipientEmail
) {
}
