package com.labresource.platform.service;

import com.labresource.platform.entity.Notification;
import com.labresource.platform.entity.User;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class UnconfiguredSmsProvider implements SmsProvider {

    private final boolean smsEnabled;

    public UnconfiguredSmsProvider(@Value("${app.notification.sms.enabled:false}") boolean smsEnabled) {
        this.smsEnabled = smsEnabled;
    }

    @Override
    public boolean isConfigured() {
        return false;
    }

    @Override
    public SmsDispatchResult sendSms(User recipient, Notification notification) {
        if (!smsEnabled) {
            return new SmsDispatchResult(
                    false,
                    "SMS channel unavailable: SMS delivery is disabled/unconfigured (no provider configured)"
            );
        }
        return new SmsDispatchResult(
                false,
                "SMS channel unavailable: no external SMS provider gateway is configured"
        );
    }
}
