import { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import { AlertCircle, BellRing, CheckCircle2, Smartphone, Trash2 } from "lucide-react";

import api from "../api";
import DashboardLayout from "../dashboards/DashboardLayout";
import {
    clearStoredPushToken,
    getStoredPushToken,
    isPushSupported,
    requestPushRegistrationToken,
} from "../firebaseConfig";
import "./Notifications.css";

function extractErrorMessage(err, fallback) {
    const data = err?.response?.data;
    if (typeof data === "string" && data.trim()) return data;
    if (data?.message) return data.message;
    if (data?.error) return data.error;
    return fallback;
}

export default function NotificationPreferences() {
    const [loading, setLoading] = useState(true);
    const [saving, setSaving] = useState(false);
    const [pushSupported, setPushSupported] = useState(true);
    const [error, setError] = useState("");
    const [success, setSuccess] = useState("");
    const [pushWarning, setPushWarning] = useState("");

    const [prefs, setPrefs] = useState({
        inAppEnabled: true,
        emailEnabled: true,
        smsEnabled: false,
        pushEnabled: false,
        phoneNumberRegistered: false,
        maskedPhoneNumber: null,
    });

    const [devices, setDevices] = useState([]);

    useEffect(() => {
        let active = true;
        const run = async () => {
            try {
                const [prefRes, devRes, supported] = await Promise.all([
                    api.get("/notification-preferences"),
                    api.get("/notification-devices"),
                    isPushSupported(),
                ]);
                if (!active) return;
                setPrefs({
                    inAppEnabled: true,
                    emailEnabled: Boolean(prefRes.data?.emailEnabled),
                    smsEnabled: Boolean(prefRes.data?.smsEnabled),
                    pushEnabled: Boolean(prefRes.data?.pushEnabled),
                    phoneNumberRegistered: Boolean(prefRes.data?.phoneNumberRegistered),
                    maskedPhoneNumber: prefRes.data?.maskedPhoneNumber || null,
                });
                setDevices(Array.isArray(devRes.data) ? devRes.data : []);
                setPushSupported(supported);
                setError("");
            } catch (err) {
                if (active) {
                    setError(extractErrorMessage(err, "Unable to load notification preferences."));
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
    }, []);

    const persistPreferences = async (nextEmail, nextSms, nextPush) => {
        setSaving(true);
        setError("");
        setSuccess("");
        try {
            const res = await api.put("/notification-preferences", {
                inAppEnabled: true,
                emailEnabled: nextEmail,
                smsEnabled: nextSms,
                pushEnabled: nextPush,
            });
            setPrefs({
                inAppEnabled: true,
                emailEnabled: Boolean(res.data?.emailEnabled),
                smsEnabled: Boolean(res.data?.smsEnabled),
                pushEnabled: Boolean(res.data?.pushEnabled),
                phoneNumberRegistered: Boolean(res.data?.phoneNumberRegistered),
                maskedPhoneNumber: res.data?.maskedPhoneNumber || null,
            });
            setSuccess("Notification preferences saved.");
            return true;
        } catch (err) {
            setError(extractErrorMessage(err, "Unable to save notification preferences."));
            return false;
        } finally {
            setSaving(false);
        }
    };

    const handleToggleEmail = async () => {
        if (saving) return;
        await persistPreferences(!prefs.emailEnabled, prefs.smsEnabled, prefs.pushEnabled);
    };

    const handleToggleSms = async () => {
        if (saving) return;
        await persistPreferences(prefs.emailEnabled, !prefs.smsEnabled, prefs.pushEnabled);
    };

    const handleTogglePush = async () => {
        if (saving) return;
        setError("");
        setSuccess("");
        setPushWarning("");

        if (!prefs.pushEnabled) {
            setSaving(true);
            try {
                const tokenResult = await requestPushRegistrationToken();
                if (!tokenResult.ok) {
                    setPushWarning(tokenResult.message);
                    // Keep push preference OFF because permission/token registration did not complete.
                    return;
                }

                await api.post("/notification-devices/register", {
                    deviceToken: tokenResult.token,
                    platform: tokenResult.platform || "WEB",
                });

                const ok = await persistPreferences(prefs.emailEnabled, prefs.smsEnabled, true);
                if (ok) {
                    const devRes = await api.get("/notification-devices");
                    setDevices(Array.isArray(devRes.data) ? devRes.data : []);
                }
            } catch (err) {
                setError(
                    extractErrorMessage(err, "Failed to register this device for push notifications.")
                );
            } finally {
                setSaving(false);
            }
        } else {
            setSaving(true);
            try {
                const currentToken = getStoredPushToken();
                if (currentToken) {
                    await api.post("/notification-devices/unregister", {
                        deviceToken: currentToken,
                    });
                    clearStoredPushToken();
                }
                const ok = await persistPreferences(prefs.emailEnabled, prefs.smsEnabled, false);
                if (ok) {
                    const devRes = await api.get("/notification-devices");
                    setDevices(Array.isArray(devRes.data) ? devRes.data : []);
                }
            } catch (err) {
                setError(extractErrorMessage(err, "Unable to disable push notifications cleanly."));
            } finally {
                setSaving(false);
            }
        }
    };

    const handleRemoveDevice = async (deviceId) => {
        setError("");
        setSuccess("");
        try {
            await api.delete(`/notification-devices/${deviceId}`);
            setDevices((prev) => prev.filter((d) => d.id !== deviceId));
            setSuccess("Device removed.");
        } catch (err) {
            setError(extractErrorMessage(err, "Unable to remove registered device."));
        }
    };

    return (
        <DashboardLayout title="Notification Preferences">
            <div className="notif-page">
                {error && (
                    <div className="notif-banner notif-banner-error" role="alert">
                        <span style={{ display: "inline-flex", alignItems: "center", gap: 8 }}>
                            <AlertCircle size={16} />
                            {error}
                        </span>
                    </div>
                )}

                {pushWarning && (
                    <div className="notif-banner notif-banner-warning" role="status">
                        <span>{pushWarning}</span>
                    </div>
                )}

                {success && (
                    <div className="notif-banner notif-banner-success" role="status">
                        <span style={{ display: "inline-flex", alignItems: "center", gap: 8 }}>
                            <CheckCircle2 size={16} />
                            {success}
                        </span>
                    </div>
                )}

                {loading ? (
                    <div className="notif-state-box">Loading notification preferences...</div>
                ) : (
                    <>
                        <div className="pref-card">
                            <div className="pref-row">
                                <div className="pref-row-info">
                                    <h3>In-App Notifications (Always On)</h3>
                                    <p>
                                        Real-time bell badge updates and your Notification Center inbox remain active at all times.
                                    </p>
                                </div>
                                <label className="pref-switch" title="In-app notifications cannot be disabled">
                                    <input
                                        type="checkbox"
                                        checked={true}
                                        disabled
                                        aria-label="In-app notifications (always enabled)"
                                    />
                                    <span className="pref-slider" />
                                </label>
                            </div>

                            <div className="pref-row">
                                <div className="pref-row-info">
                                    <h3>Email Notifications</h3>
                                    <p>
                                        Receive emails with booking updates, maintenance schedules, calibration expiry alerts, and sharing approvals.
                                    </p>
                                </div>
                                <label className="pref-switch">
                                    <input
                                        type="checkbox"
                                        checked={prefs.emailEnabled}
                                        disabled={saving}
                                        onChange={handleToggleEmail}
                                        aria-label="Email Notifications"
                                    />
                                    <span className="pref-slider" />
                                </label>
                            </div>

                            <div className="pref-row">
                                <div className="pref-row-info">
                                    <h3>SMS Notifications</h3>
                                    <p>
                                        Receive text alerts on your registered phone number for urgent bookings, waitlist offers, and critical equipment updates.
                                    </p>
                                    {prefs.phoneNumberRegistered ? (
                                        <p className="pref-helper-note" style={{ color: "#15803d" }}>
                                            Registered number: {prefs.maskedPhoneNumber} (<Link to="/profile">Update in Profile</Link>)
                                        </p>
                                    ) : (
                                        <p className="pref-helper-note">
                                            No phone number registered.{" "}
                                            <Link to="/profile">Add your phone number in Profile</Link> to enable SMS notifications.
                                        </p>
                                    )}
                                </div>
                                <label className="pref-switch">
                                    <input
                                        type="checkbox"
                                        checked={prefs.smsEnabled}
                                        disabled={saving || !prefs.phoneNumberRegistered}
                                        onChange={handleToggleSms}
                                        aria-label="SMS Notifications"
                                    />
                                    <span className="pref-slider" />
                                </label>
                            </div>

                            <div className="pref-row">
                                <div className="pref-row-info">
                                    <h3>Push Notifications</h3>
                                    <p>
                                        Receive browser push alerts when new notifications arrive, even while working in another tab.
                                    </p>
                                    {!pushSupported && (
                                        <p className="pref-helper-note">
                                            Push notifications are not supported by this browser environment.
                                        </p>
                                    )}
                                </div>
                                <label className="pref-switch">
                                    <input
                                        type="checkbox"
                                        checked={prefs.pushEnabled}
                                        disabled={saving || (!prefs.pushEnabled && !pushSupported)}
                                        onChange={handleTogglePush}
                                        aria-label="Push Notifications"
                                    />
                                    <span className="pref-slider" />
                                </label>
                            </div>

                            {saving && (
                                <p style={{ margin: 0, fontSize: 13, color: "#2563eb", fontWeight: 600 }}>
                                    Saving preference changes...
                                </p>
                            )}
                        </div>

                        <div className="pref-card">
                            <div style={{ display: "flex", alignItems: "center", justifyContent: "space-between" }}>
                                <div style={{ display: "flex", alignItems: "center", gap: 8 }}>
                                    <BellRing size={18} />
                                    <h3 style={{ margin: 0, fontSize: 16 }}>Registered Push Devices</h3>
                                </div>
                                <span style={{ fontSize: 13, color: "#64748b" }}>
                                    {devices.length} registered
                                </span>
                            </div>

                            {devices.length === 0 ? (
                                <p style={{ margin: 0, fontSize: 13.5, color: "#64748b" }}>
                                    No browser push devices are currently registered to your account.
                                </p>
                            ) : (
                                <div className="notif-list">
                                    {devices.map((device) => (
                                        <div key={device.id} className="pref-row">
                                            <div style={{ display: "flex", alignItems: "center", gap: 10 }}>
                                                <Smartphone size={18} />
                                                <div>
                                                    <strong>{device.platform || "WEB"}</strong>{" "}
                                                    <span style={{ fontSize: 13, color: "#64748b" }}>
                                                        ({device.tokenPreview})
                                                    </span>
                                                </div>
                                            </div>
                                            <button
                                                type="button"
                                                className="notif-btn"
                                                onClick={() => handleRemoveDevice(device.id)}
                                            >
                                                <Trash2 size={14} />
                                                Remove
                                            </button>
                                        </div>
                                    ))}
                                </div>
                            )}
                        </div>
                    </>
                )}
            </div>
        </DashboardLayout>
    );
}
