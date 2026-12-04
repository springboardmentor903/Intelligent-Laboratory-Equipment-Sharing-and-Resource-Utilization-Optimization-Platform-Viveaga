package com.labresource.platform.service;

import com.labresource.platform.entity.Notification;
import com.labresource.platform.entity.NotificationType;
import org.springframework.stereotype.Component;

@Component
public class NotificationLinkResolver {

    public String resolveRelativePath(Notification notification) {
        if (notification == null) {
            return "/notifications";
        }
        return resolveRelativePath(
                notification.getNotificationType(),
                notification.getReferenceType(),
                notification.getReferenceId()
        );
    }

    public String resolveRelativePath(
            NotificationType type,
            String referenceType,
            Long referenceId) {

        if ("BOOKING".equalsIgnoreCase(referenceType)) {
            return referenceId != null ? "/bookings?bookingId=" + referenceId : "/bookings";
        }
        if ("WAITLIST_OFFER".equalsIgnoreCase(referenceType)) {
            return "/waitlist";
        }
        if ("MAINTENANCE".equalsIgnoreCase(referenceType)) {
            return referenceId != null ? "/work-orders/" + referenceId : "/work-orders";
        }
        if ("CALIBRATION".equalsIgnoreCase(referenceType)) {
            if (type == NotificationType.CALIBRATION_WO_CREATED && referenceId != null) {
                return "/work-orders/" + referenceId;
            }
            return referenceId != null ? "/equipment/" + referenceId : "/calibration";
        }
        if ("IDLE_EQUIPMENT".equalsIgnoreCase(referenceType)) {
            return referenceId != null ? "/equipment/" + referenceId : "/utilization-analytics";
        }
        if ("SHARING_REQUEST".equalsIgnoreCase(referenceType)) {
            return referenceId != null
                    ? "/institution-sharing?tab=requests&requestId=" + referenceId
                    : "/institution-sharing";
        }
        if ("AGREEMENT".equalsIgnoreCase(referenceType)
                || "ACCESS_GRANT".equalsIgnoreCase(referenceType)) {
            return referenceId != null
                    ? "/institution-sharing?tab=agreements&agreementId=" + referenceId
                    : "/institution-sharing?tab=agreements";
        }
        return "/notifications";
    }
}
