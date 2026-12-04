package com.labresource.platform.service;

public record NotificationCountChangedEvent(
        Long recipientId,
        String recipientEmail
) {
}
