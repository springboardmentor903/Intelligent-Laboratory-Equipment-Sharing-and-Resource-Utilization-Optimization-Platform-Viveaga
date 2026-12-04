import { useCallback, useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import {
    ShieldCheck,
    RefreshCw,
    Search,
    AlertTriangle,
    Clock,
    CheckCircle2,
    Plus,
    ExternalLink,
    FileText,
    ChevronLeft,
    ChevronRight,
    X,
    History,
} from "lucide-react";
import api from "../api";
import DashboardLayout from "../dashboards/DashboardLayout";
import FileUploadField from "../components/FileUploadField";
import { openSignedFileDownload } from "../components/fileApiHelper";
import "./CalibrationPage.css";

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

const emptyRecordForm = {
    calibrationDate: new Date().toISOString().slice(0, 10),
    nextDueDate: "",
    certificateNumber: "",
    performedBy: "",
    results: "PASSED",
    notes: "",
    certificateFileId: null,
};

export default function CalibrationPage() {
    const navigate = useNavigate();
    const role = (sessionStorage.getItem("userRole") || "").toUpperCase();
    const isManager = role === "LAB_MANAGER";
    const canRecordCalibration =
        role === "LAB_MANAGER" || role === "LAB_TECHNICIAN";
    const canSelectDepartment = role !== "DEPARTMENT_HEAD";
    const canOpenWorkOrder = [
        "LAB_MANAGER",
        "INSTITUTION_ADMINISTRATOR",
        "LAB_TECHNICIAN",
    ].includes(role);

    const [activeTab, setActiveTab] = useState("overview");
    const [overview, setOverview] = useState([]);
    const [reminders, setReminders] = useState([]);
    const [departments, setDepartments] = useState([]);

    const [loading, setLoading] = useState(true);
    const [error, setError] = useState("");
    const [notice, setNotice] = useState("");
    const [creatingWoId, setCreatingWoId] = useState(null);

    // Filters, sorting, pagination
    const [keyword, setKeyword] = useState("");
    const [departmentId, setDepartmentId] = useState("");
    const [statusFilter, setStatusFilter] = useState("");
    const [sortBy, setSortBy] = useState("daysUntilDue");
    const [sortDir, setSortDir] = useState("asc");
    const [page, setPage] = useState(0);
    const [size, setSize] = useState(10);
    const [totalPages, setTotalPages] = useState(0);
    const [totalElements, setTotalElements] = useState(0);

    // Record calibration modal
    const [recordTarget, setRecordTarget] = useState(null);
    const [recordForm, setRecordForm] = useState(emptyRecordForm);
    const [uploadedCertFiles, setUploadedCertFiles] = useState([]);
    const [savingRecord, setSavingRecord] = useState(false);
    const [recordError, setRecordError] = useState("");

    // Equipment calibration history modal
    const [historyTarget, setHistoryTarget] = useState(null);
    const [historyRecords, setHistoryRecords] = useState([]);
    const [historyLoading, setHistoryLoading] = useState(false);
    const [historyError, setHistoryError] = useState("");

    useEffect(() => {
        if (canSelectDepartment) {
            const instId = Number(sessionStorage.getItem("institutionId"));
            api.get("/departments")
                .then((res) => {
                    const data = res.data;
                    const list = Array.isArray(data) ? data : data?.content || [];
                    setDepartments(
                        instId
                            ? list.filter((d) => Number(d.institutionId) === instId)
                            : list
                    );
                })
                .catch(() => {});
        }
    }, [canSelectDepartment]);

    const loadCalibrationData = useCallback(async () => {
        setLoading(true);
        setError("");

        try {
            const params = {
                page,
                size,
                sortBy,
                sortDir,
            };
            if (departmentId && canSelectDepartment) {
                params.departmentId = Number(departmentId);
            }
            if (statusFilter) params.status = statusFilter;
            if (keyword.trim()) params.keyword = keyword.trim();

            const reminderParams = {};
            if (departmentId && canSelectDepartment) {
                reminderParams.departmentId = Number(departmentId);
            }

            const [overviewRes, remindersRes] = await Promise.all([
                api.get("/calibration/overview", { params }),
                api.get("/calibration/reminders", { params: reminderParams }),
            ]);

            const data = overviewRes.data;
            setOverview(data?.content || []);
            setTotalPages(data?.totalPages ?? 0);
            setTotalElements(data?.totalElements ?? 0);
            setReminders(Array.isArray(remindersRes.data) ? remindersRes.data : []);
        } catch (err) {
            setError(getApiError(err, "Unable to load calibration data."));
        } finally {
            setLoading(false);
        }
    }, [
        page,
        size,
        sortBy,
        sortDir,
        departmentId,
        canSelectDepartment,
        statusFilter,
        keyword,
    ]);

    useEffect(() => {
        let active = true;
        Promise.resolve().then(async () => {
            if (!active) return;
            await loadCalibrationData();
        });
        return () => {
            active = false;
        };
    }, [loadCalibrationData]);

    const handleCreateCalibrationWorkOrder = async (equipmentId) => {
        setCreatingWoId(equipmentId);
        setError("");
        setNotice("");
        try {
            const res = await api.post(`/calibration/work-orders/${equipmentId}`);
            setNotice(
                `Calibration work order ${res.data.workOrderNumber} created.`
            );
            await loadCalibrationData();
        } catch (err) {
            setError(getApiError(err, "Failed to create calibration work order."));
        } finally {
            setCreatingWoId(null);
        }
    };

    const openRecordModal = (item) => {
        setRecordTarget(item);
        setRecordForm({
            ...emptyRecordForm,
            performedBy: sessionStorage.getItem("userName") || "",
        });
        setUploadedCertFiles([]);
        setRecordError("");
    };

    const handleSaveCalibration = async (e) => {
        e.preventDefault();
        if (!recordTarget) return;
        setRecordError("");
        setNotice("");

        if (!recordForm.calibrationDate || !recordForm.nextDueDate) {
            setRecordError("Calibration date and next due date are required.");
            return;
        }
        if (recordForm.nextDueDate < recordForm.calibrationDate) {
            setRecordError("Next due date cannot be before calibration date.");
            return;
        }

        setSavingRecord(true);
        try {
            await api.post(
                `/equipment/${recordTarget.equipmentId}/calibrations`,
                {
                    calibrationDate: recordForm.calibrationDate,
                    nextDueDate: recordForm.nextDueDate,
                    certificateNumber: recordForm.certificateNumber.trim(),
                    performedBy: recordForm.performedBy.trim(),
                    results: recordForm.results.trim(),
                    notes: recordForm.notes.trim() || null,
                    certificateFileId: recordForm.certificateFileId,
                }
            );
            setNotice(
                `Calibration recorded for ${recordTarget.equipmentName}.`
            );
            setRecordTarget(null);
            await loadCalibrationData();
        } catch (err) {
            setRecordError(getApiError(err, "Failed to record calibration."));
        } finally {
            setSavingRecord(false);
        }
    };

    const handleOpenCertificate = async (fileId) => {
        setError("");
        try {
            await openSignedFileDownload(fileId, false);
        } catch (err) {
            setError(getApiError(err, "Unable to open certificate link."));
        }
    };

    const openHistoryModal = async (item) => {
        setHistoryTarget(item);
        setHistoryRecords([]);
        setHistoryError("");
        setHistoryLoading(true);
        try {
            const res = await api.get(`/equipment/${item.equipmentId}/calibrations`);
            setHistoryRecords(Array.isArray(res.data) ? res.data : []);
        } catch (err) {
            setHistoryError(
                getApiError(err, "Unable to load calibration history.")
            );
        } finally {
            setHistoryLoading(false);
        }
    };

    const expiredRemindersCount = reminders.filter(
        (r) => r.calibrationStatus === "EXPIRED"
    ).length;
    const dueSoonRemindersCount = reminders.filter(
        (r) => r.calibrationStatus === "DUE_SOON"
    ).length;

    return (
        <DashboardLayout title="Equipment Calibration">
            <div className="cal-page">
                <div className="cal-header">
                    <div>
                        <h2>Calibration Management & Renewal Reminders</h2>
                        <p>
                            Track equipment calibration status, certificates, and
                            upcoming renewal deadlines.
                        </p>
                    </div>

                    <button
                        type="button"
                        className="cal-btn-secondary"
                        onClick={loadCalibrationData}
                        disabled={loading}
                    >
                        <RefreshCw size={16} />
                        Refresh
                    </button>
                </div>

                {notice && (
                    <div className="cal-success" role="status">
                        <CheckCircle2 size={18} />
                        <span>{notice}</span>
                    </div>
                )}

                {error && (
                    <div className="cal-error" role="alert">
                        <AlertTriangle size={18} />
                        <span>{error}</span>
                    </div>
                )}

                {/* SUMMARY */}
                <div className="cal-stats">
                    <div className="cal-stat-card">
                        <span>Matching Equipment</span>
                        <strong>{totalElements}</strong>
                    </div>
                    <div className="cal-stat-card">
                        <span>Renewal Reminders</span>
                        <strong>{reminders.length}</strong>
                    </div>
                    <div className="cal-stat-card">
                        <span>Due Soon (≤ 30 Days)</span>
                        <strong>{dueSoonRemindersCount}</strong>
                    </div>
                    <div className="cal-stat-card">
                        <span>Expired</span>
                        <strong style={{ color: "#dc2626" }}>
                            {expiredRemindersCount}
                        </strong>
                    </div>
                </div>

                {/* TABS */}
                <div className="cal-tabs">
                    <button
                        type="button"
                        className={activeTab === "overview" ? "active" : ""}
                        onClick={() => setActiveTab("overview")}
                    >
                        <ShieldCheck size={16} />
                        Calibration Overview ({totalElements})
                    </button>
                    <button
                        type="button"
                        className={activeTab === "reminders" ? "active" : ""}
                        onClick={() => setActiveTab("reminders")}
                    >
                        <Clock size={16} />
                        Renewal Reminders ({reminders.length})
                    </button>
                </div>

                {/* OVERVIEW TAB */}
                {activeTab === "overview" && (
                    <>
                        <div className="cal-filters">
                            <div className="cal-search">
                                <Search size={16} />
                                <input
                                    type="text"
                                    placeholder="Search equipment, asset tag, model, certificate..."
                                    value={keyword}
                                    onChange={(e) => {
                                        setKeyword(e.target.value);
                                        setPage(0);
                                    }}
                                />
                            </div>

                            {canSelectDepartment && (
                                <select
                                    value={departmentId}
                                    onChange={(e) => {
                                        setDepartmentId(e.target.value);
                                        setPage(0);
                                    }}
                                >
                                    <option value="">All Departments</option>
                                    {departments.map((d) => (
                                        <option key={d.id} value={String(d.id)}>
                                            {d.name}
                                        </option>
                                    ))}
                                </select>
                            )}

                            <select
                                value={statusFilter}
                                onChange={(e) => {
                                    setStatusFilter(e.target.value);
                                    setPage(0);
                                }}
                            >
                                <option value="">All Calibration States</option>
                                <option value="VALID">Valid</option>
                                <option value="DUE_SOON">Due Soon</option>
                                <option value="EXPIRED">Expired</option>
                                <option value="NONE">None</option>
                            </select>

                            <select
                                value={`${sortBy}:${sortDir}`}
                                onChange={(e) => {
                                    const [f, d] = e.target.value.split(":");
                                    setSortBy(f);
                                    setSortDir(d);
                                    setPage(0);
                                }}
                            >
                                <option value="daysUntilDue:asc">
                                    Days Until Due (Urgent First)
                                </option>
                                <option value="nextDueDate:asc">
                                    Next Due Date (Earliest)
                                </option>
                                <option value="latestCalibrationDate:desc">
                                    Latest Calibrated (Newest)
                                </option>
                                <option value="equipmentName:asc">
                                    Equipment (A-Z)
                                </option>
                                <option value="departmentName:asc">
                                    Department (A-Z)
                                </option>
                            </select>
                        </div>

                        <div className="cal-panel">
                            {loading ? (
                                <div className="cal-empty">
                                    Loading calibration overview...
                                </div>
                            ) : overview.length === 0 ? (
                                <div className="cal-empty">
                                    No equipment matches the selected filters.
                                </div>
                            ) : (
                                <div className="cal-table-wrap">
                                    <table className="cal-table">
                                        <thead>
                                            <tr>
                                                <th>Equipment</th>
                                                <th>Department</th>
                                                <th>Latest Calibration</th>
                                                <th>Next Due Date</th>
                                                <th>Days Until Due</th>
                                                <th>Status</th>
                                                <th>Certificate</th>
                                                <th>Actions</th>
                                            </tr>
                                        </thead>
                                        <tbody>
                                            {overview.map((item) => (
                                                <tr key={item.equipmentId}>
                                                    <td>
                                                        <button
                                                            type="button"
                                                            className="cal-link"
                                                            onClick={() =>
                                                                navigate(
                                                                    `/equipment/${item.equipmentId}`
                                                                )
                                                            }
                                                        >
                                                            {item.equipmentName}
                                                        </button>
                                                        <small className="cal-sub">
                                                            {item.assetTag}
                                                        </small>
                                                    </td>
                                                    <td>
                                                        {item.departmentName || "—"}
                                                    </td>
                                                    <td>
                                                        {formatDate(
                                                            item.latestCalibrationDate
                                                        )}
                                                    </td>
                                                    <td>
                                                        {formatDate(item.nextDueDate)}
                                                    </td>
                                                    <td>
                                                        {item.daysUntilDue == null
                                                            ? "—"
                                                            : item.daysUntilDue < 0
                                                            ? `${Math.abs(
                                                                  item.daysUntilDue
                                                              )} days overdue`
                                                            : `${item.daysUntilDue} days`}
                                                    </td>
                                                    <td>
                                                        <span
                                                            className={`cal-badge cal-${(
                                                                item.calibrationStatus ||
                                                                "none"
                                                            ).toLowerCase()}`}
                                                        >
                                                            {(
                                                                item.calibrationStatus ||
                                                                "NONE"
                                                            ).replaceAll("_", " ")}
                                                        </span>
                                                    </td>
                                                    <td>
                                                        {item.latestCertificateNumber ? (
                                                            <div className="cal-cert-cell">
                                                                <span>
                                                                    {
                                                                        item.latestCertificateNumber
                                                                    }
                                                                </span>
                                                                {item.certificateFileId && (
                                                                    <button
                                                                        type="button"
                                                                        className="cal-link-sm"
                                                                        onClick={() =>
                                                                            handleOpenCertificate(
                                                                                item.certificateFileId
                                                                            )
                                                                        }
                                                                    >
                                                                        <FileText
                                                                            size={13}
                                                                        />
                                                                        View File
                                                                    </button>
                                                                )}
                                                            </div>
                                                        ) : (
                                                            "—"
                                                        )}
                                                    </td>
                                                    <td>
                                                        <div className="cal-row-actions">
                                                            <button
                                                                type="button"
                                                                className="cal-btn-sm cal-btn-sm-neutral"
                                                                onClick={() =>
                                                                    openHistoryModal(
                                                                        item
                                                                    )
                                                                }
                                                            >
                                                                <History size={13} />
                                                                History
                                                            </button>

                                                            {canRecordCalibration && (
                                                                <button
                                                                    type="button"
                                                                    className="cal-btn-sm"
                                                                    onClick={() =>
                                                                        openRecordModal(
                                                                            item
                                                                        )
                                                                    }
                                                                >
                                                                    Record
                                                                </button>
                                                            )}

                                                            {!item.activeWorkOrderId &&
                                                                isManager &&
                                                                (item.calibrationStatus === "EXPIRED" ||
                                                                    item.calibrationStatus === "DUE_SOON" ||
                                                                    item.calibrationStatus === "NONE") &&
                                                                item.equipmentStatus !== "RETIRED" &&
                                                                item.equipmentStatus !== "OUT_OF_SERVICE" && (
                                                                    <button
                                                                        type="button"
                                                                        className="cal-btn-sm"
                                                                        disabled={
                                                                            creatingWoId ===
                                                                            item.equipmentId
                                                                        }
                                                                        onClick={() =>
                                                                            handleCreateCalibrationWorkOrder(
                                                                                item.equipmentId
                                                                            )
                                                                        }
                                                                    >
                                                                        <Plus size={12} />
                                                                        {creatingWoId ===
                                                                        item.equipmentId
                                                                            ? "Creating..."
                                                                            : "Create WO"}
                                                                    </button>
                                                                )}

                                                            {item.activeWorkOrderId &&
                                                                canOpenWorkOrder && (
                                                                    <button
                                                                        type="button"
                                                                        className="cal-link-sm"
                                                                        onClick={() =>
                                                                            navigate(
                                                                                `/work-orders/${item.activeWorkOrderId}`
                                                                            )
                                                                        }
                                                                    >
                                                                        {
                                                                            item.activeWorkOrderNumber
                                                                        }
                                                                        <ExternalLink
                                                                            size={12}
                                                                        />
                                                                    </button>
                                                                )}
                                                        </div>
                                                    </td>
                                                </tr>
                                            ))}
                                        </tbody>
                                    </table>
                                </div>
                            )}

                            {totalElements > 0 && (
                                <div className="cal-pagination">
                                    {totalPages > 1 && (
                                        <>
                                            <button
                                                type="button"
                                                className="cal-btn-secondary"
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
                                                className="cal-btn-secondary"
                                                disabled={page + 1 >= totalPages || loading}
                                                onClick={() => setPage((p) => p + 1)}
                                            >
                                                Next <ChevronRight size={16} />
                                            </button>
                                        </>
                                    )}
                                    <select
                                        aria-label="Rows per page"
                                        value={size}
                                        onChange={(e) => {
                                            setSize(Number(e.target.value));
                                            setPage(0);
                                        }}
                                    >
                                        <option value={5}>5 / page</option>
                                        <option value={10}>10 / page</option>
                                        <option value={25}>25 / page</option>
                                        <option value={50}>50 / page</option>
                                    </select>
                                </div>
                            )}
                        </div>
                    </>
                )}

                {/* RENEWAL REMINDERS TAB */}
                {activeTab === "reminders" && (
                    <div className="cal-reminders-list">
                        {loading ? (
                            <div className="cal-panel cal-empty">
                                Loading renewal reminders...
                            </div>
                        ) : reminders.length === 0 ? (
                            <div className="cal-panel cal-empty">
                                <CheckCircle2 size={32} color="#16a34a" />
                                <h3>All calibrated equipment is up to date</h3>
                                <p>No due-soon or expired calibrations found.</p>
                            </div>
                        ) : (
                            reminders.map((item) => (
                                <article key={item.equipmentId} className="cal-rem-card">
                                    <div className="cal-rem-top">
                                        <div>
                                            <button
                                                type="button"
                                                className="cal-link"
                                                onClick={() =>
                                                    navigate(
                                                        `/equipment/${item.equipmentId}`
                                                    )
                                                }
                                            >
                                                {item.equipmentName}
                                            </button>
                                            <p>
                                                {item.assetTag} ·{" "}
                                                {item.departmentName || "—"} ·
                                                Next Due:{" "}
                                                <strong>
                                                    {formatDate(item.nextDueDate)}
                                                </strong>
                                            </p>
                                        </div>

                                        <span
                                            className={`cal-badge cal-${(
                                                item.calibrationStatus || "none"
                                            ).toLowerCase()}`}
                                        >
                                            {item.daysUntilDue != null &&
                                            item.daysUntilDue < 0
                                                ? `EXPIRED (${Math.abs(
                                                      item.daysUntilDue
                                                  )}d overdue)`
                                                : `DUE SOON (${item.daysUntilDue}d left)`}
                                        </span>
                                    </div>

                                    <div className="cal-rem-actions">
                                        {item.activeWorkOrderId ? (
                                            canOpenWorkOrder && (
                                                <button
                                                    type="button"
                                                    className="cal-btn-secondary"
                                                    onClick={() =>
                                                        navigate(
                                                            `/work-orders/${item.activeWorkOrderId}`
                                                        )
                                                    }
                                                >
                                                    <ExternalLink size={15} />
                                                    Open Work Order{" "}
                                                    {item.activeWorkOrderNumber}
                                                </button>
                                            )
                                        ) : (
                                            isManager && (
                                                <button
                                                    type="button"
                                                    className="cal-btn-primary"
                                                    disabled={
                                                        creatingWoId ===
                                                        item.equipmentId
                                                    }
                                                    onClick={() =>
                                                        handleCreateCalibrationWorkOrder(
                                                            item.equipmentId
                                                        )
                                                    }
                                                >
                                                    <Plus size={15} />
                                                    {creatingWoId ===
                                                    item.equipmentId
                                                        ? "Creating..."
                                                        : "Create Calibration Work Order"}
                                                </button>
                                            )
                                        )}

                                        {canRecordCalibration && (
                                            <button
                                                type="button"
                                                className="cal-btn-secondary"
                                                onClick={() => openRecordModal(item)}
                                            >
                                                Record Calibration & Upload
                                                Certificate
                                            </button>
                                        )}
                                    </div>
                                </article>
                            ))
                        )}
                    </div>
                )}

                {/* RECORD CALIBRATION MODAL */}
                {recordTarget && canRecordCalibration && (
                    <div
                        className="cal-modal-overlay"
                        onClick={() => !savingRecord && setRecordTarget(null)}
                    >
                        <div
                            className="cal-modal"
                            onClick={(e) => e.stopPropagation()}
                        >
                            <div className="cal-modal-header">
                                <div>
                                    <h3>Record Calibration</h3>
                                    <p>
                                        {recordTarget.equipmentName} (
                                        {recordTarget.assetTag})
                                    </p>
                                </div>
                                <button
                                    type="button"
                                    className="cal-modal-close"
                                    onClick={() => setRecordTarget(null)}
                                    disabled={savingRecord}
                                >
                                    <X size={18} />
                                </button>
                            </div>

                            <form className="cal-form" onSubmit={handleSaveCalibration}>
                                <div className="cal-form-row">
                                    <label>
                                        Calibration Date *
                                        <input
                                            type="date"
                                            value={recordForm.calibrationDate}
                                            onChange={(e) =>
                                                setRecordForm((p) => ({
                                                    ...p,
                                                    calibrationDate: e.target.value,
                                                }))
                                            }
                                            required
                                        />
                                    </label>
                                    <label>
                                        Next Due Date *
                                        <input
                                            type="date"
                                            value={recordForm.nextDueDate}
                                            onChange={(e) =>
                                                setRecordForm((p) => ({
                                                    ...p,
                                                    nextDueDate: e.target.value,
                                                }))
                                            }
                                            required
                                        />
                                    </label>
                                </div>

                                <div className="cal-form-row">
                                    <label>
                                        Certificate Number *
                                        <input
                                            type="text"
                                            value={recordForm.certificateNumber}
                                            onChange={(e) =>
                                                setRecordForm((p) => ({
                                                    ...p,
                                                    certificateNumber: e.target.value,
                                                }))
                                            }
                                            placeholder="e.g. CAL-2026-0091"
                                            required
                                        />
                                    </label>
                                    <label>
                                        Performed By *
                                        <input
                                            type="text"
                                            value={recordForm.performedBy}
                                            onChange={(e) =>
                                                setRecordForm((p) => ({
                                                    ...p,
                                                    performedBy: e.target.value,
                                                }))
                                            }
                                            required
                                        />
                                    </label>
                                </div>

                                <label>
                                    Calibration Results *
                                    <input
                                        type="text"
                                        value={recordForm.results}
                                        onChange={(e) =>
                                            setRecordForm((p) => ({
                                                ...p,
                                                results: e.target.value,
                                            }))
                                        }
                                        placeholder="e.g. PASSED - Within ±0.01% tolerance"
                                        required
                                    />
                                </label>

                                <label>
                                    Notes
                                    <textarea
                                        rows={2}
                                        value={recordForm.notes}
                                        onChange={(e) =>
                                            setRecordForm((p) => ({
                                                ...p,
                                                notes: e.target.value,
                                            }))
                                        }
                                    />
                                </label>

                                <FileUploadField
                                    category="CALIBRATION_CERTIFICATE"
                                    equipmentId={recordTarget.equipmentId}
                                    label="Upload Calibration Certificate (PDF, PNG, JPEG)"
                                    files={uploadedCertFiles}
                                    canUpload={true}
                                    canDelete={true}
                                    onUploaded={(uploaded) => {
                                        setUploadedCertFiles([uploaded]);
                                        setRecordForm((p) => ({
                                            ...p,
                                            certificateFileId: uploaded.id,
                                        }));
                                    }}
                                    onDeleted={(deletedId) => {
                                        setUploadedCertFiles((prev) =>
                                            prev.filter((f) => f.id !== deletedId)
                                        );
                                        setRecordForm((p) => ({
                                            ...p,
                                            certificateFileId: null,
                                        }));
                                    }}
                                />

                                {recordError && (
                                    <div className="cal-error">{recordError}</div>
                                )}

                                <div className="cal-form-actions">
                                    <button
                                        type="button"
                                        className="cal-btn-secondary"
                                        onClick={() => setRecordTarget(null)}
                                        disabled={savingRecord}
                                    >
                                        Cancel
                                    </button>
                                    <button
                                        type="submit"
                                        className="cal-btn-primary"
                                        disabled={savingRecord}
                                    >
                                        {savingRecord
                                            ? "Saving..."
                                            : "Save Calibration"}
                                    </button>
                                </div>
                            </form>
                        </div>
                    </div>
                )}

                {/* CALIBRATION HISTORY MODAL */}
                {historyTarget && (
                    <div
                        className="cal-modal-overlay"
                        onClick={() => !historyLoading && setHistoryTarget(null)}
                    >
                        <div
                            className="cal-modal cal-modal-wide"
                            onClick={(e) => e.stopPropagation()}
                        >
                            <div className="cal-modal-header">
                                <div>
                                    <h3>Calibration History</h3>
                                    <p>
                                        {historyTarget.equipmentName} (
                                        {historyTarget.assetTag})
                                    </p>
                                </div>
                                <button
                                    type="button"
                                    className="cal-modal-close"
                                    onClick={() => setHistoryTarget(null)}
                                    disabled={historyLoading}
                                >
                                    <X size={18} />
                                </button>
                            </div>

                            <div className="cal-history-body">
                                {historyError && (
                                    <div className="cal-error">{historyError}</div>
                                )}

                                {historyLoading ? (
                                    <div className="cal-empty">
                                        Loading calibration history...
                                    </div>
                                ) : historyRecords.length === 0 ? (
                                    <div className="cal-empty">
                                        No calibration records found for this
                                        equipment.
                                    </div>
                                ) : (
                                    <div className="cal-history-list">
                                        {historyRecords.map((rec) => (
                                            <div
                                                key={rec.id}
                                                className="cal-history-item"
                                            >
                                                <div className="cal-history-top">
                                                    <div>
                                                        <strong>
                                                            {rec.certificateNumber}
                                                        </strong>{" "}
                                                        ·{" "}
                                                        <span>
                                                            {rec.results || "—"}
                                                        </span>
                                                    </div>
                                                    <span
                                                        className={`cal-badge cal-${(
                                                            rec.calibrationStatus ||
                                                            "none"
                                                        ).toLowerCase()}`}
                                                    >
                                                        {(
                                                            rec.calibrationStatus ||
                                                            "NONE"
                                                        ).replaceAll("_", " ")}
                                                    </span>
                                                </div>
                                                <p className="cal-history-meta">
                                                    Calibrated:{" "}
                                                    {formatDate(
                                                        rec.calibrationDate
                                                    )}{" "}
                                                    · Next Due:{" "}
                                                    {formatDate(rec.nextDueDate)}{" "}
                                                    · By:{" "}
                                                    {rec.performedBy || "—"}
                                                </p>
                                                {rec.notes && (
                                                    <p className="cal-history-notes">
                                                        {rec.notes}
                                                    </p>
                                                )}
                                                <div className="cal-history-links">
                                                    {rec.certificateFileId && (
                                                        <button
                                                            type="button"
                                                            className="cal-link-sm"
                                                            onClick={() =>
                                                                handleOpenCertificate(
                                                                    rec.certificateFileId
                                                                )
                                                            }
                                                        >
                                                            <FileText
                                                                size={13}
                                                            />
                                                            {rec.certificateFileName ||
                                                                "View Certificate"}
                                                        </button>
                                                    )}
                                                    {rec.workOrderId &&
                                                        canOpenWorkOrder && (
                                                            <button
                                                                type="button"
                                                                className="cal-link-sm"
                                                                onClick={() =>
                                                                    navigate(
                                                                        `/work-orders/${rec.workOrderId}`
                                                                    )
                                                                }
                                                            >
                                                                {
                                                                    rec.workOrderNumber
                                                                }
                                                                <ExternalLink
                                                                    size={12}
                                                                />
                                                            </button>
                                                        )}
                                                </div>
                                            </div>
                                        ))}
                                    </div>
                                )}
                            </div>
                        </div>
                    </div>
                )}
            </div>
        </DashboardLayout>
    );
}
