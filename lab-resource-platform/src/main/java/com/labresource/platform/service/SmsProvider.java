package com.labresource.platform.service;

import com.labresource.platform.entity.Notification;
import com.labresource.platform.entity.User;

public interface SmsProvider {

    record SmsDispatchResult(boolean sent, String detail) {
    }

    boolean isConfigured();

    SmsDispatchResult sendSms(User recipient, Notification notification);
}
