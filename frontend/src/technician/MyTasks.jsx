import { useCallback, useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import {
    ListTodo,
    RefreshCw,
    Search,
    Play,
    CheckCircle,
    AlertTriangle,
    Clock,
    CalendarDays,
    ExternalLink,
    ChevronLeft,
    ChevronRight,
    X,
} from "lucide-react";
import api from "../api";
import DashboardLayout from "../dashboards/DashboardLayout";
import FileUploadField from "../components/FileUploadField";
import "./MyTasks.css";

const getApiError = (err, fallback) =>
    err.response?.data?.message ||
    err.response?.data?.error ||
    (typeof err.response?.data === "string" && err.response.data) ||
    fallback;

const formatDate = (value) => {
    if (!value) return "—";
    const date = new Date(value);
    if (Number.isNaN(date.getTime())) return value;
    return date.toLocaleString("en-IN", {
        dateStyle: "medium",
        ...(typeof value === "string" && value.includes("T")
            ? { timeStyle: "short" }
            : {}),
    });
};

const BUCKETS = [
    { key: "ALL", label: "All Active" },
    { key: "OVERDUE", label: "Overdue" },
    { key: "TODAY", label: "Today" },
    { key: "THIS_WEEK", label: "This Week" },
    { key: "LATER", label: "Later" },
];

export default function MyTasks() {
    const navigate = useNavigate();

    const [summary, setSummary] = useState(null);
    const [tasks, setTasks] = useState([]);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState("");
    const [notice, setNotice] = useState("");

    const [bucket, setBucket] = useState("ALL");
    const [statusFilter, setStatusFilter] = useState("");
    const [typeFilter, setTypeFilter] = useState("");
    const [priorityFilter, setPriorityFilter] = useState("");
    const [search, setSearch] = useState("");
    const [page, setPage] = useState(0);
    const [size, setSize] = useState(10);
    const [totalPages, setTotalPages] = useState(0);
    const [totalElements, setTotalElements] = useState(0);

    // Start Modal
    const [startTarget, setStartTarget] = useState(null);
    const [startExpectedEndAt, setStartExpectedEndAt] = useState("");
    const [startNotes, setStartNotes] = useState("");
    const [startPreview, setStartPreview] = useState(null);
    const [startLoading, setStartLoading] = useState(false);
    const [startError, setStartError] = useState("");

    // Complete Modal
    const [completeTarget, setCompleteTarget] = useState(null);
    const [resolutionNotes, setResolutionNotes] = useState("");
    const [actualCost, setActualCost] = useState("");
    const [calDate, setCalDate] = useState(new Date().toISOString().slice(0, 10));
    const [calNextDueDate, setCalNextDueDate] = useState("");
    const [calResults, setCalResults] = useState("PASSED");
    const [calCertificateNumber, setCalCertificateNumber] = useState("");
    const [calPerformedBy, setCalPerformedBy] = useState(
        sessionStorage.getItem("userName") || ""
    );
    const [uploadedFiles, setUploadedFiles] = useState([]);
    const [certificateFileId, setCertificateFileId] = useState(null);
    const [completing, setCompleting] = useState(false);
    const [completeError, setCompleteError] = useState("");

    const loadTasks = useCallback(async () => {
        setLoading(true);
        setError("");
        try {
            const params = {
                bucket,
                page,
                size,
            };
            if (statusFilter) params.status = statusFilter;
            if (typeFilter) params.type = typeFilter;
            if (priorityFilter) params.priority = priorityFilter;
            if (search.trim()) params.search = search.trim();

            const [tasksRes, summaryRes] = await Promise.all([
                api.get("/technician/tasks", { params }),
                api.get("/technician/tasks/summary"),
            ]);

            setTasks(tasksRes.data?.content || []);
            setTotalPages(tasksRes.data?.totalPages ?? 0);
            setTotalElements(tasksRes.data?.totalElements ?? 0);
            setSummary(summaryRes.data);
        } catch (err) {
            setError(getApiError(err, "Unable to load your assigned tasks."));
        } finally {
            setLoading(false);
        }
    }, [bucket, statusFilter, typeFilter, priorityFilter, search, page, size]);

    useEffect(() => {
        let active = true;
        Promise.resolve().then(async () => {
            if (!active) return;
            await loadTasks();
        });
        return () => {
            active = false;
        };
    }, [loadTasks]);

    const openStartModal = (task) => {
        setStartTarget(task);
        setStartExpectedEndAt("");
        setStartNotes("");
        setStartPreview(null);
        setStartError("");
    };

    const handlePreviewStart = async (e) => {
        e.preventDefault();
        if (!startTarget || !startExpectedEndAt) {
            setStartError("Expected maintenance end time is required.");
            return;
        }
        setStartLoading(true);
        setStartError("");
        try {
            const res = await api.get(
                `/maintenance/work-orders/${startTarget.workOrderId}/preview-start`,
                { params: { expectedEndAt: startExpectedEndAt } }
            );
            setStartPreview(res.data);
        } catch (err) {
            setStartError(getApiError(err, "Unable to preview booking impact."));
        } finally {
            setStartLoading(false);
        }
    };

    const handleConfirmStart = async () => {
        if (!startTarget) return;
        setStartLoading(true);
        setStartError("");
        setNotice("");
        try {
            await api.patch(
                `/maintenance/work-orders/${startTarget.workOrderId}/start`,
                {
                    expectedEndAt: startExpectedEndAt,
                    notes: startNotes.trim() || "Started from My Tasks",
                }
            );
            setNotice(`Work order ${startTarget.workOrderNumber} started.`);
            setStartTarget(null);
            await loadTasks();
        } catch (err) {
            setStartError(getApiError(err, "Failed to start work order."));
        } finally {
            setStartLoading(false);
        }
    };

    const openCompleteModal = (task) => {
        setCompleteTarget(task);
        setResolutionNotes("");
        setActualCost("");
        setCalDate(new Date().toISOString().slice(0, 10));
        setCalNextDueDate("");
        setCalResults("PASSED");
        setCalCertificateNumber("");
        setCalPerformedBy(sessionStorage.getItem("userName") || "");
        setUploadedFiles([]);
        setCertificateFileId(null);
        setCompleteError("");
    };

    const handleCompleteSubmit = async (e) => {
        e.preventDefault();
        if (!completeTarget) return;

        if (!resolutionNotes.trim()) {
            setCompleteError("Resolution notes are required.");
            return;
        }

        const payload = {
            resolutionNotes: resolutionNotes.trim(),
            actualCost: actualCost === "" ? null : Number(actualCost),
            notes: resolutionNotes.trim(),
        };

        if (completeTarget.type === "CALIBRATION") {
            if (!calDate || !calNextDueDate || !calCertificateNumber.trim() || !calResults.trim()) {
                setCompleteError(
                    "Calibration date, next due date, results, and certificate number are required."
                );
                return;
            }
            if (calNextDueDate < calDate) {
                setCompleteError("Next due date cannot be before calibration date.");
                return;
            }
            payload.calibrationDate = calDate;
            payload.nextDueDate = calNextDueDate;
            payload.calibrationResults = calResults.trim();
            payload.certificateNumber = calCertificateNumber.trim();
            payload.performedBy = calPerformedBy.trim();
            payload.certificateFileId = certificateFileId;
        }

        setCompleting(true);
        setCompleteError("");
        setNotice("");
        try {
            await api.patch(
                `/maintenance/work-orders/${completeTarget.workOrderId}/complete`,
                payload
            );
            setNotice(
                `Work order ${completeTarget.workOrderNumber} completed successfully.`
            );
            setCompleteTarget(null);
            await loadTasks();
        } catch (err) {
            setCompleteError(getApiError(err, "Failed to complete work order."));
        } finally {
            setCompleting(false);
        }
    };

    return (
        <DashboardLayout title="My Tasks">
            <div className="mt-page">
                <div className="mt-header">
                    <div>
                        <h2>My Assigned Tasks</h2>
                        <p>
                            Prioritized maintenance and calibration tasks
                            assigned to you.
                        </p>
                    </div>
                    <button
                        type="button"
                        className="mt-btn-secondary"
                        onClick={loadTasks}
                        disabled={loading}
                    >
                        <RefreshCw size={16} />
                        Refresh
                    </button>
                </div>

                {notice && (
                    <div className="mt-success" role="status">
                        <CheckCircle size={18} />
                        <span>{notice}</span>
                    </div>
                )}

                {error && (
                    <div className="mt-error" role="alert">
                        <AlertTriangle size={18} />
                        <span>{error}</span>
                    </div>
                )}

                {/* SUMMARY */}
                <div className="mt-stats">
                    <div className="mt-stat-card">
                        <span>Total Active</span>
                        <strong>{summary?.totalActive ?? 0}</strong>
                    </div>
                    <div className="mt-stat-card">
                        <span>Overdue</span>
                        <strong style={{ color: "#dc2626" }}>
                            {summary?.overdueCount ?? 0}
                        </strong>
                    </div>
                    <div className="mt-stat-card">
                        <span>Due Today</span>
                        <strong style={{ color: "#d97706" }}>
                            {summary?.dueTodayCount ?? 0}
                        </strong>
                    </div>
                    <div className="mt-stat-card">
                        <span>Due This Week</span>
                        <strong style={{ color: "#2563eb" }}>
                            {summary?.dueThisWeekCount ?? 0}
                        </strong>
                    </div>
                    <div className="mt-stat-card">
                        <span>Later</span>
                        <strong>{summary?.laterCount ?? 0}</strong>
                    </div>
                    <div className="mt-stat-card">
                        <span>Next Due Date</span>
                        <strong style={{ fontSize: 16 }}>
                            {formatDate(summary?.nextDueDate)}
                        </strong>
                    </div>
                </div>

                {/* BUCKET TABS */}
                <div className="mt-tabs">
                    {BUCKETS.map((b) => (
                        <button
                            key={b.key}
                            type="button"
                            className={bucket === b.key ? "active" : ""}
                            onClick={() => {
                                setBucket(b.key);
                                setPage(0);
                            }}
                        >
                            {b.label}
                        </button>
                    ))}
                </div>

                {/* FILTERS */}
                <div className="mt-filters">
                    <div className="mt-search">
                        <Search size={16} />
                        <input
                            type="text"
                            placeholder="Search work order number, title, equipment..."
                            value={search}
                            onChange={(e) => {
                                setSearch(e.target.value);
                                setPage(0);
                            }}
                        />
                    </div>

                    <select
                        value={typeFilter}
                        onChange={(e) => {
                            setTypeFilter(e.target.value);
                            setPage(0);
                        }}
                    >
                        <option value="">All Types</option>
                        <option value="CORRECTIVE">Corrective</option>
                        <option value="PREVENTIVE">Preventive</option>
                        <option value="CALIBRATION">Calibration</option>
                    </select>

                    <select
                        value={priorityFilter}
                        onChange={(e) => {
                            setPriorityFilter(e.target.value);
                            setPage(0);
                        }}
                    >
                        <option value="">All Priorities</option>
                        <option value="CRITICAL">Critical</option>
                        <option value="HIGH">High</option>
                        <option value="MEDIUM">Medium</option>
                        <option value="LOW">Low</option>
                    </select>

                    <select
                        value={statusFilter}
                        onChange={(e) => {
                            setStatusFilter(e.target.value);
                            setPage(0);
                        }}
                    >
                        <option value="">Active (Assigned / In Progress)</option>
                        <option value="ASSIGNED">Assigned</option>
                        <option value="IN_PROGRESS">In Progress</option>
                        <option value="COMPLETED">Completed</option>
                    </select>
                </div>

                {/* TASK LIST */}
                {loading ? (
                    <div className="mt-empty">Loading your tasks...</div>
                ) : tasks.length === 0 ? (
                    <div className="mt-empty">
                        <ListTodo size={36} />
                        <h3>No tasks in this view</h3>
                        <p>
                            Try switching time buckets or adjusting your filters.
                        </p>
                    </div>
                ) : (
                    <>
                        <div className="mt-list">
                            {tasks.map((task) => (
                                <article key={task.workOrderId} className="mt-card">
                                    <div className="mt-card-top">
                                        <div>
                                            <span className="mt-wo-num">
                                                {task.workOrderNumber} ·{" "}
                                                {task.type}
                                            </span>
                                            <h3>{task.title}</h3>
                                            <p className="mt-eq">
                                                {task.equipmentName} (
                                                {task.assetTag || "No tag"}) ·{" "}
                                                {task.departmentName || "—"}
                                            </p>
                                        </div>

                                        <div className="mt-badges">
                                            <span
                                                className={`mt-badge pri-${(
                                                    task.priority || "medium"
                                                ).toLowerCase()}`}
                                            >
                                                {task.priority}
                                            </span>
                                            <span
                                                className={`mt-badge st-${(
                                                    task.status || "assigned"
                                                ).toLowerCase()}`}
                                            >
                                                {task.status?.replaceAll("_", " ")}
                                            </span>
                                            <span
                                                className={`mt-badge bkt-${(
                                                    task.dueBucket || "later"
                                                ).toLowerCase()}`}
                                            >
                                                {task.dueBucket?.replaceAll("_", " ")}
                                            </span>
                                        </div>
                                    </div>

                                    {task.description && (
                                        <p className="mt-desc">{task.description}</p>
                                    )}

                                    <div className="mt-meta">
                                        <span>
                                            <CalendarDays size={14} /> Due Date:{" "}
                                            <strong>
                                                {formatDate(task.effectiveDueDate)}
                                            </strong>
                                        </span>
                                        {task.expectedEndAt && (
                                            <span>
                                                <Clock size={14} /> Expected End:{" "}
                                                <strong>
                                                    {formatDate(task.expectedEndAt)}
                                                </strong>
                                            </span>
                                        )}
                                    </div>

                                    <div className="mt-actions">
                                        {task.status === "ASSIGNED" && (
                                            <button
                                                type="button"
                                                className="mt-btn-primary"
                                                onClick={() => openStartModal(task)}
                                            >
                                                <Play size={15} />
                                                Start
                                            </button>
                                        )}

                                        {task.status === "IN_PROGRESS" && (
                                            <button
                                                type="button"
                                                className="mt-btn-success"
                                                onClick={() =>
                                                    openCompleteModal(task)
                                                }
                                            >
                                                <CheckCircle size={15} />
                                                {task.type === "CALIBRATION"
                                                    ? "Complete Calibration"
                                                    : "Complete"}
                                            </button>
                                        )}

                                        <button
                                            type="button"
                                            className="mt-btn-secondary"
                                            onClick={() =>
                                                navigate(
                                                    `/work-orders/${task.workOrderId}`
                                                )
                                            }
                                        >
                                            <ExternalLink size={15} />
                                            Open Work Order
                                        </button>
                                    </div>
                                </article>
                            ))}
                        </div>

                        {totalPages > 1 && (
                            <div className="mt-pagination">
                                <span>
                                    Showing {tasks.length} of {totalElements} tasks
                                </span>
                                <button
                                    type="button"
                                    className="mt-btn-secondary"
                                    disabled={page === 0 || loading}
                                    onClick={() =>
                                        setPage((p) => Math.max(0, p - 1))
                                    }
                                >
                                    <ChevronLeft size={16} /> Previous
                                </button>
                                <span>
                                    Page {page + 1} of {totalPages}
                                </span>
                                <button
                                    type="button"
                                    className="mt-btn-secondary"
                                    disabled={page + 1 >= totalPages || loading}
                                    onClick={() => setPage((p) => p + 1)}
                                >
                                    Next <ChevronRight size={16} />
                                </button>
                                <select
                                    value={size}
                                    onChange={(e) => {
                                        setSize(Number(e.target.value));
                                        setPage(0);
                                    }}
                                >
                                    <option value={10}>10 / page</option>
                                    <option value={25}>25 / page</option>
                                </select>
                            </div>
                        )}
                    </>
                )}

                {/* START WORK ORDER MODAL */}
                {startTarget && (
                    <div
                        className="mt-modal-overlay"
                        onClick={() => !startLoading && setStartTarget(null)}
                    >
                        <div
                            className="mt-modal"
                            onClick={(e) => e.stopPropagation()}
                        >
                            <div className="mt-modal-header">
                                <div>
                                    <h3>Start {startTarget.workOrderNumber}</h3>
                                    <p>{startTarget.equipmentName}</p>
                                </div>
                                <button
                                    type="button"
                                    className="mt-modal-close"
                                    onClick={() => setStartTarget(null)}
                                    disabled={startLoading}
                                >
                                    <X size={18} />
                                </button>
                            </div>

                            {!startPreview ? (
                                <form className="mt-form" onSubmit={handlePreviewStart}>
                                    <label>
                                        Expected Completion Date/Time *
                                        <input
                                            type="datetime-local"
                                            value={startExpectedEndAt}
                                            onChange={(e) =>
                                                setStartExpectedEndAt(e.target.value)
                                            }
                                            required
                                        />
                                    </label>
                                    <label>
                                        Start Notes
                                        <textarea
                                            rows={3}
                                            value={startNotes}
                                            onChange={(e) =>
                                                setStartNotes(e.target.value)
                                            }
                                            placeholder="Initial observations..."
                                        />
                                    </label>

                                    {startError && (
                                        <div className="mt-error">{startError}</div>
                                    )}

                                    <div className="mt-form-actions">
                                        <button
                                            type="button"
                                            className="mt-btn-secondary"
                                            onClick={() => setStartTarget(null)}
                                            disabled={startLoading}
                                        >
                                            Cancel
                                        </button>
                                        <button
                                            type="submit"
                                            className="mt-btn-primary"
                                            disabled={startLoading}
                                        >
                                            {startLoading
                                                ? "Checking impact..."
                                                : "Preview Booking Impact"}
                                        </button>
                                    </div>
                                </form>
                            ) : (
                                <div className="mt-form">
                                    <p style={{ margin: 0, fontSize: 14 }}>
                                        <strong>Bookings to Cancel:</strong>{" "}
                                        {startPreview.affectedBookings?.length || 0} ·{" "}
                                        <strong>Waitlist Offers to Expire:</strong>{" "}
                                        {startPreview.affectedWaitlistOffersCount || 0}
                                    </p>

                                    {startPreview.hasActiveBookingConflict && (
                                        <div className="mt-error">
                                            Cannot start: an active IN USE booking
                                            overlaps this period.
                                        </div>
                                    )}

                                    {startError && (
                                        <div className="mt-error">{startError}</div>
                                    )}

                                    <div className="mt-form-actions">
                                        <button
                                            type="button"
                                            className="mt-btn-secondary"
                                            onClick={() => setStartPreview(null)}
                                            disabled={startLoading}
                                        >
                                            Back
                                        </button>
                                        <button
                                            type="button"
                                            className="mt-btn-primary"
                                            onClick={handleConfirmStart}
                                            disabled={
                                                startLoading ||
                                                startPreview.hasActiveBookingConflict
                                            }
                                        >
                                            {startLoading
                                                ? "Starting..."
                                                : "Confirm Start"}
                                        </button>
                                    </div>
                                </div>
                            )}
                        </div>
                    </div>
                )}

                {/* COMPLETE WORK ORDER MODAL */}
                {completeTarget && (
                    <div
                        className="mt-modal-overlay"
                        onClick={() => !completing && setCompleteTarget(null)}
                    >
                        <div
                            className="mt-modal"
                            onClick={(e) => e.stopPropagation()}
                        >
                            <div className="mt-modal-header">
                                <div>
                                    <h3>
                                        Complete {completeTarget.workOrderNumber}
                                    </h3>
                                    <p>
                                        {completeTarget.equipmentName} (
                                        {completeTarget.type})
                                    </p>
                                </div>
                                <button
                                    type="button"
                                    className="mt-modal-close"
                                    onClick={() => setCompleteTarget(null)}
                                    disabled={completing}
                                >
                                    <X size={18} />
                                </button>
                            </div>

                            <form className="mt-form" onSubmit={handleCompleteSubmit}>
                                <label>
                                    Resolution Notes *
                                    <textarea
                                        rows={3}
                                        value={resolutionNotes}
                                        onChange={(e) =>
                                            setResolutionNotes(e.target.value)
                                        }
                                        placeholder="Summarize repair or calibration performed..."
                                        required
                                    />
                                </label>

                                <label>
                                    Actual Maintenance Cost (₹)
                                    <input
                                        type="number"
                                        min="0"
                                        step="0.01"
                                        value={actualCost}
                                        onChange={(e) =>
                                            setActualCost(e.target.value)
                                        }
                                        placeholder="Optional"
                                    />
                                </label>

                                {completeTarget.type === "CALIBRATION" && (
                                    <div className="mt-cal-section">
                                        <h4>Calibration Record Details</h4>

                                        <div className="mt-form-row">
                                            <label>
                                                Calibration Date *
                                                <input
                                                    type="date"
                                                    value={calDate}
                                                    onChange={(e) =>
                                                        setCalDate(e.target.value)
                                                    }
                                                    required
                                                />
                                            </label>
                                            <label>
                                                Next Due Date *
                                                <input
                                                    type="date"
                                                    value={calNextDueDate}
                                                    onChange={(e) =>
                                                        setCalNextDueDate(
                                                            e.target.value
                                                        )
                                                    }
                                                    required
                                                />
                                            </label>
                                        </div>

                                        <div className="mt-form-row">
                                            <label>
                                                Certificate Number *
                                                <input
                                                    type="text"
                                                    value={calCertificateNumber}
                                                    onChange={(e) =>
                                                        setCalCertificateNumber(
                                                            e.target.value
                                                        )
                                                    }
                                                    placeholder="e.g. CAL-2026-0142"
                                                    required
                                                />
                                            </label>
                                            <label>
                                                Performed By *
                                                <input
                                                    type="text"
                                                    value={calPerformedBy}
                                                    onChange={(e) =>
                                                        setCalPerformedBy(
                                                            e.target.value
                                                        )
                                                    }
                                                    required
                                                />
                                            </label>
                                        </div>

                                        <label>
                                            Calibration Results *
                                            <input
                                                type="text"
                                                value={calResults}
                                                onChange={(e) =>
                                                    setCalResults(e.target.value)
                                                }
                                                placeholder="e.g. PASSED"
                                                required
                                            />
                                        </label>
                                    </div>
                                )}

                                <FileUploadField
                                    category={
                                        completeTarget.type === "CALIBRATION"
                                            ? "CALIBRATION_CERTIFICATE"
                                            : "MAINTENANCE_REPORT"
                                    }
                                    equipmentId={completeTarget.equipmentId}
                                    workOrderId={completeTarget.workOrderId}
                                    label={
                                        completeTarget.type === "CALIBRATION"
                                            ? "Upload Calibration Certificate (PDF, PNG, JPEG)"
                                            : "Upload Maintenance Report (PDF, PNG, JPEG)"
                                    }
                                    files={uploadedFiles}
                                    canUpload={true}
                                    canDelete={true}
                                    onUploaded={(file) => {
                                        setUploadedFiles((prev) => [file, ...prev]);
                                        if (completeTarget.type === "CALIBRATION") {
                                            setCertificateFileId(file.id);
                                        }
                                    }}
                                    onDeleted={(id) => {
                                        setUploadedFiles((prev) =>
                                            prev.filter((f) => f.id !== id)
                                        );
                                        if (certificateFileId === id) {
                                            setCertificateFileId(null);
                                        }
                                    }}
                                />

                                {completeError && (
                                    <div className="mt-error">{completeError}</div>
                                )}

                                <div className="mt-form-actions">
                                    <button
                                        type="button"
                                        className="mt-btn-secondary"
                                        onClick={() => setCompleteTarget(null)}
                                        disabled={completing}
                                    >
                                        Cancel
                                    </button>
                                    <button
                                        type="submit"
                                        className="mt-btn-success"
                                        disabled={completing}
                                    >
                                        {completing
                                            ? "Completing..."
                                            : "Confirm Complete"}
                                    </button>
                                </div>
                            </form>
                        </div>
                    </div>
                )}
            </div>
        </DashboardLayout>
    );
}
