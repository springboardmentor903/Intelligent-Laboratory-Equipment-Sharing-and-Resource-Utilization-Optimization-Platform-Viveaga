import { useCallback, useEffect, useMemo, useState } from "react";
import { useNavigate } from "react-router-dom";
import {
    CalendarClock,
    Plus,
    RefreshCw,
    Search,
    Pencil,
    Trash2,
    Power,
    ExternalLink,
    X,
    CheckCircle2,
    AlertTriangle,
} from "lucide-react";
import api from "../api";
import DashboardLayout from "../dashboards/DashboardLayout";
import "./PreventiveSchedules.css";

const getApiError = (err, fallback) =>
    err.response?.data?.message ||
    err.response?.data?.error ||
    (typeof err.response?.data === "string" && err.response.data) ||
    fallback;

const formatDate = (value) => {
    if (!value) return "—";
    const date = new Date(value);
    if (Number.isNaN(date.getTime())) return value;
    return date.toLocaleDateString("en-IN", { dateStyle: "medium" });
};

const emptyForm = {
    equipmentId: "",
    title: "",
    description: "",
    repeatIntervalDays: "30",
    lastCompletedDate: "",
    nextDueDate: "",
};

export default function PreventiveSchedules() {
    const navigate = useNavigate();
    const role = (sessionStorage.getItem("userRole") || "").toUpperCase();
    const isManager = role === "LAB_MANAGER";

    const [schedules, setSchedules] = useState([]);
    const [equipmentList, setEquipmentList] = useState([]);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState("");
    const [notice, setNotice] = useState("");

    // Filters
    const [search, setSearch] = useState("");
    const [conditionFilter, setConditionFilter] = useState("");
    const [statusFilter, setStatusFilter] = useState("");
    const [equipmentFilter, setEquipmentFilter] = useState("");

    // Create/Edit modal
    const [showModal, setShowModal] = useState(false);
    const [editingId, setEditingId] = useState(null);
    const [form, setForm] = useState(emptyForm);
    const [saving, setSaving] = useState(false);
    const [formError, setFormError] = useState("");

    // Delete confirm modal
    const [deleteTarget, setDeleteTarget] = useState(null);
    const [deleting, setDeleting] = useState(false);

    const loadSchedules = useCallback(async () => {
        setLoading(true);
        setError("");
        try {
            const res = await api.get("/maintenance/schedules");
            setSchedules(Array.isArray(res.data) ? res.data : []);
        } catch (err) {
            setError(getApiError(err, "Unable to load preventive schedules."));
        } finally {
            setLoading(false);
        }
    }, []);

    useEffect(() => {
        let active = true;
        Promise.resolve().then(async () => {
            if (!active) return;
            await loadSchedules();
        });
        api.get("/equipment", { params: { page: 0, size: 100 } })
            .then((res) => {
                if (!active) return;
                const data = res.data;
                setEquipmentList(Array.isArray(data) ? data : data?.content || []);
            })
            .catch(() => {});
        return () => {
            active = false;
        };
    }, [loadSchedules]);

    const filteredSchedules = useMemo(() => {
        const q = search.trim().toLowerCase();
        return schedules.filter((s) => {
            if (conditionFilter && s.condition !== conditionFilter) return false;
            if (statusFilter && s.status !== statusFilter) return false;
            if (equipmentFilter && String(s.equipmentId) !== equipmentFilter) {
                return false;
            }
            if (q) {
                const hay = [
                    s.title,
                    s.description,
                    s.equipmentName,
                    s.equipmentAssetTag,
                    s.departmentName,
                ]
                    .filter(Boolean)
                    .join(" ")
                    .toLowerCase();
                if (!hay.includes(q)) return false;
            }
            return true;
        });
    }, [schedules, search, conditionFilter, statusFilter, equipmentFilter]);

    const openCreate = () => {
        setEditingId(null);
        setForm(emptyForm);
        setFormError("");
        setShowModal(true);
    };

    const openEdit = (schedule) => {
        setEditingId(schedule.id);
        setForm({
            equipmentId: String(schedule.equipmentId || ""),
            title: schedule.title || "",
            description: schedule.description || "",
            repeatIntervalDays: String(schedule.repeatIntervalDays || 30),
            lastCompletedDate: schedule.lastCompletedDate || "",
            nextDueDate: schedule.nextDueDate || "",
        });
        setFormError("");
        setShowModal(true);
    };

    const handleSave = async (e) => {
        e.preventDefault();
        setFormError("");
        setNotice("");

        if (!form.equipmentId || !form.title.trim() || !form.nextDueDate) {
            setFormError("Equipment, title, and next due date are required.");
            return;
        }

        const interval = Number(form.repeatIntervalDays);
        if (!Number.isInteger(interval) || interval < 1) {
            setFormError("Repeat interval must be at least 1 day.");
            return;
        }

        const payload = {
            equipmentId: Number(form.equipmentId),
            title: form.title.trim(),
            description: form.description.trim() || null,
            repeatIntervalDays: interval,
            lastCompletedDate: form.lastCompletedDate || null,
            nextDueDate: form.nextDueDate,
        };

        setSaving(true);
        try {
            if (editingId) {
                await api.put(`/maintenance/schedules/${editingId}`, payload);
                setNotice("Preventive schedule updated successfully.");
            } else {
                await api.post("/maintenance/schedules", payload);
                setNotice("Preventive schedule created successfully.");
            }
            setShowModal(false);
            await loadSchedules();
        } catch (err) {
            setFormError(getApiError(err, "Failed to save preventive schedule."));
        } finally {
            setSaving(false);
        }
    };

    const handleToggleActive = async (schedule) => {
        setError("");
        setNotice("");
        const action =
            schedule.status === "ACTIVE" ? "deactivate" : "activate";
        try {
            await api.patch(`/maintenance/schedules/${schedule.id}/${action}`);
            setNotice(
                `Schedule "${schedule.title}" ${
                    action === "activate" ? "activated" : "deactivated"
                }.`
            );
            await loadSchedules();
        } catch (err) {
            setError(getApiError(err, `Failed to ${action} schedule.`));
        }
    };

    const handleDelete = async () => {
        if (!deleteTarget) return;
        setDeleting(true);
        setError("");
        setNotice("");
        try {
            await api.delete(`/maintenance/schedules/${deleteTarget.id}`);
            setNotice(`Schedule "${deleteTarget.title}" deleted.`);
            setDeleteTarget(null);
            await loadSchedules();
        } catch (err) {
            setError(getApiError(err, "Failed to delete schedule."));
            setDeleteTarget(null);
        } finally {
            setDeleting(false);
        }
    };

    const overdueCount = schedules.filter((s) => s.condition === "OVERDUE").length;
    const dueSoonCount = schedules.filter((s) => s.condition === "DUE_SOON").length;
    const activeCount = schedules.filter((s) => s.status === "ACTIVE").length;

    return (
        <DashboardLayout title="Preventive Maintenance Schedules">
            <div className="pms-page">
                <div className="pms-header">
                    <div>
                        <h2>Preventive Maintenance Schedules</h2>
                        <p>
                            Configure recurring preventive maintenance intervals
                            and track due dates.
                        </p>
                    </div>

                    <div className="pms-header-actions">
                        {isManager && (
                            <button
                                type="button"
                                className="pms-btn-primary"
                                onClick={openCreate}
                            >
                                <Plus size={17} />
                                Create Schedule
                            </button>
                        )}
                        <button
                            type="button"
                            className="pms-btn-secondary"
                            onClick={loadSchedules}
                            disabled={loading}
                        >
                            <RefreshCw size={16} />
                            Refresh
                        </button>
                    </div>
                </div>

                {notice && (
                    <div className="pms-success" role="status">
                        <CheckCircle2 size={18} />
                        <span>{notice}</span>
                    </div>
                )}

                {error && (
                    <div className="pms-error" role="alert">
                        <AlertTriangle size={18} />
                        <span>{error}</span>
                    </div>
                )}

                {/* SUMMARY CARDS */}
                <div className="pms-stats">
                    <div className="pms-stat-card">
                        <span>Total Schedules</span>
                        <strong>{schedules.length}</strong>
                    </div>
                    <div className="pms-stat-card">
                        <span>Active</span>
                        <strong>{activeCount}</strong>
                    </div>
                    <div className="pms-stat-card">
                        <span>Due Soon (7 days)</span>
                        <strong>{dueSoonCount}</strong>
                    </div>
                    <div className="pms-stat-card">
                        <span>Overdue</span>
                        <strong>{overdueCount}</strong>
                    </div>
                </div>

                {/* FILTERS */}
                <div className="pms-filters">
                    <div className="pms-search">
                        <Search size={16} />
                        <input
                            type="text"
                            placeholder="Search title, equipment, asset tag..."
                            value={search}
                            onChange={(e) => setSearch(e.target.value)}
                        />
                    </div>

                    <select
                        value={conditionFilter}
                        onChange={(e) => setConditionFilter(e.target.value)}
                    >
                        <option value="">All Conditions</option>
                        <option value="OK">OK</option>
                        <option value="DUE_SOON">Due Soon</option>
                        <option value="OVERDUE">Overdue</option>
                    </select>

                    <select
                        value={statusFilter}
                        onChange={(e) => setStatusFilter(e.target.value)}
                    >
                        <option value="">All Active States</option>
                        <option value="ACTIVE">Active</option>
                        <option value="INACTIVE">Inactive</option>
                    </select>

                    <select
                        value={equipmentFilter}
                        onChange={(e) => setEquipmentFilter(e.target.value)}
                    >
                        <option value="">All Equipment</option>
                        {equipmentList.map((eq) => (
                            <option key={eq.id} value={String(eq.id)}>
                                {eq.name} ({eq.assetTag})
                            </option>
                        ))}
                    </select>
                </div>

                {/* LIST */}
                {loading ? (
                    <div className="pms-empty">Loading preventive schedules...</div>
                ) : filteredSchedules.length === 0 ? (
                    <div className="pms-empty">
                        <CalendarClock size={36} />
                        <h3>No preventive maintenance schedules</h3>
                        <p>
                            {isManager
                                ? "Create a schedule to automatically generate preventive work orders before due dates."
                                : "No schedules match the selected filters."}
                        </p>
                    </div>
                ) : (
                    <div className="pms-list">
                        {filteredSchedules.map((s) => (
                            <article key={s.id} className="pms-card">
                                <div className="pms-card-top">
                                    <div>
                                        <h3>{s.title}</h3>
                                        <p>
                                            {s.equipmentName} (
                                            {s.equipmentAssetTag || "No tag"}) ·{" "}
                                            {s.departmentName || "—"}
                                        </p>
                                    </div>

                                    <div className="pms-badges">
                                        <span
                                            className={`pms-badge cond-${(
                                                s.condition || "ok"
                                            ).toLowerCase()}`}
                                        >
                                            {s.condition?.replaceAll("_", " ") ||
                                                "OK"}
                                        </span>
                                        <span
                                            className={`pms-badge state-${(
                                                s.status || "active"
                                            ).toLowerCase()}`}
                                        >
                                            {s.status}
                                        </span>
                                    </div>
                                </div>

                                {s.description && (
                                    <p className="pms-desc">{s.description}</p>
                                )}

                                <div className="pms-meta">
                                    <div>
                                        <span>Repeat Interval</span>
                                        <strong>
                                            Every {s.repeatIntervalDays} days
                                        </strong>
                                    </div>
                                    <div>
                                        <span>Last Completed</span>
                                        <strong>
                                            {formatDate(s.lastCompletedDate)}
                                        </strong>
                                    </div>
                                    <div>
                                        <span>Next Due Date</span>
                                        <strong>{formatDate(s.nextDueDate)}</strong>
                                    </div>
                                    <div>
                                        <span>Related Work Order</span>
                                        <strong>
                                            {s.activeWorkOrderId ? (
                                                <button
                                                    type="button"
                                                    className="pms-link-btn"
                                                    onClick={() =>
                                                        navigate(
                                                            `/work-orders/${s.activeWorkOrderId}`
                                                        )
                                                    }
                                                >
                                                    {s.activeWorkOrderNumber} (Active)
                                                    <ExternalLink size={13} />
                                                </button>
                                            ) : s.latestWorkOrderId ? (
                                                <button
                                                    type="button"
                                                    className="pms-link-btn"
                                                    onClick={() =>
                                                        navigate(
                                                            `/work-orders/${s.latestWorkOrderId}`
                                                        )
                                                    }
                                                >
                                                    {s.latestWorkOrderNumber} (
                                                    {s.latestWorkOrderStatus})
                                                    <ExternalLink size={13} />
                                                </button>
                                            ) : (
                                                "None generated yet"
                                            )}
                                        </strong>
                                    </div>
                                </div>

                                <div className="pms-card-actions">
                                    <button
                                        type="button"
                                        className="pms-btn-secondary"
                                        onClick={() =>
                                            navigate(
                                                `/work-orders?equipmentId=${s.equipmentId}`
                                            )
                                        }
                                    >
                                        <ExternalLink size={14} />
                                        Equipment Work Orders
                                    </button>

                                    {isManager && (
                                        <>
                                            <button
                                                type="button"
                                                className="pms-btn-secondary"
                                                onClick={() => openEdit(s)}
                                            >
                                                <Pencil size={14} />
                                                Edit
                                            </button>

                                            <button
                                                type="button"
                                                className="pms-btn-secondary"
                                                onClick={() =>
                                                    handleToggleActive(s)
                                                }
                                            >
                                                <Power size={14} />
                                                {s.status === "ACTIVE"
                                                    ? "Deactivate"
                                                    : "Activate"}
                                            </button>

                                            <button
                                                type="button"
                                                className="pms-btn-danger"
                                                onClick={() => setDeleteTarget(s)}
                                            >
                                                <Trash2 size={14} />
                                                Delete
                                            </button>
                                        </>
                                    )}
                                </div>
                            </article>
                        ))}
                    </div>
                )}

                {/* CREATE / EDIT MODAL */}
                {isManager && showModal && (
                    <div
                        className="pms-modal-overlay"
                        onClick={() => !saving && setShowModal(false)}
                    >
                        <div
                            className="pms-modal"
                            onClick={(e) => e.stopPropagation()}
                        >
                            <div className="pms-modal-header">
                                <div>
                                    <h3>
                                        {editingId
                                            ? "Edit Preventive Schedule"
                                            : "Create Preventive Schedule"}
                                    </h3>
                                    <p>
                                        Scheduler checks daily at 1:00 AM for
                                        schedules due within 7 days.
                                    </p>
                                </div>
                                <button
                                    type="button"
                                    className="pms-modal-close"
                                    onClick={() => setShowModal(false)}
                                    disabled={saving}
                                >
                                    <X size={18} />
                                </button>
                            </div>

                            <form className="pms-form" onSubmit={handleSave}>
                                <label>
                                    Equipment *
                                    <select
                                        value={form.equipmentId}
                                        onChange={(e) =>
                                            setForm((p) => ({
                                                ...p,
                                                equipmentId: e.target.value,
                                            }))
                                        }
                                        required
                                    >
                                        <option value="">
                                            -- Select Equipment --
                                        </option>
                                        {equipmentList.map((eq) => (
                                            <option key={eq.id} value={String(eq.id)}>
                                                {eq.name} — {eq.assetTag}
                                            </option>
                                        ))}
                                    </select>
                                </label>

                                <label>
                                    Schedule Title *
                                    <input
                                        type="text"
                                        value={form.title}
                                        onChange={(e) =>
                                            setForm((p) => ({
                                                ...p,
                                                title: e.target.value,
                                            }))
                                        }
                                        maxLength={150}
                                        placeholder="e.g. Quarterly Optics Cleaning"
                                        required
                                    />
                                </label>

                                <label>
                                    Description
                                    <textarea
                                        rows={3}
                                        maxLength={2000}
                                        value={form.description}
                                        onChange={(e) =>
                                            setForm((p) => ({
                                                ...p,
                                                description: e.target.value,
                                            }))
                                        }
                                        placeholder="Checklist or instructions for preventive maintenance..."
                                    />
                                </label>

                                <div className="pms-form-row">
                                    <label>
                                        Repeat Interval (Days) *
                                        <input
                                            type="number"
                                            min="1"
                                            step="1"
                                            value={form.repeatIntervalDays}
                                            onChange={(e) =>
                                                setForm((p) => ({
                                                    ...p,
                                                    repeatIntervalDays:
                                                        e.target.value,
                                                }))
                                            }
                                            required
                                        />
                                    </label>

                                    <label>
                                        Last Completed Date
                                        <input
                                            type="date"
                                            value={form.lastCompletedDate}
                                            onChange={(e) =>
                                                setForm((p) => ({
                                                    ...p,
                                                    lastCompletedDate:
                                                        e.target.value,
                                                }))
                                            }
                                        />
                                    </label>
                                </div>

                                <label>
                                    Next Due Date *
                                    <input
                                        type="date"
                                        value={form.nextDueDate}
                                        onChange={(e) =>
                                            setForm((p) => ({
                                                ...p,
                                                nextDueDate: e.target.value,
                                            }))
                                        }
                                        required
                                    />
                                </label>

                                {formError && (
                                    <div className="pms-error">{formError}</div>
                                )}

                                <div className="pms-form-actions">
                                    <button
                                        type="button"
                                        className="pms-btn-secondary"
                                        onClick={() => setShowModal(false)}
                                        disabled={saving}
                                    >
                                        Cancel
                                    </button>
                                    <button
                                        type="submit"
                                        className="pms-btn-primary"
                                        disabled={saving}
                                    >
                                        {saving
                                            ? "Saving..."
                                            : editingId
                                            ? "Save Changes"
                                            : "Create Schedule"}
                                    </button>
                                </div>
                            </form>
                        </div>
                    </div>
                )}

                {/* DELETE CONFIRMATION */}
                {isManager && deleteTarget && (
                    <div
                        className="pms-modal-overlay"
                        onClick={() => !deleting && setDeleteTarget(null)}
                    >
                        <div
                            className="pms-modal"
                            onClick={(e) => e.stopPropagation()}
                        >
                            <div className="pms-modal-header">
                                <div>
                                    <h3>Delete Preventive Schedule</h3>
                                    <p>{deleteTarget.title}</p>
                                </div>
                            </div>
                            <div className="pms-form">
                                <p style={{ margin: 0, fontSize: 14 }}>
                                    Are you sure you want to delete this
                                    preventive maintenance schedule for{" "}
                                    <strong>{deleteTarget.equipmentName}</strong>?
                                </p>
                                <div className="pms-form-actions">
                                    <button
                                        type="button"
                                        className="pms-btn-secondary"
                                        onClick={() => setDeleteTarget(null)}
                                        disabled={deleting}
                                    >
                                        Cancel
                                    </button>
                                    <button
                                        type="button"
                                        className="pms-btn-danger"
                                        onClick={handleDelete}
                                        disabled={deleting}
                                    >
                                        {deleting ? "Deleting..." : "Delete"}
                                    </button>
                                </div>
                            </div>
                        </div>
                    </div>
                )}
            </div>
        </DashboardLayout>
    );
}
