import { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import { AlertCircle, CheckCircle2, Save, UserRound } from "lucide-react";

import api from "../api";
import DashboardLayout from "../dashboards/DashboardLayout";
import "./Notifications.css";

function extractErrorMessage(err, fallback) {
    const data = err?.response?.data;
    if (typeof data === "string" && data.trim()) return data;
    if (data?.message) return data.message;
    if (data?.error) return data.error;
    return fallback;
}

export default function ProfilePage() {
    const [loading, setLoading] = useState(true);
    const [saving, setSaving] = useState(false);
    const [error, setError] = useState("");
    const [success, setSuccess] = useState("");

    const [profile, setProfile] = useState({
        fullName: "",
        email: "",
        role: "",
        phoneNumber: "",
        institutionName: "",
        departmentName: "",
    });

    useEffect(() => {
        let active = true;
        const run = async () => {
            try {
                const res = await api.get("/profile");
                if (!active) return;
                const data = res.data || {};
                setProfile({
                    fullName: data.fullName || "",
                    email: data.email || "",
                    role: data.role || "",
                    phoneNumber: data.phoneNumber || "",
                    institutionName: data.institutionName || "Not assigned",
                    departmentName: data.departmentName || "Not assigned",
                });
                setError("");
            } catch (err) {
                if (active) {
                    setError(extractErrorMessage(err, "Unable to load profile details."));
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

    const handleSubmit = async (e) => {
        e.preventDefault();
        setSaving(true);
        setError("");
        setSuccess("");
        try {
            const res = await api.put("/profile", {
                fullName: profile.fullName,
                phoneNumber: profile.phoneNumber,
            });
            const data = res.data || {};
            setProfile((prev) => ({
                ...prev,
                fullName: data.fullName || "",
                phoneNumber: data.phoneNumber || "",
            }));
            if (data.fullName) {
                sessionStorage.setItem("userName", data.fullName);
            }
            setSuccess("Profile updated successfully.");
        } catch (err) {
            setError(extractErrorMessage(err, "Failed to update profile."));
        } finally {
            setSaving(false);
        }
    };

    return (
        <DashboardLayout title="My Profile">
            <div className="notif-page">
                {error && (
                    <div className="notif-banner notif-banner-error" role="alert">
                        <span style={{ display: "inline-flex", alignItems: "center", gap: 8 }}>
                            <AlertCircle size={16} />
                            {error}
                        </span>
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
                    <div className="notif-state-box">Loading profile...</div>
                ) : (
                    <form className="pref-card" onSubmit={handleSubmit}>
                        <div style={{ display: "flex", alignItems: "center", gap: 10 }}>
                            <UserRound size={20} />
                            <h2 style={{ margin: 0, fontSize: 18 }}>Account & Contact Details</h2>
                        </div>

                        <div className="profile-grid">
                            <div className="profile-field">
                                <label htmlFor="profile-full-name">Full Name</label>
                                <input
                                    id="profile-full-name"
                                    className="profile-input"
                                    type="text"
                                    value={profile.fullName}
                                    onChange={(e) =>
                                        setProfile((p) => ({ ...p, fullName: e.target.value }))
                                    }
                                    required
                                />
                            </div>

                            <div className="profile-field">
                                <label htmlFor="profile-phone">Phone Number (for SMS Alerts)</label>
                                <input
                                    id="profile-phone"
                                    className="profile-input"
                                    type="tel"
                                    placeholder="+91 9876543210"
                                    value={profile.phoneNumber}
                                    onChange={(e) =>
                                        setProfile((p) => ({ ...p, phoneNumber: e.target.value }))
                                    }
                                />
                            </div>

                            <div className="profile-field">
                                <label htmlFor="profile-email">Email</label>
                                <input
                                    id="profile-email"
                                    className="profile-input"
                                    type="text"
                                    value={profile.email}
                                    readOnly
                                />
                            </div>

                            <div className="profile-field">
                                <label htmlFor="profile-role">Role</label>
                                <input
                                    id="profile-role"
                                    className="profile-input"
                                    type="text"
                                    value={profile.role}
                                    readOnly
                                />
                            </div>

                            <div className="profile-field">
                                <label htmlFor="profile-inst">Institution</label>
                                <input
                                    id="profile-inst"
                                    className="profile-input"
                                    type="text"
                                    value={profile.institutionName}
                                    readOnly
                                />
                            </div>

                            <div className="profile-field">
                                <label htmlFor="profile-dept">Department</label>
                                <input
                                    id="profile-dept"
                                    className="profile-input"
                                    type="text"
                                    value={profile.departmentName}
                                    readOnly
                                />
                            </div>
                        </div>

                        <div className="notif-actions" style={{ justifyContent: "space-between" }}>
                            <Link to="/notification-preferences" className="notification-link-btn">
                                Go to Notification Preferences
                            </Link>

                            <button
                                type="submit"
                                className="notif-btn notif-btn-primary"
                                disabled={saving}
                            >
                                <Save size={15} />
                                {saving ? "Saving..." : "Save Profile"}
                            </button>
                        </div>
                    </form>
                )}
            </div>
        </DashboardLayout>
    );
}
