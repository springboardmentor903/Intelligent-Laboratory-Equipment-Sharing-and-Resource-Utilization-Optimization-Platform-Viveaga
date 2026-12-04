package com.labresource.platform.dto;

public class NotificationUnreadCountDTO {

    private long unreadCount;

    public NotificationUnreadCountDTO() {
    }

    public NotificationUnreadCountDTO(long unreadCount) {
        this.unreadCount = unreadCount;
    }

    public long getUnreadCount() {
        return unreadCount;
    }

    public void setUnreadCount(long unreadCount) {
        this.unreadCount = unreadCount;
    }
}
