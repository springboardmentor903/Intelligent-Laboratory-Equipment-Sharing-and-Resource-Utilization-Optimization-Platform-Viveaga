import { useCallback, useEffect, useState } from "react";
import { useNavigate, useParams, useSearchParams } from "react-router-dom";
import {
    ArrowLeft,
    Wrench,
    AlertTriangle,
    CheckCircle2,
    CalendarClock,
    BarChart3,
    RefreshCw,
    X,
    CalendarPlus,
    ExternalLink,
    FlaskConical,
    ShieldCheck,
    FolderOpen,
} from "lucide-react";
import api from "../api";
import DashboardLayout from "../dashboards/DashboardLayout";
import FileUploadField from "../components/FileUploadField";
import { openSignedFileDownload } from "../components/fileApiHelper";
import "./EquipmentDetails.css";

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

const formatCurrency = (value) => {
    if (value == null) return "₹0.00";
    return Number(value).toLocaleString("en-IN", {
        style: "currency",
        currency: "INR",
    });
};

const todayIso = () => new Date().toISOString().slice(0, 10);
const daysAgoIso = (days) => {
    const d = new Date();
    d.setDate(d.getDate() - days);
    return d.toISOString().slice(0, 10);
};

export default function EquipmentDetails() {
    const { equipmentId } = useParams();
    const [searchParams] = useSearchParams();
    const navigate = useNavigate();

    const role = (sessionStorage.getItem("userRole") || "").toUpperCase();
    const currentUserId = Number(sessionStorage.getItem("userId"));

    const canReportProblem = [
        "RESEARCHER_STUDENT",
        "DEPARTMENT_HEAD",
        "LAB_TECHNICIAN",
    ].includes(role);
    const canViewHistory = [
        "LAB_MANAGER",
        "INSTITUTION_ADMINISTRATOR",
        "DEPARTMENT_HEAD",
        "LAB_TECHNICIAN",
    ].includes(role);
    const canViewDowntime = [
        "LAB_MANAGER",
        "INSTITUTION_ADMINISTRATOR",
        "DEPARTMENT_HEAD",
    ].includes(role);
    const canViewSchedules = [
        "LAB_MANAGER",
        "INSTITUTION_ADMINISTRATOR",
    ].includes(role);
    const canViewCalibration = [
        "LAB_MANAGER",
        "INSTITUTION_ADMINISTRATOR",
        "DEPARTMENT_HEAD",
        "LAB_TECHNICIAN",
    ].includes(role);
    const canViewDocuments = role !== "SYSTEM_ADMINISTRATOR";
    const canUploadDocuments = [
        "LAB_MANAGER",
        "INSTITUTION_ADMINISTRATOR",
        "LAB_TECHNICIAN",
    ].includes(role);
    const canDeleteDocuments = [
        "LAB_MANAGER",
        "INSTITUTION_ADMINISTRATOR",
    ].includes(role);
    const canOpenWorkOrder = [
        "LAB_MANAGER",
        "INSTITUTION_ADMINISTRATOR",
        "LAB_TECHNICIAN",
    ].includes(role);

    const [equipment, setEquipment] = useState(null);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState("");
    const [notice, setNotice] = useState("");
    const [activeTab, setActiveTab] = useState("overview");

    // Report Problem modal
    const [showReportModal, setShowReportModal] = useState(
        searchParams.get("report") === "true" && canReportProblem
    );
    const [reportForm, setReportForm] = useState({
        title: "",
        priority: "MEDIUM",
        description: "",
    });
    const [reportSubmitting, setReportSubmitting] = useState(false);
    const [reportError, setReportError] = useState("");

    // Extend Maintenance modal (from Under Maintenance banner)
    const [showExtendModal, setShowExtendModal] = useState(false);
    const [extendEndAt, setExtendEndAt] = useState("");
    const [extendNotes, setExtendNotes] = useState("");
    const [extendPreview, setExtendPreview] = useState(null);
    const [extendLoading, setExtendLoading] = useState(false);
    const [extendError, setExtendError] = useState("");

    // Tab data
    const [fromDate, setFromDate] = useState(daysAgoIso(90));
    const [toDate, setToDate] = useState(todayIso());
    const [history, setHistory] = useState([]);
    const [downtimeSummary, setDowntimeSummary] = useState(null);
    const [equipmentDowntime, setEquipmentDowntime] = useState(null);
    const [schedules, setSchedules] = useState([]);
    const [calibrations, setCalibrations] = useState([]);
    const [equipmentFiles, setEquipmentFiles] = useState([]);
    const [docUploadCategory, setDocUploadCategory] = useState("EQUIPMENT_MANUAL");
    const [openingCertId, setOpeningCertId] = useState(null);
    const [tabLoading, setTabLoading] = useState(false);
    const [tabError, setTabError] = useState("");

    const loadEquipment = useCallback(async () => {
        setLoading(true);
        setError("");
        try {
            const res = await api.get(`/equipment/${equipmentId}`);
            setEquipment(res.data);
        } catch (err) {
            setError(getApiError(err, "Unable to load equipment details."));
        } finally {
            setLoading(false);
        }
    }, [equipmentId]);

    useEffect(() => {
        let active = true;
        Promise.resolve().then(async () => {
            if (!active) return;
            await loadEquipment();
        });
        return () => {
            active = false;
        };
    }, [loadEquipment]);

    const loadTabData = useCallback(async () => {
        if (activeTab === "overview") return;

        setTabLoading(true);
        setTabError("");

        try {
            if (activeTab === "history" && canViewHistory) {
                const res = await api.get("/maintenance/analytics/history", {
                    params: {
                        equipmentId: Number(equipmentId),
                        completedOnly: true,
                        fromDate,
                        toDate,
                    },
                });
                setHistory(Array.isArray(res.data) ? res.data : []);
            } else if (activeTab === "downtime" && canViewDowntime) {
                const [sumRes, eqRes] = await Promise.all([
                    api.get("/maintenance/analytics/downtime/summary", {
                        params: {
                            equipmentId: Number(equipmentId),
                            fromDate,
                            toDate,
                        },
                    }),
                    api.get("/maintenance/analytics/downtime/equipment", {
                        params: {
                            equipmentId: Number(equipmentId),
                            fromDate,
                            toDate,
                        },
                    }),
                ]);
                setDowntimeSummary(sumRes.data);
                const list = Array.isArray(eqRes.data) ? eqRes.data : [];
                setEquipmentDowntime(list[0] || null);
            } else if (activeTab === "schedules" && canViewSchedules) {
                const res = await api.get(
                    `/maintenance/schedules/equipment/${equipmentId}`
                );
                setSchedules(Array.isArray(res.data) ? res.data : []);
            } else if (activeTab === "calibration" && canViewCalibration) {
                const res = await api.get(`/equipment/${equipmentId}/calibrations`);
                setCalibrations(Array.isArray(res.data) ? res.data : []);
            } else if (activeTab === "documents" && canViewDocuments) {
                const res = await api.get(`/files/equipment/${equipmentId}`);
                setEquipmentFiles(Array.isArray(res.data) ? res.data : []);
            }
        } catch (err) {
            setTabError(getApiError(err, "Unable to load maintenance data."));
        } finally {
            setTabLoading(false);
        }
    }, [
        activeTab,
        equipmentId,
        fromDate,
        toDate,
        canViewHistory,
        canViewDowntime,
        canViewSchedules,
        canViewCalibration,
        canViewDocuments,
    ]);

    useEffect(() => {
        let active = true;
        Promise.resolve().then(async () => {
            if (!active) return;
            await loadTabData();
        });
        return () => {
            active = false;
        };
    }, [loadTabData]);

    const canExtendActiveMaintenance =
        equipment?.status === "UNDER_MAINTENANCE" &&
        equipment?.activeMaintenanceWorkOrderId != null &&
        (role === "LAB_MANAGER" ||
            (role === "LAB_TECHNICIAN" &&
                Number(equipment.activeMaintenanceTechnicianId) === currentUserId));

    const handleSubmitReport = async (e) => {
        e.preventDefault();
        setReportError("");
        setReportSubmitting(true);

        try {
            await api.post("/maintenance/requests", {
                equipmentId: Number(equipmentId),
                title: reportForm.title.trim(),
                priority: reportForm.priority,
                description: reportForm.description.trim(),
            });

            setNotice(
                "Maintenance problem reported successfully! A Lab Manager will review your request."
            );
            setShowReportModal(false);
            setReportForm({ title: "", priority: "MEDIUM", description: "" });
        } catch (err) {
            setReportError(getApiError(err, "Failed to submit maintenance request."));
        } finally {
            setReportSubmitting(false);
        }
    };

    const handlePreviewExtend = async (e) => {
        e.preventDefault();
        if (!extendEndAt) {
            setExtendError("Please select the new expected end time.");
            return;
        }

        setExtendLoading(true);
        setExtendError("");
        try {
            const res = await api.get(
                `/maintenance/work-orders/${equipment.activeMaintenanceWorkOrderId}/preview-extend`,
                { params: { expectedEndAt: extendEndAt } }
            );
            setExtendPreview(res.data);
        } catch (err) {
            setExtendError(getApiError(err, "Unable to preview extension impact."));
        } finally {
            setExtendLoading(false);
        }
    };

    const handleConfirmExtend = async () => {
        setExtendLoading(true);
        setExtendError("");
        try {
            await api.patch(
                `/maintenance/work-orders/${equipment.activeMaintenanceWorkOrderId}/extend`,
                {
                    expectedEndAt: extendEndAt,
                    notes: extendNotes.trim() || "Extended from equipment page",
                }
            );
            setShowExtendModal(false);
            setExtendPreview(null);
            setExtendEndAt("");
            setExtendNotes("");
            setNotice("Maintenance expected completion extended successfully.");
            await loadEquipment();
        } catch (err) {
            setExtendError(getApiError(err, "Failed to extend maintenance."));
        } finally {
            setExtendLoading(false);
        }
    };

    const rawMinutes = Number(downtimeSummary?.totalDowntimeMinutes || 0);
    const openMinutes = Number(
        downtimeSummary?.downtimeDuringOpenHoursMinutes || 0
    );
    const maxChartMinutes = Math.max(1, rawMinutes, openMinutes);

    return (
        <DashboardLayout title="Equipment Details">
            <div className="eqd-page">
                <div className="eqd-header">
                    <button
                        type="button"
                        className="eqd-btn-secondary"
                        onClick={() => navigate("/equipment")}
                    >
                        <ArrowLeft size={17} />
                        Back to Equipment
                    </button>

                    <div className="eqd-header-actions">
                        {canReportProblem && equipment && (
                            <button
                                type="button"
                                className="eqd-btn-warning"
                                onClick={() => {
                                    setReportError("");
                                    setShowReportModal(true);
                                }}
                            >
                                <Wrench size={16} />
                                Report Problem
                            </button>
                        )}

                        <button
                            type="button"
                            className="eqd-btn-secondary"
                            onClick={() => {
                                loadEquipment();
                                loadTabData();
                            }}
                        >
                            <RefreshCw size={16} />
                            Refresh
                        </button>
                    </div>
                </div>

                {notice && (
                    <div className="eqd-success-banner" role="status">
                        <CheckCircle2 size={18} />
                        <span>{notice}</span>
                    </div>
                )}

                {error && (
                    <div className="eqd-error-banner" role="alert">
                        <AlertTriangle size={18} />
                        <span>{error}</span>
                    </div>
                )}

                {loading ? (
                    <div className="eqd-loading">Loading equipment details...</div>
                ) : equipment ? (
                    <>
                        {/* UNDER MAINTENANCE BANNER */}
                        {equipment.status === "UNDER_MAINTENANCE" && (
                            <section className="eqd-maintenance-banner">
                                <div className="eqd-maintenance-banner-left">
                                    <AlertTriangle size={22} />
                                    <div>
                                        <h3>Equipment Currently Under Maintenance</h3>
                                        <p>
                                            {equipment.activeMaintenanceWorkOrderNumber
                                                ? `Active Work Order ${equipment.activeMaintenanceWorkOrderNumber}: ${equipment.activeMaintenanceTitle || ""}`
                                                : "Maintenance is currently in progress."}
                                        </p>
                                        <div className="eqd-maintenance-banner-meta">
                                            <span>
                                                <strong>Started:</strong>{" "}
                                                {formatDate(
                                                    equipment.activeMaintenanceStartAt
                                                )}
                                            </span>
                                            <span>
                                                <strong>Expected Completion:</strong>{" "}
                                                {formatDate(
                                                    equipment.activeMaintenanceExpectedEndAt
                                                )}
                                            </span>
                                            {equipment.activeMaintenanceTechnicianName && (
                                                <span>
                                                    <strong>Technician:</strong>{" "}
                                                    {
                                                        equipment.activeMaintenanceTechnicianName
                                                    }
                                                </span>
                                            )}
                                        </div>
                                    </div>
                                </div>

                                <div className="eqd-maintenance-banner-actions">
                                    {canOpenWorkOrder &&
                                        equipment.activeMaintenanceWorkOrderId && (
                                            <button
                                                type="button"
                                                className="eqd-btn-secondary"
                                                onClick={() =>
                                                    navigate(
                                                        `/work-orders/${equipment.activeMaintenanceWorkOrderId}`
                                                    )
                                                }
                                            >
                                                <ExternalLink size={15} />
                                                View Work Order
                                            </button>
                                        )}

                                    {canExtendActiveMaintenance && (
                                        <button
                                            type="button"
                                            className="eqd-btn-warning"
                                            onClick={() => {
                                                setExtendEndAt("");
                                                setExtendNotes("");
                                                setExtendPreview(null);
                                                setExtendError("");
                                                setShowExtendModal(true);
                                            }}
                                        >
                                            <CalendarPlus size={15} />
                                            Extend Maintenance
                                        </button>
                                    )}
                                </div>
                            </section>
                        )}

                        {/* HERO CARD */}
                        <section className="eqd-hero-card">
                            <div className="eqd-hero-left">
                                <div className="eqd-hero-icon">
                                    <FlaskConical size={26} />
                                </div>
                                <div>
                                    <span className="eqd-eyebrow">
                                        {equipment.assetTag || "EQUIPMENT"}
                                    </span>
                                    <h1>{equipment.name}</h1>
                                    <p>
                                        {equipment.categoryName || "Uncategorized"} ·{" "}
                                        {equipment.departmentName || "No department"} ·{" "}
                                        {equipment.institutionName || ""}
                                    </p>
                                </div>
                            </div>

                            <span
                                className={`eqd-status status-${(
                                    equipment.status || "unknown"
                                ).toLowerCase()}`}
                            >
                                {(equipment.status || "UNKNOWN").replaceAll("_", " ")}
                            </span>
                        </section>

                        {/* TABS */}
                        <div className="eqd-tabs">
                            <button
                                type="button"
                                className={activeTab === "overview" ? "active" : ""}
                                onClick={() => setActiveTab("overview")}
                            >
                                Overview
                            </button>

                            {canViewHistory && (
                                <button
                                    type="button"
                                    className={activeTab === "history" ? "active" : ""}
                                    onClick={() => setActiveTab("history")}
                                >
                                    <Wrench size={15} />
                                    Service History
                                </button>
                            )}

                            {canViewDowntime && (
                                <button
                                    type="button"
                                    className={activeTab === "downtime" ? "active" : ""}
                                    onClick={() => setActiveTab("downtime")}
                                >
                                    <BarChart3 size={15} />
                                    Downtime
                                </button>
                            )}

                            {canViewSchedules && (
                                <button
                                    type="button"
                                    className={activeTab === "schedules" ? "active" : ""}
                                    onClick={() => setActiveTab("schedules")}
                                >
                                    <CalendarClock size={15} />
                                    Preventive Schedules
                                </button>
                            )}

                            {canViewCalibration && (
                                <button
                                    type="button"
                                    className={activeTab === "calibration" ? "active" : ""}
                                    onClick={() => setActiveTab("calibration")}
                                >
                                    <ShieldCheck size={15} />
                                    Calibration
                                </button>
                            )}

                            {canViewDocuments && (
                                <button
                                    type="button"
                                    className={activeTab === "documents" ? "active" : ""}
                                    onClick={() => setActiveTab("documents")}
                                >
                                    <FolderOpen size={15} />
                                    Documents & Manuals
                                </button>
                            )}
                        </div>

                        {/* TAB CONTENT */}
                        {activeTab === "overview" && (
                            <section className="eqd-panel">
                                <h2>Equipment Specifications</h2>
                                <div className="eqd-info-grid">
                                    <div>
                                        <span>Model</span>
                                        <strong>{equipment.model || "—"}</strong>
                                    </div>
                                    <div>
                                        <span>Manufacturer</span>
                                        <strong>{equipment.manufacturer || "—"}</strong>
                                    </div>
                                    <div>
                                        <span>Serial Number</span>
                                        <strong>{equipment.serialNumber || "—"}</strong>
                                    </div>
                                    <div>
                                        <span>Location</span>
                                        <strong>{equipment.location || "—"}</strong>
                                    </div>
                                    <div>
                                        <span>Hourly Cost</span>
                                        <strong>
                                            {equipment.hourlyCost != null
                                                ? formatCurrency(equipment.hourlyCost)
                                                : "Not specified"}
                                        </strong>
                                    </div>
                                    <div>
                                        <span>Purchase Cost</span>
                                        <strong>
                                            {equipment.purchaseCost != null
                                                ? formatCurrency(equipment.purchaseCost)
                                                : "Not specified"}
                                        </strong>
                                    </div>
                                    <div>
                                        <span>Purchase Date</span>
                                        <strong>
                                            {formatDate(equipment.purchaseDate)}
                                        </strong>
                                    </div>
                                    <div>
                                        <span>Calibration Status</span>
                                        <strong>
                                            {equipment.calibrationStatus?.replaceAll(
                                                "_",
                                                " "
                                            ) || "—"}
                                        </strong>
                                    </div>
                                </div>
                            </section>
                        )}

                        {activeTab === "history" && canViewHistory && (
                            <section className="eqd-panel">
                                <div className="eqd-panel-header">
                                    <div>
                                        <h2>Completed Service History</h2>
                                        <p>
                                            Completed maintenance work orders,
                                            downtime, costs, and resolution notes.
                                        </p>
                                    </div>

                                    <div className="eqd-date-filters">
                                        <input
                                            type="date"
                                            value={fromDate}
                                            onChange={(e) => setFromDate(e.target.value)}
                                        />
                                        <input
                                            type="date"
                                            value={toDate}
                                            onChange={(e) => setToDate(e.target.value)}
                                        />
                                    </div>
                                </div>

                                {tabError && (
                                    <div className="eqd-error-banner">{tabError}</div>
                                )}

                                {tabLoading ? (
                                    <div className="eqd-loading">
                                        Loading service history...
                                    </div>
                                ) : history.length === 0 ? (
                                    <div className="eqd-empty">
                                        No completed maintenance history in this
                                        period.
                                    </div>
                                ) : (
                                    <div className="eqd-table-wrap">
                                        <table className="eqd-table">
                                            <thead>
                                                <tr>
                                                    <th>Work Order</th>
                                                    <th>Title</th>
                                                    <th>Type</th>
                                                    <th>Technician</th>
                                                    <th>Completed</th>
                                                    <th>Downtime</th>
                                                    <th>Cost</th>
                                                    <th>Resolution</th>
                                                </tr>
                                            </thead>
                                            <tbody>
                                                {history.map((item) => (
                                                    <tr key={item.workOrderId}>
                                                        <td>
                                                            {canOpenWorkOrder ? (
                                                                <button
                                                                    type="button"
                                                                    className="eqd-table-link"
                                                                    onClick={() =>
                                                                        navigate(
                                                                            `/work-orders/${item.workOrderId}`
                                                                        )
                                                                    }
                                                                >
                                                                    {
                                                                        item.workOrderNumber
                                                                    }
                                                                </button>
                                                            ) : (
                                                                item.workOrderNumber
                                                            )}
                                                        </td>
                                                        <td>{item.title}</td>
                                                        <td>{item.type}</td>
                                                        <td>
                                                            {item.technicianName ||
                                                                "—"}
                                                        </td>
                                                        <td>
                                                            {formatDate(
                                                                item.actualEndAt
                                                            )}
                                                        </td>
                                                        <td>
                                                            {item.downtimeMinutes ??
                                                                0}{" "}
                                                            min
                                                        </td>
                                                        <td>
                                                            {formatCurrency(
                                                                item.actualCost
                                                            )}
                                                        </td>
                                                        <td>
                                                            {item.resolutionNotes ||
                                                                "—"}
                                                        </td>
                                                    </tr>
                                                ))}
                                            </tbody>
                                        </table>
                                    </div>
                                )}
                            </section>
                        )}

                        {activeTab === "downtime" && canViewDowntime && (
                            <section className="eqd-panel">
                                <div className="eqd-panel-header">
                                    <div>
                                        <h2>Equipment Downtime Analysis</h2>
                                        <p>
                                            Compares total raw downtime against
                                            downtime during configured operating
                                            hours.
                                        </p>
                                    </div>

                                    <div className="eqd-date-filters">
                                        <input
                                            type="date"
                                            value={fromDate}
                                            onChange={(e) => setFromDate(e.target.value)}
                                        />
                                        <input
                                            type="date"
                                            value={toDate}
                                            onChange={(e) => setToDate(e.target.value)}
                                        />
                                    </div>
                                </div>

                                {tabError && (
                                    <div className="eqd-error-banner">{tabError}</div>
                                )}

                                {tabLoading ? (
                                    <div className="eqd-loading">
                                        Loading downtime metrics...
                                    </div>
                                ) : (
                                    <>
                                        <div className="eqd-metrics-grid">
                                            <div className="eqd-metric-card">
                                                <span>Total Work Orders</span>
                                                <strong>
                                                    {downtimeSummary?.totalWorkOrders ??
                                                        0}
                                                </strong>
                                            </div>
                                            <div className="eqd-metric-card">
                                                <span>Raw Downtime</span>
                                                <strong>{rawMinutes} min</strong>
                                            </div>
                                            <div className="eqd-metric-card">
                                                <span>Operating-Hours Downtime</span>
                                                <strong>{openMinutes} min</strong>
                                            </div>
                                            <div className="eqd-metric-card">
                                                <span>Avg Downtime / WO</span>
                                                <strong>
                                                    {downtimeSummary?.averageDowntimePerWorkOrderMinutes ??
                                                        0}{" "}
                                                    min
                                                </strong>
                                            </div>
                                            <div className="eqd-metric-card">
                                                <span>Operating Hours Lost</span>
                                                <strong>
                                                    {downtimeSummary?.openHoursLostPercentage ??
                                                        0}
                                                    %
                                                </strong>
                                            </div>
                                            <div className="eqd-metric-card">
                                                <span>Maintenance Cost</span>
                                                <strong>
                                                    {formatCurrency(
                                                        downtimeSummary?.totalMaintenanceCost ??
                                                            equipmentDowntime?.totalMaintenanceCost
                                                    )}
                                                </strong>
                                            </div>
                                        </div>

                                        <div className="eqd-chart-card">
                                            <h3>
                                                Raw Downtime vs Operating-Hours
                                                Downtime
                                            </h3>
                                            <div className="eqd-bar-row">
                                                <span>Raw Downtime (All Hours)</span>
                                                <div className="eqd-bar-track">
                                                    <div
                                                        className="eqd-bar-fill raw"
                                                        style={{
                                                            width: `${(rawMinutes / maxChartMinutes) * 100}%`,
                                                        }}
                                                    />
                                                </div>
                                                <strong>{rawMinutes} min</strong>
                                            </div>

                                            <div className="eqd-bar-row">
                                                <span>
                                                    Downtime During Operating Hours
                                                </span>
                                                <div className="eqd-bar-track">
                                                    <div
                                                        className="eqd-bar-fill open"
                                                        style={{
                                                            width: `${(openMinutes / maxChartMinutes) * 100}%`,
                                                        }}
                                                    />
                                                </div>
                                                <strong>{openMinutes} min</strong>
                                            </div>
                                        </div>
                                    </>
                                )}
                            </section>
                        )}

                        {activeTab === "schedules" && canViewSchedules && (
                            <section className="eqd-panel">
                                <div className="eqd-panel-header">
                                    <div>
                                        <h2>Preventive Maintenance Schedules</h2>
                                        <p>
                                            Recurring preventive maintenance plans
                                            for this equipment.
                                        </p>
                                    </div>
                                    <button
                                        type="button"
                                        className="eqd-btn-secondary"
                                        onClick={() =>
                                            navigate("/preventive-schedules")
                                        }
                                    >
                                        Manage All Schedules
                                    </button>
                                </div>

                                {tabLoading ? (
                                    <div className="eqd-loading">
                                        Loading schedules...
                                    </div>
                                ) : schedules.length === 0 ? (
                                    <div className="eqd-empty">
                                        No preventive schedules configured for this
                                        equipment.
                                    </div>
                                ) : (
                                    <div className="eqd-table-wrap">
                                        <table className="eqd-table">
                                            <thead>
                                                <tr>
                                                    <th>Title</th>
                                                    <th>Interval</th>
                                                    <th>Last Completed</th>
                                                    <th>Next Due</th>
                                                    <th>Condition</th>
                                                    <th>Active Status</th>
                                                    <th>Related Work Order</th>
                                                </tr>
                                            </thead>
                                            <tbody>
                                                {schedules.map((s) => (
                                                    <tr key={s.id}>
                                                        <td>{s.title}</td>
                                                        <td>
                                                            Every{" "}
                                                            {s.repeatIntervalDays}{" "}
                                                            days
                                                        </td>
                                                        <td>
                                                            {formatDate(
                                                                s.lastCompletedDate
                                                            )}
                                                        </td>
                                                        <td>
                                                            {formatDate(s.nextDueDate)}
                                                        </td>
                                                        <td>
                                                            <span
                                                                className={`eqd-cond cond-${(
                                                                    s.condition ||
                                                                    "ok"
                                                                ).toLowerCase()}`}
                                                            >
                                                                {s.condition}
                                                            </span>
                                                        </td>
                                                        <td>{s.status}</td>
                                                        <td>
                                                            {s.latestWorkOrderId ? (
                                                                <button
                                                                    type="button"
                                                                    className="eqd-table-link"
                                                                    onClick={() =>
                                                                        navigate(
                                                                            `/work-orders/${s.latestWorkOrderId}`
                                                                        )
                                                                    }
                                                                >
                                                                    {
                                                                        s.latestWorkOrderNumber
                                                                    }
                                                                </button>
                                                            ) : (
                                                                "—"
                                                            )}
                                                        </td>
                                                    </tr>
                                                ))}
                                            </tbody>
                                        </table>
                                    </div>
                                )}
                            </section>
                        )}

                        {activeTab === "calibration" && canViewCalibration && (
                            <section className="eqd-panel">
                                <div className="eqd-panel-header">
                                    <div>
                                        <h2>Calibration Records</h2>
                                        <p>
                                            Current calibration status:{" "}
                                            <strong>
                                                {equipment.calibrationStatus?.replaceAll(
                                                    "_",
                                                    " "
                                                ) || "NONE"}
                                            </strong>
                                        </p>
                                    </div>
                                    {[
                                        "LAB_MANAGER",
                                        "INSTITUTION_ADMINISTRATOR",
                                        "DEPARTMENT_HEAD",
                                        "LAB_TECHNICIAN",
                                    ].includes(role) && (
                                        <button
                                            type="button"
                                            className="eqd-secondary-btn"
                                            onClick={() => navigate("/calibration")}
                                        >
                                            Open Calibration Console
                                        </button>
                                    )}
                                </div>

                                {tabError && (
                                    <div className="eqd-error-banner">{tabError}</div>
                                )}

                                {tabLoading ? (
                                    <div className="eqd-loading">
                                        Loading calibration records...
                                    </div>
                                ) : calibrations.length === 0 ? (
                                    <div className="eqd-empty">
                                        No calibration records recorded for this
                                        equipment yet.
                                    </div>
                                ) : (
                                    <div className="eqd-table-wrap">
                                        <table className="eqd-table">
                                            <thead>
                                                <tr>
                                                    <th>Calibration Date</th>
                                                    <th>Next Due Date</th>
                                                    <th>Status</th>
                                                    <th>Result</th>
                                                    <th>Certificate No.</th>
                                                    <th>Performed By</th>
                                                    <th>Certificate File</th>
                                                </tr>
                                            </thead>
                                            <tbody>
                                                {calibrations.map((c) => (
                                                    <tr key={c.id}>
                                                        <td>{formatDate(c.calibrationDate)}</td>
                                                        <td>{formatDate(c.nextDueDate)}</td>
                                                        <td>
                                                            <span
                                                                className={`eqd-cond cond-${(
                                                                    c.calibrationStatus ||
                                                                    "none"
                                                                ).toLowerCase()}`}
                                                            >
                                                                {(c.calibrationStatus || "NONE").replaceAll(
                                                                    "_",
                                                                    " "
                                                                )}
                                                            </span>
                                                        </td>
                                                        <td>{c.results || "—"}</td>
                                                        <td>{c.certificateNumber || "—"}</td>
                                                        <td>{c.performedBy || "—"}</td>
                                                        <td>
                                                            {c.certificateFileId ? (
                                                                <button
                                                                    type="button"
                                                                    className="eqd-table-link"
                                                                    disabled={
                                                                        openingCertId ===
                                                                        c.certificateFileId
                                                                    }
                                                                    onClick={async () => {
                                                                        setOpeningCertId(
                                                                            c.certificateFileId
                                                                        );
                                                                        try {
                                                                            await openSignedFileDownload(
                                                                                c.certificateFileId,
                                                                                false
                                                                            );
                                                                        } catch (err) {
                                                                            setTabError(
                                                                                getApiError(
                                                                                    err,
                                                                                    "Failed to open calibration certificate."
                                                                                )
                                                                            );
                                                                        } finally {
                                                                            setOpeningCertId(null);
                                                                        }
                                                                    }}
                                                                >
                                                                    {openingCertId ===
                                                                    c.certificateFileId
                                                                        ? "Opening..."
                                                                        : c.certificateFileName ||
                                                                          "View Certificate"}
                                                                </button>
                                                            ) : (
                                                                "—"
                                                            )}
                                                        </td>
                                                    </tr>
                                                ))}
                                            </tbody>
                                        </table>
                                    </div>
                                )}
                            </section>
                        )}

                        {activeTab === "documents" && canViewDocuments && (
                            <section className="eqd-panel">
                                <div className="eqd-panel-header">
                                    <div>
                                        <h2>Equipment Documents & Manuals</h2>
                                        <p>
                                            View equipment manuals, SOPs, calibration certificates,
                                            and attached maintenance reports.
                                        </p>
                                    </div>

                                    {canUploadDocuments && (
                                        <div className="eqd-doc-category-picker">
                                            <label>
                                                Upload Category:
                                                <select
                                                    value={docUploadCategory}
                                                    onChange={(e) =>
                                                        setDocUploadCategory(e.target.value)
                                                    }
                                                >
                                                    <option value="EQUIPMENT_MANUAL">
                                                        Equipment Manual
                                                    </option>
                                                    <option value="EQUIPMENT_DOCUMENT">
                                                        Equipment Document
                                                    </option>
                                                    {(role === "LAB_MANAGER" ||
                                                        role === "LAB_TECHNICIAN") && (
                                                        <option value="CALIBRATION_CERTIFICATE">
                                                            Calibration Certificate
                                                        </option>
                                                    )}
                                                </select>
                                            </label>
                                        </div>
                                    )}
                                </div>

                                {tabError && (
                                    <div className="eqd-error-banner">{tabError}</div>
                                )}

                                {tabLoading ? (
                                    <div className="eqd-loading">
                                        Loading documents...
                                    </div>
                                ) : (
                                    <FileUploadField
                                        category={docUploadCategory}
                                        equipmentId={Number(equipmentId)}
                                        label="Attach Manual or Document (PDF, PNG, JPEG — max 10 MB)"
                                        files={equipmentFiles}
                                        canUpload={canUploadDocuments}
                                        canDelete={canDeleteDocuments}
                                        onUploaded={() => loadTabData()}
                                        onDeleted={() => loadTabData()}
                                    />
                                )}
                            </section>
                        )}
                    </>
                ) : null}

                {/* REPORT PROBLEM MODAL */}
                {showReportModal && equipment && (
                    <div
                        className="eqd-modal-overlay"
                        onClick={() => !reportSubmitting && setShowReportModal(false)}
                    >
                        <div
                            className="eqd-modal"
                            onClick={(e) => e.stopPropagation()}
                        >
                            <div className="eqd-modal-header">
                                <div>
                                    <h3>Report a Problem</h3>
                                    <p>
                                        {equipment.name} ({equipment.assetTag})
                                    </p>
                                </div>
                                <button
                                    type="button"
                                    className="eqd-modal-close"
                                    onClick={() => setShowReportModal(false)}
                                    disabled={reportSubmitting}
                                >
                                    <X size={18} />
                                </button>
                            </div>

                            <form className="eqd-form" onSubmit={handleSubmitReport}>
                                <label>
                                    Equipment
                                    <input
                                        type="text"
                                        value={`${equipment.name} (${equipment.assetTag})`}
                                        disabled
                                    />
                                </label>

                                <label>
                                    Problem Title *
                                    <input
                                        type="text"
                                        value={reportForm.title}
                                        onChange={(e) =>
                                            setReportForm((p) => ({
                                                ...p,
                                                title: e.target.value,
                                            }))
                                        }
                                        maxLength={150}
                                        placeholder="Summarize the fault or issue"
                                        required
                                    />
                                </label>

                                <label>
                                    Priority *
                                    <select
                                        value={reportForm.priority}
                                        onChange={(e) =>
                                            setReportForm((p) => ({
                                                ...p,
                                                priority: e.target.value,
                                            }))
                                        }
                                    >
                                        <option value="LOW">Low</option>
                                        <option value="MEDIUM">Medium</option>
                                        <option value="HIGH">High</option>
                                        <option value="CRITICAL">Critical</option>
                                    </select>
                                </label>

                                <label>
                                    Description *
                                    <textarea
                                        rows={4}
                                        maxLength={2000}
                                        value={reportForm.description}
                                        onChange={(e) =>
                                            setReportForm((p) => ({
                                                ...p,
                                                description: e.target.value,
                                            }))
                                        }
                                        placeholder="Describe symptoms, error messages, or safety concerns..."
                                        required
                                    />
                                </label>

                                {reportError && (
                                    <div className="eqd-error-banner">
                                        {reportError}
                                    </div>
                                )}

                                <div className="eqd-form-actions">
                                    <button
                                        type="button"
                                        className="eqd-btn-secondary"
                                        onClick={() => setShowReportModal(false)}
                                        disabled={reportSubmitting}
                                    >
                                        Cancel
                                    </button>
                                    <button
                                        type="submit"
                                        className="eqd-btn-primary"
                                        disabled={reportSubmitting}
                                    >
                                        {reportSubmitting
                                            ? "Submitting..."
                                            : "Submit Request"}
                                    </button>
                                </div>
                            </form>
                        </div>
                    </div>
                )}

                {/* EXTEND MAINTENANCE MODAL */}
                {showExtendModal && equipment && (
                    <div
                        className="eqd-modal-overlay"
                        onClick={() => !extendLoading && setShowExtendModal(false)}
                    >
                        <div
                            className="eqd-modal"
                            onClick={(e) => e.stopPropagation()}
                        >
                            <div className="eqd-modal-header">
                                <div>
                                    <h3>Extend Maintenance Completion</h3>
                                    <p>
                                        {equipment.activeMaintenanceWorkOrderNumber} ·
                                        Current Expected End:{" "}
                                        {formatDate(
                                            equipment.activeMaintenanceExpectedEndAt
                                        )}
                                    </p>
                                </div>
                                <button
                                    type="button"
                                    className="eqd-modal-close"
                                    onClick={() => setShowExtendModal(false)}
                                    disabled={extendLoading}
                                >
                                    <X size={18} />
                                </button>
                            </div>

                            {!extendPreview ? (
                                <form
                                    className="eqd-form"
                                    onSubmit={handlePreviewExtend}
                                >
                                    <label>
                                        New Expected End Date/Time *
                                        <input
                                            type="datetime-local"
                                            value={extendEndAt}
                                            onChange={(e) =>
                                                setExtendEndAt(e.target.value)
                                            }
                                            required
                                        />
                                    </label>

                                    <label>
                                        Extension Notes (Optional)
                                        <textarea
                                            rows={3}
                                            value={extendNotes}
                                            onChange={(e) =>
                                                setExtendNotes(e.target.value)
                                            }
                                            placeholder="Reason for extending maintenance..."
                                        />
                                    </label>

                                    {extendError && (
                                        <div className="eqd-error-banner">
                                            {extendError}
                                        </div>
                                    )}

                                    <div className="eqd-form-actions">
                                        <button
                                            type="button"
                                            className="eqd-btn-secondary"
                                            onClick={() =>
                                                setShowExtendModal(false)
                                            }
                                            disabled={extendLoading}
                                        >
                                            Cancel
                                        </button>
                                        <button
                                            type="submit"
                                            className="eqd-btn-warning"
                                            disabled={extendLoading}
                                        >
                                            {extendLoading
                                                ? "Checking..."
                                                : "Preview Impact"}
                                        </button>
                                    </div>
                                </form>
                            ) : (
                                <div className="eqd-form">
                                    <p style={{ margin: 0, fontSize: 14 }}>
                                        <strong>New Expected End:</strong>{" "}
                                        {formatDate(extendPreview.expectedEndAt)}
                                    </p>
                                    <p style={{ margin: 0, fontSize: 14 }}>
                                        <strong>
                                            Additional Bookings to Cancel:
                                        </strong>{" "}
                                        {extendPreview.affectedBookings?.length || 0}
                                    </p>
                                    <p style={{ margin: 0, fontSize: 14 }}>
                                        <strong>Waitlist Offers to Expire:</strong>{" "}
                                        {extendPreview.affectedWaitlistOffersCount || 0}
                                    </p>

                                    {extendPreview.hasActiveBookingConflict && (
                                        <div className="eqd-error-banner">
                                            Cannot extend: an active IN USE booking
                                            overlaps the extension period.
                                        </div>
                                    )}

                                    {extendPreview.affectedBookings?.length > 0 && (
                                        <div className="eqd-impact-list">
                                            {extendPreview.affectedBookings.map(
                                                (b) => (
                                                    <div
                                                        key={b.bookingId}
                                                        className="eqd-impact-item"
                                                    >
                                                        <strong>
                                                            Booking #{b.bookingId} —{" "}
                                                            {b.userName} (
                                                            {b.currentStatus})
                                                        </strong>
                                                        <span>
                                                            {formatDate(b.startTime)}{" "}
                                                            → {formatDate(b.endTime)}
                                                        </span>
                                                    </div>
                                                )
                                            )}
                                        </div>
                                    )}

                                    {extendError && (
                                        <div className="eqd-error-banner">
                                            {extendError}
                                        </div>
                                    )}

                                    <div className="eqd-form-actions">
                                        <button
                                            type="button"
                                            className="eqd-btn-secondary"
                                            onClick={() => setExtendPreview(null)}
                                            disabled={extendLoading}
                                        >
                                            Back
                                        </button>
                                        <button
                                            type="button"
                                            className="eqd-btn-warning"
                                            onClick={handleConfirmExtend}
                                            disabled={
                                                extendLoading ||
                                                extendPreview.hasActiveBookingConflict
                                            }
                                        >
                                            {extendLoading
                                                ? "Extending..."
                                                : "Confirm Extension"}
                                        </button>
                                    </div>
                                </div>
                            )}
                        </div>
                    </div>
                )}
            </div>
        </DashboardLayout>
    );
}
