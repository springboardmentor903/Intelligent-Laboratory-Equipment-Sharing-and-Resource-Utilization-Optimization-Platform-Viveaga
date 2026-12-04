package com.labresource.platform.dto;

import jakarta.validation.constraints.NotNull;

public class NotificationPreferenceUpdateDTO {

    private Boolean inAppEnabled;

    @NotNull(message = "emailEnabled is required")
    private Boolean emailEnabled;

    @NotNull(message = "smsEnabled is required")
    private Boolean smsEnabled;

    @NotNull(message = "pushEnabled is required")
    private Boolean pushEnabled;

    public Boolean getInAppEnabled() {
        return inAppEnabled;
    }

    public void setInAppEnabled(Boolean inAppEnabled) {
        this.inAppEnabled = inAppEnabled;
    }

    public Boolean getEmailEnabled() {
        return emailEnabled;
    }

    public void setEmailEnabled(Boolean emailEnabled) {
        this.emailEnabled = emailEnabled;
    }

    public Boolean getSmsEnabled() {
        return smsEnabled;
    }

    public void setSmsEnabled(Boolean smsEnabled) {
        this.smsEnabled = smsEnabled;
    }

    public Boolean getPushEnabled() {
        return pushEnabled;
    }

    public void setPushEnabled(Boolean pushEnabled) {
        this.pushEnabled = pushEnabled;
    }
}
