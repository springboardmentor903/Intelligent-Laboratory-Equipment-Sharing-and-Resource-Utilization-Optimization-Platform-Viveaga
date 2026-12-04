package com.labresource.platform.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class NotificationDeviceRegisterDTO {

    @NotBlank(message = "Device token is required")
    @Size(max = 512, message = "Device token must not exceed 512 characters")
    private String deviceToken;

    @Size(max = 40, message = "Platform must not exceed 40 characters")
    private String platform;

    public String getDeviceToken() {
        return deviceToken;
    }

    public void setDeviceToken(String deviceToken) {
        this.deviceToken = deviceToken;
    }

    public String getPlatform() {
        return platform;
    }

    public void setPlatform(String platform) {
        this.platform = platform;
    }
}
