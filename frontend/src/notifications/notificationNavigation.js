import {
    AlertTriangle,
    Bell,
    CalendarCheck2,
    CalendarClock,
    CalendarX2,
    CheckCircle2,
    Clock,
    FileX2,
    Hourglass,
    Share2,
    ShieldAlert,
    ShieldCheck,
    Wrench,
    XCircle,
} from "lucide-react";

export const NOTIFICATION_TYPE_OPTIONS = [
    { value: "", label: "All Types" },
    { value: "BOOKING_CONFIRMED", label: "Booking Confirmed" },
    { value: "BOOKING_REJECTED", label: "Booking Rejected" },
    { value: "BOOKING_CANCELLED", label: "Booking Cancelled" },
    { value: "BOOKING_CANCELLED_MAINTENANCE", label: "Maintenance Cancellation" },
    { value: "BOOKING_REMINDER", label: "Booking Reminder" },
    { value: "WAITLIST_OFFER", label: "Waitlist Offer" },
    { value: "PREVENTIVE_MAINTENANCE_WO", label: "Preventive Maintenance" },
    { value: "CALIBRATION_WO_CREATED", label: "Calibration Work Order" },
    { value: "CALIBRATION_EXPIRED", label: "Calibration Expired" },
    { value: "IDLE_EQUIPMENT_ALERT", label: "Idle Equipment Alert" },
    { value: "SHARING_REQUEST_SUBMITTED", label: "Sharing Request Submitted" },
    { value: "SHARING_REQUEST_FORWARDED", label: "Sharing Request Forwarded" },
    { value: "SHARING_REQUEST_APPROVED", label: "Sharing Request Approved" },
    { value: "SHARING_REQUEST_REJECTED", label: "Sharing Request Rejected" },
    { value: "AGREEMENT_REVOKED", label: "Agreement Revoked" },
    { value: "ACCESS_GRANT_REVOKED", label: "Access Grant Revoked" },
];

export function formatNotificationTypeLabel(type) {
    const match = NOTIFICATION_TYPE_OPTIONS.find((opt) => opt.value === type);
    return match ? match.label : (type || "Notification").replaceAll("_", " ");
}

export function isWarningNotification(notification) {
    if (!notification) {
        return false;
    }
    const type = notification.notificationType;
    if (
        type === "CALIBRATION_EXPIRED" ||
        type === "WAITLIST_OFFER" ||
        type === "BOOKING_CANCELLED_MAINTENANCE"
    ) {
        return true;
    }
    if (
        type === "BOOKING_CANCELLED" &&
        typeof notification.message === "string" &&
        notification.message.toLowerCase().includes("maintenance")
    ) {
        return true;
    }
    return false;
}

export function getNotificationIcon(type) {
    switch (type) {
        case "BOOKING_CONFIRMED":
            return CalendarCheck2;
        case "BOOKING_REJECTED":
            return XCircle;
        case "BOOKING_CANCELLED":
            return CalendarX2;
        case "BOOKING_CANCELLED_MAINTENANCE":
            return AlertTriangle;
        case "BOOKING_REMINDER":
            return CalendarClock;
        case "WAITLIST_OFFER":
            return Clock;
        case "PREVENTIVE_MAINTENANCE_WO":
            return Wrench;
        case "CALIBRATION_WO_CREATED":
            return ShieldCheck;
        case "CALIBRATION_EXPIRED":
            return ShieldAlert;
        case "IDLE_EQUIPMENT_ALERT":
            return Hourglass;
        case "SHARING_REQUEST_SUBMITTED":
        case "SHARING_REQUEST_FORWARDED":
            return Share2;
        case "SHARING_REQUEST_APPROVED":
            return CheckCircle2;
        case "SHARING_REQUEST_REJECTED":
        case "AGREEMENT_REVOKED":
        case "ACCESS_GRANT_REVOKED":
            return FileX2;
        default:
            return Bell;
    }
}

export function resolveNotificationDestination(notification, role) {
    if (!notification) {
        return "/notifications";
    }
    const { notificationType, referenceType, referenceId } = notification;
    const refType = (referenceType || "").toUpperCase();

    if (refType === "BOOKING") {
        return referenceId ? `/bookings?bookingId=${referenceId}` : "/bookings";
    }
    if (refType === "WAITLIST_OFFER") {
        if (role === "RESEARCHER_STUDENT" || role === "DEPARTMENT_HEAD") {
            return "/waitlist";
        }
        return "/bookings";
    }
    if (refType === "MAINTENANCE") {
        if (
            role === "LAB_MANAGER" ||
            role === "LAB_TECHNICIAN" ||
            role === "INSTITUTION_ADMINISTRATOR"
        ) {
            return referenceId ? `/work-orders/${referenceId}` : "/work-orders";
        }
        return "/maintenance-requests";
    }
    if (refType === "CALIBRATION") {
        if (notificationType === "CALIBRATION_WO_CREATED" && referenceId) {
            if (
                role === "LAB_MANAGER" ||
                role === "LAB_TECHNICIAN" ||
                role === "INSTITUTION_ADMINISTRATOR"
            ) {
                return `/work-orders/${referenceId}`;
            }
            return "/calibration";
        }
        return referenceId ? `/equipment/${referenceId}` : "/calibration";
    }
    if (refType === "IDLE_EQUIPMENT") {
        return referenceId ? `/equipment/${referenceId}` : "/utilization-analytics";
    }
    if (refType === "SHARING_REQUEST") {
        if (role === "INSTITUTION_ADMINISTRATOR") {
            return referenceId
                ? `/institution-sharing?tab=requests&requestId=${referenceId}`
                : "/institution-sharing?tab=requests";
        }
        return "/bookings";
    }
    if (refType === "AGREEMENT" || refType === "ACCESS_GRANT") {
        if (role === "INSTITUTION_ADMINISTRATOR") {
            return referenceId
                ? `/institution-sharing?tab=agreements&agreementId=${referenceId}`
                : "/institution-sharing?tab=agreements";
        }
        return "/equipment";
    }
    return "/notifications";
}
