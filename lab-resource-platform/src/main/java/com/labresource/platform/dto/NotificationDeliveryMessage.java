package com.labresource.platform.dto;

import java.time.Instant;

public record NotificationDeliveryMessage(
        String messageId,
        Long notificationId,
        Instant publishedAt
) {
}
