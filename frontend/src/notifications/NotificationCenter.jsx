import { useCallback, useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import { CheckCheck, Check, RefreshCw, SlidersHorizontal, AlertCircle, BellOff } from "lucide-react";

import api from "../api";
import DashboardLayout from "../dashboards/DashboardLayout";
import {
    NOTIFICATION_TYPE_OPTIONS,
    formatNotificationTypeLabel,
    getNotificationIcon,
    isWarningNotification,
    resolveNotificationDestination,
} from "./notificationNavigation";
import "./Notifications.css";

function extractErrorMessage(err, fallback) {
    const data = err?.response?.data;
    if (typeof data === "string" && data.trim()) return data;
    if (data?.message) return data.message;
    if (data?.error) return data.error;
    return fallback;
}

function formatDateTime(value) {
    if (!value) return "";
    const date = new Date(value);
    if (Number.isNaN(date.getTime())) return String(value);
    return date.toLocaleString("en-IN", {
        day: "2-digit",
        month: "short",
        year: "numeric",
        hour: "2-digit",
        minute: "2-digit",
    });
}

export default function NotificationCenter() {
    const navigate = useNavigate();
    const role = sessionStorage.getItem("userRole") || "";

    const [notifications, setNotifications] = useState([]);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState("");
    const [actionMessage, setActionMessage] = useState("");

    const [typeFilter, setTypeFilter] = useState("");
    const [readFilter, setReadFilter] = useState("ALL");
    const [page, setPage] = useState(0);
    const [size] = useState(10);
    const [totalPages, setTotalPages] = useState(0);
    const [totalElements, setTotalElements] = useState(0);
    const [busyId, setBusyId] = useState(null);
    const [markingAll, setMarkingAll] = useState(false);

    const loadNotifications = useCallback(async () => {
        setLoading(true);
        setError("");
        try {
            const params = {
                page,
                size,
                unreadOnly: readFilter === "UNREAD",
            };
            if (typeFilter) {
                params.type = typeFilter;
            }
            const response = await api.get("/notifications", { params });
            const data = response.data || {};
            let items = Array.isArray(data.content) ? data.content : [];
            if (readFilter === "READ") {
                items = items.filter((item) => item.readStatus);
            }
            setNotifications(items);
            setTotalPages(data.totalPages || 0);
            setTotalElements(data.totalElements || 0);
        } catch (err) {
            setError(extractErrorMessage(err, "Unable to load notifications."));
        } finally {
            setLoading(false);
        }
    }, [page, size, typeFilter, readFilter]);

    useEffect(() => {
        let active = true;
        const run = async () => {
            try {
                const params = {
                    page,
                    size,
                    unreadOnly: readFilter === "UNREAD",
                };
                if (typeFilter) {
                    params.type = typeFilter;
                }
                const response = await api.get("/notifications", { params });
                if (!active) return;
                const data = response.data || {};
                let items = Array.isArray(data.content) ? data.content : [];
                if (readFilter === "READ") {
                    items = items.filter((item) => item.readStatus);
                }
                setNotifications(items);
                setTotalPages(data.totalPages || 0);
                setTotalElements(data.totalElements || 0);
                setError("");
            } catch (err) {
                if (active) {
                    setError(extractErrorMessage(err, "Unable to load notifications."));
                }
            } finally {
                if (active) {
                    setLoading(false);
                }
            }
        };
        run();
        return () => {
            active = false;
        };
    }, [page, size, typeFilter, readFilter]);

    const handleMarkAsRead = async (notificationId) => {
        setBusyId(notificationId);
        setError("");
        try {
            const res = await api.patch(`/notifications/${notificationId}/read`);
            setNotifications((prev) =>
                prev.map((item) => (item.id === notificationId ? res.data : item))
            );
            window.dispatchEvent(new CustomEvent("labresource:notifications-updated"));
        } catch (err) {
            setError(extractErrorMessage(err, "Unable to mark notification as read."));
        } finally {
            setBusyId(null);
        }
    };

    const handleMarkAllAsRead = async () => {
        setMarkingAll(true);
        setError("");
        setActionMessage("");
        try {
            const res = await api.patch("/notifications/read-all");
            const count = res.data?.updatedCount ?? 0;
            setActionMessage(
                count > 0
                    ? `Marked ${count} notification${count === 1 ? "" : "s"} as read.`
                    : "All notifications are already read."
            );
            await loadNotifications();
            window.dispatchEvent(new CustomEvent("labresource:notifications-updated"));
        } catch (err) {
            setError(extractErrorMessage(err, "Unable to mark all notifications as read."));
        } finally {
            setMarkingAll(false);
        }
    };

    const handleOpenNotification = async (item) => {
        if (!item.readStatus) {
            try {
                await api.patch(`/notifications/${item.id}/read`);
                window.dispatchEvent(new CustomEvent("labresource:notifications-updated"));
            } catch {
                // Continue navigation even if mark-read already succeeded or fails softly.
            }
        }
        const destination = resolveNotificationDestination(item, role);
        navigate(destination);
    };

    return (
        <DashboardLayout title="Notification Center">
            <div className="notif-page">
                <div className="notif-toolbar-card">
                    <div className="notif-filters">
                        <select
                            className="notif-select"
                            aria-label="Filter by notification type"
                            value={typeFilter}
                            onChange={(e) => {
                                setPage(0);
                                setTypeFilter(e.target.value);
                            }}
                        >
                            {NOTIFICATION_TYPE_OPTIONS.map((opt) => (
                                <option key={opt.value || "ALL"} value={opt.value}>
                                    {opt.label}
                                </option>
                            ))}
                        </select>

                        <select
                            className="notif-select"
                            aria-label="Filter by read status"
                            value={readFilter}
                            onChange={(e) => {
                                setPage(0);
                                setReadFilter(e.target.value);
                            }}
                        >
                            <option value="ALL">All Statuses</option>
                            <option value="UNREAD">Unread Only</option>
                            <option value="READ">Read Only (Current Page)</option>
                        </select>
                    </div>

                    <div className="notif-actions">
                        <button
                            type="button"
                            className="notif-btn"
                            onClick={loadNotifications}
                            disabled={loading}
                        >
                            <RefreshCw size={15} />
                            Refresh
                        </button>

                        <button
                            type="button"
                            className="notif-btn"
                            onClick={() => navigate("/notification-preferences")}
                        >
                            <SlidersHorizontal size={15} />
                            Preferences
                        </button>

                        <button
                            type="button"
                            className="notif-btn notif-btn-primary"
                            onClick={handleMarkAllAsRead}
                            disabled={markingAll || loading}
                        >
                            <CheckCheck size={15} />
                            {markingAll ? "Marking..." : "Mark All as Read"}
                        </button>
                    </div>
                </div>

                {error && (
                    <div className="notif-banner notif-banner-error" role="alert">
                        <span style={{ display: "inline-flex", alignItems: "center", gap: 8 }}>
                            <AlertCircle size={16} />
                            {error}
                        </span>
                        <button type="button" className="notif-btn" onClick={loadNotifications}>
                            Retry
                        </button>
                    </div>
                )}

                {actionMessage && (
                    <div className="notif-banner notif-banner-success">
                        {actionMessage}
                    </div>
                )}

                {loading ? (
                    <div className="notif-state-box">Loading notifications...</div>
                ) : notifications.length === 0 ? (
                    <div className="notif-state-box">
                        <BellOff size={28} style={{ marginBottom: 8, color: "#64748b" }} />
                        <p style={{ margin: 0, fontWeight: 600 }}>No notifications found</p>
                        <p style={{ margin: "6px 0 0", fontSize: 13 }}>
                            Try clearing your filters or check back after booking, maintenance, or sharing activity.
                        </p>
                    </div>
                ) : (
                    <div className="notif-list">
                        {notifications.map((item) => {
                            const Icon = getNotificationIcon(item.notificationType);
                            const warning = isWarningNotification(item);
                            return (
                                <div
                                    key={item.id}
                                    className={`notif-card ${!item.readStatus ? "is-unread" : ""} ${
                                        warning ? "is-warning" : ""
                                    }`}
                                >
                                    <div
                                        className="notif-card-main"
                                        onClick={() => handleOpenNotification(item)}
                                        role="button"
                                        tabIndex={0}
                                        onKeyDown={(e) => {
                                            if (e.key === "Enter" || e.key === " ") {
                                                e.preventDefault();
                                                handleOpenNotification(item);
                                            }
                                        }}
                                    >
                                        <div className="notif-card-icon">
                                            <Icon size={20} />
                                        </div>

                                        <div className="notif-card-content">
                                            <div className="notif-card-top">
                                                <h3 className="notif-card-title">{item.title}</h3>
                                                {!item.readStatus && (
                                                    <span className="notif-badge-unread">Unread</span>
                                                )}
                                                {warning && (
                                                    <span className="notif-badge-warning">Important Alert</span>
                                                )}
                                                <span className="notif-badge-type">
                                                    {formatNotificationTypeLabel(item.notificationType)}
                                                </span>
                                            </div>

                                            <p className="notif-card-message">{item.message}</p>

                                            <div className="notif-card-meta">
                                                {formatDateTime(item.createdAt)}
                                            </div>
                                        </div>
                                    </div>

                                    <div className="notif-card-actions">
                                        {!item.readStatus && (
                                            <button
                                                type="button"
                                                className="notif-btn"
                                                disabled={busyId === item.id}
                                                onClick={() => handleMarkAsRead(item.id)}
                                            >
                                                <Check size={14} />
                                                {busyId === item.id ? "Saving..." : "Mark Read"}
                                            </button>
                                        )}
                                    </div>
                                </div>
                            );
                        })}
                    </div>
                )}

                {totalPages > 0 && (
                    <div className="notif-pagination">
                        <span>
                            Page {page + 1} of {totalPages} ({totalElements} total)
                        </span>
                        <div className="notif-actions">
                            <button
                                type="button"
                                className="notif-btn"
                                disabled={page <= 0 || loading}
                                onClick={() => setPage((p) => Math.max(0, p - 1))}
                            >
                                Previous
                            </button>
                            <button
                                type="button"
                                className="notif-btn"
                                disabled={page + 1 >= totalPages || loading}
                                onClick={() => setPage((p) => p + 1)}
                            >
                                Next
                            </button>
                        </div>
                    </div>
                )}
            </div>
        </DashboardLayout>
    );
}
