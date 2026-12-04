import { useEffect, useState, useCallback } from "react";
import { useNavigate, useParams } from "react-router-dom";
import {
    ArrowLeft,
    RefreshCw,
    ClipboardList,
    Wrench,
    Calendar,
    User,
    Clock,
    DollarSign,
    FileText,
    Play,
    CheckCircle,
    Plus,
    AlertTriangle,
    Ban,
    CalendarPlus,
    X,
    ExternalLink,
} from "lucide-react";

import api from "../api";
import DashboardLayout from "../dashboards/DashboardLayout";
import FileUploadField from "../components/FileUploadField";
import "./WorkOrderDetails.css";

const getApiError = (err, fallback) =>
    err.response?.data?.message ||
    err.response?.data?.error ||
    (typeof err.response?.data === "string" && err.response.data) ||
    fallback;

function WorkOrderDetails() {
    const { workOrderId } = useParams();
    const navigate = useNavigate();

    const [workOrder, setWorkOrder] = useState(null);
    const [serviceLogs, setServiceLogs] = useState([]);
    const [technicians, setTechnicians] = useState([]);
    const [selectedTechnicianId, setSelectedTechnicianId] = useState("");

    const [loading, setLoading] = useState(true);
    const [assigning, setAssigning] = useState(false);
    const [assignmentMessage, setAssignmentMessage] = useState("");
    const [assignmentError, setAssignmentError] = useState("");
    const [technicianError, setTechnicianError] = useState("");
    const [error, setError] = useState("");

    // Workflow inputs
    const [expectedEndAt, setExpectedEndAt] = useState("");
    const [startNotes, setStartNotes] = useState("");
    const [extendExpectedEndAt, setExtendExpectedEndAt] = useState("");
    const [extendNotes, setExtendNotes] = useState("");
    const [serviceLogNotes, setServiceLogNotes] = useState("");
    const [resolutionNotes, setResolutionNotes] = useState("");
    const [actualCost, setActualCost] = useState("");
    const [workOrderFiles, setWorkOrderFiles] = useState([]);
    const [calibrationDate, setCalibrationDate] = useState(() =>
        new Date().toISOString().slice(0, 10)
    );
    const [nextDueDate, setNextDueDate] = useState("");
    const [certificateNumber, setCertificateNumber] = useState("");
    const [performedBy, setPerformedBy] = useState(
        sessionStorage.getItem("userName") || ""
    );
    const [calibrationResults, setCalibrationResults] = useState("PASSED");
    const [certificateFileId, setCertificateFileId] = useState(null);

    const [startingWork, setStartingWork] = useState(false);
    const [extendingWork, setExtendingWork] = useState(false);
    const [addingLog, setAddingLog] = useState(false);
    const [completingWork, setCompletingWork] = useState(false);
    const [cancellingWork, setCancellingWork] = useState(false);

    const [workflowMessage, setWorkflowMessage] = useState("");
    const [workflowError, setWorkflowError] = useState("");

    // Preview & Cancel modals
    const [previewModal, setPreviewModal] = useState(null); // { mode: 'start' | 'extend', data, expectedEndAt, notes }
    const [loadingPreview, setLoadingPreview] = useState(false);
    const [showCancelModal, setShowCancelModal] = useState(false);
    const [cancelNotes, setCancelNotes] = useState("");
    const [cancelError, setCancelError] = useState("");

    const userRole = (sessionStorage.getItem("userRole") || "").toUpperCase();
    const currentUserId = Number(sessionStorage.getItem("userId"));

    const isManager = userRole === "LAB_MANAGER";
    const isTechnician = userRole === "LAB_TECHNICIAN";

    const isAssignedTechnician =
        isTechnician &&
        workOrder?.assignedTechnicianId != null &&
        Number(workOrder.assignedTechnicianId) === currentUserId;

    const isAssigned = workOrder?.status === "ASSIGNED";
    const isInProgress = workOrder?.status === "IN_PROGRESS";
    const isCompleted = workOrder?.status === "COMPLETED";
    const isCancelled = workOrder?.status === "CANCELLED";

    const canAssign = isManager && !isInProgress && !isCompleted && !isCancelled;
    const canCancel = isManager && !isCompleted && !isCancelled;
    const canExtend = isInProgress && (isAssignedTechnician || isManager);
    const canAddNote = isManager || isAssignedTechnician;

    const fetchDetails = useCallback(async () => {
        setLoading(true);
        setError("");

        try {
            const [detailsResponse, logsResponse, filesResponse] = await Promise.all([
                api.get(`/maintenance/work-orders/${workOrderId}`),
                api.get(`/maintenance/work-orders/${workOrderId}/service-logs`),
                api.get(`/files/work-order/${workOrderId}`).catch(() => ({ data: [] })),
            ]);

            const details = detailsResponse.data;
            setWorkOrder(details);

            setSelectedTechnicianId(
                details.assignedTechnicianId != null
                    ? String(details.assignedTechnicianId)
                    : ""
            );

            setServiceLogs(
                Array.isArray(logsResponse.data) ? logsResponse.data : []
            );
            setWorkOrderFiles(
                Array.isArray(filesResponse.data) ? filesResponse.data : []
            );

            setResolutionNotes(details.resolutionNotes || "");
            setActualCost(
                details.actualCost != null ? String(details.actualCost) : ""
            );
        } catch (err) {
            console.error("Work order details error:", err);
            setError(getApiError(err, "Unable to load work order details."));
        } finally {
            setLoading(false);
        }
    }, [workOrderId]);

    const fetchTechnicians = useCallback(async () => {
        if (!isManager) return;
        setTechnicianError("");
        try {
            const response = await api.get("/maintenance/technicians");
            setTechnicians(Array.isArray(response.data) ? response.data : []);
        } catch (err) {
            setTechnicianError(getApiError(err, "Unable to load technicians."));
        }
    }, [isManager]);

    useEffect(() => {
        let active = true;
        Promise.resolve().then(async () => {
            if (!active) return;
            await fetchDetails();
        });
        return () => {
            active = false;
        };
    }, [fetchDetails]);

    useEffect(() => {
        let active = true;
        Promise.resolve().then(async () => {
            if (!active) return;
            await fetchTechnicians();
        });
        return () => {
            active = false;
        };
    }, [fetchTechnicians]);

    // ASSIGN OR REASSIGN TECHNICIAN
    const handleAssignTechnician = async () => {
        if (!selectedTechnicianId) {
            setAssignmentError("Please select a technician.");
            return;
        }

        setAssigning(true);
        setAssignmentMessage("");
        setAssignmentError("");

        try {
            await api.patch(`/maintenance/work-orders/${workOrderId}/assign`, {
                technicianId: Number(selectedTechnicianId),
            });

            setAssignmentMessage("Technician assigned successfully!");
            await fetchDetails();
        } catch (err) {
            setAssignmentError(getApiError(err, "Failed to assign technician."));
        } finally {
            setAssigning(false);
        }
    };

    // PREVIEW IMPACT BEFORE START
    const handlePreviewStart = async () => {
        if (!expectedEndAt) {
            setWorkflowError("Please select the expected maintenance end time.");
            return;
        }

        setLoadingPreview(true);
        setWorkflowError("");
        setWorkflowMessage("");

        try {
            const res = await api.get(
                `/maintenance/work-orders/${workOrderId}/preview-start`,
                { params: { expectedEndAt } }
            );
            setPreviewModal({
                mode: "start",
                data: res.data,
                expectedEndAt,
                notes: startNotes.trim() || "Maintenance work started",
            });
        } catch (err) {
            setWorkflowError(getApiError(err, "Unable to preview maintenance impact."));
        } finally {
            setLoadingPreview(false);
        }
    };

    // PREVIEW IMPACT BEFORE EXTEND
    const handlePreviewExtend = async () => {
        if (!extendExpectedEndAt) {
            setWorkflowError("Please select the new expected end time.");
            return;
        }

        setLoadingPreview(true);
        setWorkflowError("");
        setWorkflowMessage("");

        try {
            const res = await api.get(
                `/maintenance/work-orders/${workOrderId}/preview-extend`,
                { params: { expectedEndAt: extendExpectedEndAt } }
            );
            setPreviewModal({
                mode: "extend",
                data: res.data,
                expectedEndAt: extendExpectedEndAt,
                notes: extendNotes.trim() || "Expected maintenance end time extended",
            });
        } catch (err) {
            setWorkflowError(getApiError(err, "Unable to preview extension impact."));
        } finally {
            setLoadingPreview(false);
        }
    };

    // CONFIRM START OR EXTEND AFTER PREVIEW
    const confirmPreviewAction = async () => {
        if (!previewModal) return;

        const isStart = previewModal.mode === "start";
        if (isStart) setStartingWork(true);
        else setExtendingWork(true);

        setWorkflowError("");
        setWorkflowMessage("");

        try {
            const endpoint = isStart
                ? `/maintenance/work-orders/${workOrderId}/start`
                : `/maintenance/work-orders/${workOrderId}/extend`;

            await api.patch(endpoint, {
                expectedEndAt: previewModal.expectedEndAt,
                notes: previewModal.notes,
            });

            setWorkflowMessage(
                isStart
                    ? "Maintenance work started and equipment marked UNDER MAINTENANCE."
                    : "Maintenance expected completion extended."
            );
            setPreviewModal(null);
            if (isStart) {
                setExpectedEndAt("");
                setStartNotes("");
            } else {
                setExtendExpectedEndAt("");
                setExtendNotes("");
            }
            await fetchDetails();
        } catch (err) {
            setWorkflowError(
                getApiError(
                    err,
                    isStart ? "Failed to start maintenance." : "Failed to extend maintenance."
                )
            );
            setPreviewModal(null);
        } finally {
            setStartingWork(false);
            setExtendingWork(false);
        }
    };

    // CANCEL WORK ORDER
    const handleCancelWorkOrder = async (e) => {
        e.preventDefault();
        setCancellingWork(true);
        setCancelError("");
        setWorkflowMessage("");
        setWorkflowError("");

        try {
            await api.patch(`/maintenance/work-orders/${workOrderId}/cancel`, {
                notes: cancelNotes.trim() || "Work order cancelled by Lab Manager",
            });
            setShowCancelModal(false);
            setCancelNotes("");
            setWorkflowMessage("Work order cancelled.");
            await fetchDetails();
        } catch (err) {
            setCancelError(getApiError(err, "Failed to cancel work order."));
        } finally {
            setCancellingWork(false);
        }
    };

    // ADD SERVICE LOG
    const handleAddServiceLog = async () => {
        if (!serviceLogNotes.trim()) {
            setWorkflowError("Please enter service log notes.");
            return;
        }

        setAddingLog(true);
        setWorkflowMessage("");
        setWorkflowError("");

        try {
            await api.post(`/maintenance/work-orders/${workOrderId}/service-logs`, {
                notes: serviceLogNotes.trim(),
            });

            setWorkflowMessage("Service log added successfully!");
            setServiceLogNotes("");
            await fetchDetails();
        } catch (err) {
            setWorkflowError(getApiError(err, "Failed to add service log."));
        } finally {
            setAddingLog(false);
        }
    };

    // COMPLETE MAINTENANCE
    const handleCompleteWork = async () => {
        if (!resolutionNotes.trim()) {
            setWorkflowError(
                "Please enter resolution notes before completing the work."
            );
            return;
        }

        const isCalibration = workOrder?.type === "CALIBRATION";
        if (isCalibration) {
            if (!calibrationDate || !nextDueDate || !certificateNumber.trim()) {
                setWorkflowError(
                    "Calibration date, next due date, and certificate number are required to complete a calibration work order."
                );
                return;
            }
            if (nextDueDate < calibrationDate) {
                setWorkflowError("Next due date cannot be before calibration date.");
                return;
            }
        }

        setCompletingWork(true);
        setWorkflowMessage("");
        setWorkflowError("");

        try {
            const payload = {
                resolutionNotes: resolutionNotes.trim(),
                actualCost: actualCost === "" ? null : Number(actualCost),
                notes: resolutionNotes.trim(),
            };

            if (isCalibration) {
                payload.calibrationDate = calibrationDate;
                payload.nextDueDate = nextDueDate;
                payload.certificateNumber = certificateNumber.trim() || null;
                payload.performedBy = performedBy.trim() || null;
                payload.calibrationResults = calibrationResults;
                payload.certificateFileId = certificateFileId;
            }

            await api.patch(`/maintenance/work-orders/${workOrderId}/complete`, payload);

            setWorkflowMessage("Work order completed successfully!");
            await fetchDetails();
        } catch (err) {
            setWorkflowError(getApiError(err, "Failed to complete work order."));
        } finally {
            setCompletingWork(false);
        }
    };

    const formatDate = (value) => {
        if (!value) return "Not specified";
        const date = new Date(value);
        if (Number.isNaN(date.getTime())) return value;
        return date.toLocaleString("en-IN", {
            dateStyle: "medium",
            timeStyle: "short",
        });
    };

    const formatCurrency = (value) => {
        if (value == null) return "Not recorded";
        return `₹${Number(value).toLocaleString("en-IN")}`;
    };

    const statusClass = (status) =>
        (status || "UNKNOWN").toLowerCase().replaceAll("_", "-");

    if (loading) {
        return (
            <DashboardLayout title="Work Order Details">
                <div className="wo-details-page">
                    <div className="wo-details-loading">
                        <RefreshCw className="wo-spin" size={22} />
                        <p>Loading work order details...</p>
                    </div>
                </div>
            </DashboardLayout>
        );
    }

    return (
        <DashboardLayout title="Work Order Details">
            <div className="wo-details-page">
                {/* HEADER */}
                <div className="wo-details-header">
                    <button
                        className="wo-back-btn"
                        onClick={() => navigate("/work-orders")}
                    >
                        <ArrowLeft size={18} />
                        Back to Work Orders
                    </button>

                    <div style={{ display: "flex", gap: 10, flexWrap: "wrap" }}>
                        {canCancel && (
                            <button
                                type="button"
                                className="wo-cancel-order-btn"
                                onClick={() => {
                                    setCancelNotes("");
                                    setCancelError("");
                                    setShowCancelModal(true);
                                }}
                            >
                                <Ban size={16} />
                                Cancel Work Order
                            </button>
                        )}

                        <button
                            className="wo-refresh-btn"
                            onClick={() => {
                                fetchDetails();
                                fetchTechnicians();
                            }}
                        >
                            <RefreshCw size={16} />
                            Refresh
                        </button>
                    </div>
                </div>

                {error ? (
                    <div className="wo-details-error">
                        <p>{error}</p>
                        <button onClick={fetchDetails}>Try Again</button>
                    </div>
                ) : workOrder ? (
                    <>
                        {/* TITLE */}
                        <section className="wo-details-title-card">
                            <div className="wo-details-title-left">
                                <div className="wo-details-icon">
                                    <ClipboardList size={24} />
                                </div>

                                <div>
                                    <p className="wo-details-eyebrow">WORK ORDER</p>
                                    <h1>
                                        {workOrder.workOrderNumber ||
                                            `Work Order #${workOrder.id}`}
                                    </h1>
                                    <p className="wo-details-subtitle">
                                        {workOrder.title || "Maintenance Work Order"}
                                    </p>
                                </div>
                            </div>

                            <div className="wo-details-badges">
                                <span
                                    className={`wo-details-status ${statusClass(
                                        workOrder.status
                                    )}`}
                                >
                                    {workOrder.status?.replaceAll("_", " ") ||
                                        "UNKNOWN"}
                                </span>

                                <span
                                    className={`wo-details-priority ${statusClass(
                                        workOrder.priority
                                    )}`}
                                >
                                    {workOrder.priority || "UNSPECIFIED"} PRIORITY
                                </span>
                            </div>
                        </section>

                        {workflowMessage && (
                            <div className="wo-workflow-success" role="status">
                                {workflowMessage}
                            </div>
                        )}

                        {workflowError && (
                            <div className="wo-workflow-error" role="alert">
                                {workflowError}
                            </div>
                        )}

                        {/* WORKFLOW ACTIONS */}
                        {((isAssignedTechnician && (isAssigned || isInProgress)) ||
                            canExtend ||
                            canAddNote) && (
                            <section className="wo-details-card wo-workflow-card">
                                <h2>
                                    <Wrench size={18} />
                                    Maintenance Workflow & Notes
                                </h2>

                                {/* START WORK */}
                                {isAssignedTechnician && isAssigned && (
                                    <div className="wo-workflow-section">
                                        <h3>
                                            <Play size={17} />
                                            Start Maintenance
                                        </h3>

                                        <label>Expected Maintenance End *</label>
                                        <input
                                            type="datetime-local"
                                            value={expectedEndAt}
                                            onChange={(e) =>
                                                setExpectedEndAt(e.target.value)
                                            }
                                            disabled={startingWork || loadingPreview}
                                        />

                                        <label>Start Notes (Optional)</label>
                                        <textarea
                                            value={startNotes}
                                            onChange={(e) =>
                                                setStartNotes(e.target.value)
                                            }
                                            placeholder="Describe initial observations..."
                                            rows={3}
                                            disabled={startingWork || loadingPreview}
                                        />

                                        <button
                                            className="wo-workflow-btn wo-start-btn"
                                            onClick={handlePreviewStart}
                                            disabled={startingWork || loadingPreview}
                                        >
                                            <Play size={16} />
                                            {loadingPreview
                                                ? "Checking booking impact..."
                                                : startingWork
                                                ? "Starting..."
                                                : "Preview Impact & Start Work"}
                                        </button>
                                    </div>
                                )}

                                {/* EXTEND EXPECTED COMPLETION */}
                                {canExtend && (
                                    <div className="wo-workflow-section">
                                        <h3>
                                            <CalendarPlus size={17} />
                                            Extend Expected Completion
                                        </h3>

                                        <label>
                                            New Expected Maintenance End * (Current:{" "}
                                            {formatDate(workOrder.expectedEndAt)})
                                        </label>
                                        <input
                                            type="datetime-local"
                                            value={extendExpectedEndAt}
                                            onChange={(e) =>
                                                setExtendExpectedEndAt(
                                                    e.target.value
                                                )
                                            }
                                            disabled={extendingWork || loadingPreview}
                                        />

                                        <label>Extension Reason / Notes (Optional)</label>
                                        <textarea
                                            value={extendNotes}
                                            onChange={(e) =>
                                                setExtendNotes(e.target.value)
                                            }
                                            placeholder="Explain why additional maintenance time is required..."
                                            rows={2}
                                            disabled={extendingWork || loadingPreview}
                                        />

                                        <button
                                            type="button"
                                            className="wo-workflow-btn wo-extend-btn"
                                            onClick={handlePreviewExtend}
                                            disabled={extendingWork || loadingPreview}
                                        >
                                            <CalendarPlus size={16} />
                                            {loadingPreview
                                                ? "Checking additional bookings..."
                                                : extendingWork
                                                ? "Extending..."
                                                : "Preview Extension Impact & Extend"}
                                        </button>
                                    </div>
                                )}

                                {/* ADD SERVICE LOG */}
                                {canAddNote && !isCancelled && (
                                    <div className="wo-workflow-section">
                                        <h3>
                                            <FileText size={17} />
                                            Add Service Log Note
                                        </h3>

                                        <label>Notes</label>
                                        <textarea
                                            value={serviceLogNotes}
                                            onChange={(e) =>
                                                setServiceLogNotes(e.target.value)
                                            }
                                            placeholder="Describe work performed, observations, parts replaced, or manager instructions..."
                                            rows={3}
                                            disabled={addingLog}
                                        />

                                        <button
                                            className="wo-workflow-btn wo-log-btn"
                                            onClick={handleAddServiceLog}
                                            disabled={
                                                addingLog ||
                                                !serviceLogNotes.trim()
                                            }
                                        >
                                            <Plus size={16} />
                                            {addingLog
                                                ? "Saving..."
                                                : "Add Service Log"}
                                        </button>
                                    </div>
                                )}

                                {/* COMPLETE WORK */}
                                {isAssignedTechnician && isInProgress && (
                                    <div className="wo-workflow-section wo-complete-section">
                                        <h3>
                                            <CheckCircle size={17} />
                                            {workOrder.type === "CALIBRATION"
                                                ? "Complete Calibration & Work Order"
                                                : "Complete Maintenance"}
                                        </h3>

                                        {workOrder.type === "CALIBRATION" && (
                                            <div className="wo-calibration-fields">
                                                <label>Calibration Date *</label>
                                                <input
                                                    type="date"
                                                    value={calibrationDate}
                                                    onChange={(e) =>
                                                        setCalibrationDate(e.target.value)
                                                    }
                                                    disabled={completingWork}
                                                />

                                                <label>Next Calibration Due Date *</label>
                                                <input
                                                    type="date"
                                                    value={nextDueDate}
                                                    onChange={(e) =>
                                                        setNextDueDate(e.target.value)
                                                    }
                                                    disabled={completingWork}
                                                />

                                                <label>Calibration Result *</label>
                                                <select
                                                    value={calibrationResults}
                                                    onChange={(e) =>
                                                        setCalibrationResults(e.target.value)
                                                    }
                                                    disabled={completingWork}
                                                >
                                                    <option value="PASSED">PASSED</option>
                                                    <option value="ADJUSTED">ADJUSTED</option>
                                                    <option value="CONDITIONAL">CONDITIONAL</option>
                                                    <option value="FAILED">FAILED</option>
                                                </select>

                                                <label>Certificate Number *</label>
                                                <input
                                                    type="text"
                                                    value={certificateNumber}
                                                    onChange={(e) =>
                                                        setCertificateNumber(e.target.value)
                                                    }
                                                    placeholder="e.g., CAL-2026-041"
                                                    disabled={completingWork}
                                                />

                                                <label>Performed By</label>
                                                <input
                                                    type="text"
                                                    value={performedBy}
                                                    onChange={(e) =>
                                                        setPerformedBy(e.target.value)
                                                    }
                                                    placeholder="Technician or external lab name"
                                                    disabled={completingWork}
                                                />

                                                    <FileUploadField
                                                    category="CALIBRATION_CERTIFICATE"
                                                    equipmentId={workOrder.equipmentId}
                                                    workOrderId={workOrder.id}
                                                    label="Upload Calibration Certificate (Optional — PDF, PNG, JPEG)"
                                                    files={workOrderFiles.filter(
                                                        (f) => f.id === certificateFileId
                                                    )}
                                                    canDelete={true}
                                                    singleSelectionNote={
                                                        certificateFileId
                                                            ? `Linked certificate file #${certificateFileId}`
                                                            : undefined
                                                    }
                                                    onUploaded={(uploaded) => {
                                                        setCertificateFileId(uploaded.id);
                                                        fetchDetails();
                                                    }}
                                                    onDeleted={() => {
                                                        setCertificateFileId(null);
                                                        fetchDetails();
                                                    }}
                                                />
                                            </div>
                                        )}

                                        <label>Resolution Notes (Required) *</label>
                                        <textarea
                                            value={resolutionNotes}
                                            onChange={(e) =>
                                                setResolutionNotes(e.target.value)
                                            }
                                            placeholder="Describe the problem, repair performed, and final result..."
                                            rows={4}
                                            disabled={completingWork}
                                        />

                                        <label>Actual Maintenance Cost (₹)</label>
                                        <input
                                            type="number"
                                            min="0"
                                            step="0.01"
                                            value={actualCost}
                                            onChange={(e) =>
                                                setActualCost(e.target.value)
                                            }
                                            placeholder="Enter actual cost"
                                            disabled={completingWork}
                                        />

                                        <button
                                            className="wo-workflow-btn wo-complete-btn"
                                            onClick={handleCompleteWork}
                                            disabled={
                                                completingWork ||
                                                !resolutionNotes.trim()
                                            }
                                        >
                                            <CheckCircle size={16} />
                                            {completingWork
                                                ? "Completing..."
                                                : "Complete Work"}
                                        </button>
                                    </div>
                                )}
                            </section>
                        )}

                        {/* INFORMATION GRID */}
                        <div className="wo-details-grid">
                            {/* EQUIPMENT */}
                            <section className="wo-details-card">
                                <h2>
                                    <Wrench size={18} />
                                    Equipment Information
                                </h2>

                                <div className="wo-details-info">
                                    <span>Equipment</span>
                                    <strong>
                                        {workOrder.equipmentName || "Unknown"}
                                    </strong>
                                </div>

                                <div className="wo-details-info">
                                    <span>Asset Tag</span>
                                    <strong>{workOrder.assetTag || "—"}</strong>
                                </div>

                                <div className="wo-details-info">
                                    <span>Department</span>
                                    <strong>
                                        {workOrder.departmentName || "—"}
                                    </strong>
                                </div>

                                <div className="wo-details-info">
                                    <span>Equipment Status</span>
                                    <strong>
                                        {workOrder.equipmentStatus?.replaceAll(
                                            "_",
                                            " "
                                        ) || "—"}
                                    </strong>
                                </div>

                                <div className="wo-details-info">
                                    <span>Work Order Type</span>
                                    <strong>{workOrder.type || "—"}</strong>
                                </div>

                                <div className="wo-details-info">
                                    <span>Maintenance Request ID</span>
                                    <strong>
                                        {workOrder.maintenanceRequestId ?? "—"}
                                    </strong>
                                </div>

                                {workOrder.equipmentId && (
                                    <div style={{ marginTop: 14 }}>
                                        <button
                                            type="button"
                                            className="wo-refresh-btn"
                                            onClick={() =>
                                                navigate(
                                                    `/equipment/${workOrder.equipmentId}`
                                                )
                                            }
                                        >
                                            <ExternalLink size={15} />
                                            Open Equipment Details
                                        </button>
                                    </div>
                                )}
                            </section>

                            {/* ASSIGNMENT */}
                            <section className="wo-details-card">
                                <h2>
                                    <User size={18} />
                                    Assignment Information
                                </h2>

                                <div className="wo-details-info">
                                    <span>Assigned Technician</span>
                                    <strong>
                                        {workOrder.assignedTechnicianName ||
                                            "Not assigned"}
                                    </strong>
                                </div>

                                <div className="wo-details-info">
                                    <span>Technician ID</span>
                                    <strong>
                                        {workOrder.assignedTechnicianId ?? "—"}
                                    </strong>
                                </div>

                                <div className="wo-details-info">
                                    <span>Created By</span>
                                    <strong>
                                        {workOrder.createdByName || "—"}
                                    </strong>
                                </div>

                                {canAssign && (
                                    <div className="wo-assignment-controls">
                                        <label htmlFor="wo-technician-select">
                                            {workOrder.assignedTechnicianId
                                                ? "Reassign Technician"
                                                : "Assign Technician"}
                                        </label>

                                        <select
                                            id="wo-technician-select"
                                            value={selectedTechnicianId}
                                            onChange={(e) => {
                                                setSelectedTechnicianId(
                                                    e.target.value
                                                );
                                                setAssignmentMessage("");
                                                setAssignmentError("");
                                            }}
                                            disabled={assigning}
                                        >
                                            <option value="">
                                                -- Select Technician --
                                            </option>
                                            {technicians.map((tech) => (
                                                <option
                                                    key={tech.id}
                                                    value={String(tech.id)}
                                                >
                                                    {tech.fullName} ({tech.email})
                                                </option>
                                            ))}
                                        </select>

                                        {technicianError && (
                                            <p className="wo-assignment-error">
                                                {technicianError}
                                            </p>
                                        )}

                                        {assignmentError && (
                                            <p className="wo-assignment-error">
                                                {assignmentError}
                                            </p>
                                        )}

                                        {assignmentMessage && (
                                            <p className="wo-assignment-success">
                                                {assignmentMessage}
                                            </p>
                                        )}

                                        <button
                                            className="wo-assign-btn"
                                            onClick={handleAssignTechnician}
                                            disabled={
                                                assigning ||
                                                !selectedTechnicianId ||
                                                technicians.length === 0
                                            }
                                        >
                                            {assigning
                                                ? "Assigning..."
                                                : workOrder.assignedTechnicianId
                                                ? "Reassign Technician"
                                                : "Assign Technician"}
                                        </button>
                                    </div>
                                )}
                            </section>

                            {/* SCHEDULE */}
                            <section className="wo-details-card">
                                <h2>
                                    <Calendar size={18} />
                                    Schedule
                                </h2>

                                <div className="wo-details-info">
                                    <span>Scheduled Date</span>
                                    <strong>
                                        {formatDate(workOrder.scheduledDate)}
                                    </strong>
                                </div>

                                <div className="wo-details-info">
                                    <span>Expected Start</span>
                                    <strong>
                                        {formatDate(workOrder.expectedStartAt)}
                                    </strong>
                                </div>

                                <div className="wo-details-info">
                                    <span>Expected End</span>
                                    <strong>
                                        {formatDate(workOrder.expectedEndAt)}
                                    </strong>
                                </div>

                                <div className="wo-details-info">
                                    <span>Actual Start</span>
                                    <strong>
                                        {formatDate(workOrder.actualStartAt)}
                                    </strong>
                                </div>

                                <div className="wo-details-info">
                                    <span>Actual End</span>
                                    <strong>
                                        {formatDate(workOrder.actualEndAt)}
                                    </strong>
                                </div>
                            </section>

                            {/* COST & DOWNTIME */}
                            <section className="wo-details-card">
                                <h2>
                                    <DollarSign size={18} />
                                    Cost & Downtime
                                </h2>

                                <div className="wo-details-info">
                                    <span>Actual Cost</span>
                                    <strong>
                                        {formatCurrency(workOrder.actualCost)}
                                    </strong>
                                </div>

                                <div className="wo-details-info">
                                    <span>Downtime Start</span>
                                    <strong>
                                        {formatDate(workOrder.downtimeStartAt)}
                                    </strong>
                                </div>

                                <div className="wo-details-info">
                                    <span>Downtime End</span>
                                    <strong>
                                        {formatDate(workOrder.downtimeEndAt)}
                                    </strong>
                                </div>

                                <div className="wo-details-info">
                                    <span>Recorded Downtime</span>
                                    <strong>
                                        {workOrder.downtimeHours != null
                                            ? `${workOrder.downtimeHours} hrs (${workOrder.downtimeMinutes || 0} min)`
                                            : "0 hrs"}
                                    </strong>
                                </div>
                            </section>
                        </div>

                        {/* DESCRIPTION */}
                        <section className="wo-details-card wo-details-description">
                            <h2>
                                <FileText size={18} />
                                Description
                            </h2>
                            <p>
                                {workOrder.description ||
                                    "No description provided for this work order."}
                            </p>
                        </section>

                        {/* RESOLUTION */}
                        <section className="wo-details-card wo-details-description">
                            <h2>
                                <ClipboardList size={18} />
                                Resolution Notes
                            </h2>
                            <p>
                                {workOrder.resolutionNotes ||
                                    "No resolution recorded yet."}
                            </p>
                        </section>

                        {/* MAINTENANCE REPORTS & ATTACHMENTS */}
                        <section className="wo-details-card wo-details-description">
                            <h2>
                                <FileText size={18} />
                                Maintenance Reports & Certificates
                            </h2>
                            <FileUploadField
                                category={
                                    workOrder.type === "CALIBRATION"
                                        ? "CALIBRATION_CERTIFICATE"
                                        : "MAINTENANCE_REPORT"
                                }
                                equipmentId={workOrder.equipmentId}
                                workOrderId={workOrder.id}
                                label={
                                    workOrder.type === "CALIBRATION"
                                        ? "Upload Calibration Certificate or Report (PDF, PNG, JPEG — max 10 MB)"
                                        : "Upload Maintenance Report (PDF, PNG, JPEG — max 10 MB)"
                                }
                                files={workOrderFiles}
                                canUpload={isManager || isAssignedTechnician}
                                canDelete={isManager || isAssignedTechnician}
                                onUploaded={() => fetchDetails()}
                                onDeleted={() => fetchDetails()}
                            />
                        </section>

                        {/* SERVICE LOG TIMELINE */}
                        <section className="wo-details-card wo-details-timeline">
                            <h2>
                                <Clock size={18} />
                                Activity Timeline
                            </h2>

                            {serviceLogs.length === 0 ? (
                                <div className="wo-details-empty-logs">
                                    No activity logs available yet.
                                </div>
                            ) : (
                                <div className="wo-log-list">
                                    {serviceLogs.map((log, index) => (
                                        <div
                                            className="wo-log-item"
                                            key={log.id ?? index}
                                        >
                                            <div className="wo-log-dot" />

                                            <div className="wo-log-content">
                                                <h3>
                                                    {log.action || "ACTIVITY"}
                                                    {log.previousStatus || log.newStatus
                                                        ? ` (${log.previousStatus || "NEW"} → ${log.newStatus || "—"})`
                                                        : ""}
                                                </h3>

                                                <p>
                                                    {log.notes ||
                                                        "Service activity recorded."}
                                                </p>

                                                <span>
                                                    By{" "}
                                                    {log.performedByName ||
                                                        "System"}{" "}
                                                    · {formatDate(log.createdAt)}
                                                </span>
                                            </div>
                                        </div>
                                    ))}
                                </div>
                            )}
                        </section>

                        <div className="wo-details-footer">
                            <span>Created: {formatDate(workOrder.createdAt)}</span>
                            <span>
                                Last updated: {formatDate(workOrder.updatedAt)}
                            </span>
                        </div>
                    </>
                ) : (
                    <div className="wo-details-error">Work order not found.</div>
                )}

                {/* IMPACT PREVIEW MODAL FOR START / EXTEND */}
                {previewModal && (
                    <div
                        className="wo-modal-overlay"
                        onClick={() =>
                            !startingWork && !extendingWork && setPreviewModal(null)
                        }
                    >
                        <div
                            className="wo-modal"
                            onClick={(e) => e.stopPropagation()}
                        >
                            <div className="wo-modal-header">
                                <div>
                                    <h2>
                                        {previewModal.mode === "start"
                                            ? "Confirm Maintenance Start"
                                            : "Confirm Maintenance Extension"}
                                    </h2>
                                    <p>
                                        Review overlapping bookings and waitlist
                                        impact before proceeding.
                                    </p>
                                </div>
                                <button
                                    type="button"
                                    className="wo-modal-close"
                                    onClick={() => setPreviewModal(null)}
                                    disabled={startingWork || extendingWork}
                                >
                                    <X size={20} />
                                </button>
                            </div>

                            <div className="wo-form">
                                <div className="wo-preview-summary">
                                    <div>
                                        <span>Expected End</span>
                                        <strong>
                                            {formatDate(previewModal.expectedEndAt)}
                                        </strong>
                                    </div>
                                    <div>
                                        <span>Bookings to Cancel</span>
                                        <strong>
                                            {previewModal.data?.affectedBookings
                                                ?.length || 0}
                                        </strong>
                                    </div>
                                    <div>
                                        <span>Waitlist Offers to Expire</span>
                                        <strong>
                                            {previewModal.data
                                                ?.affectedWaitlistOffersCount || 0}
                                        </strong>
                                    </div>
                                </div>

                                {previewModal.data?.hasActiveBookingConflict && (
                                    <div className="wo-workflow-error">
                                        <AlertTriangle
                                            size={16}
                                            style={{ verticalAlign: "middle", marginRight: 6 }}
                                        />
                                        Cannot proceed: {previewModal.data.activeBookingConflictCount}{" "}
                                        booking(s) are currently IN USE during this
                                        window.
                                    </div>
                                )}

                                <div>
                                    <h4 style={{ margin: "0 0 8px" }}>
                                        Overlapping Bookings to be Cancelled
                                    </h4>
                                    {previewModal.data?.affectedBookings?.length > 0 ? (
                                        <div className="wo-impact-list">
                                            {previewModal.data.affectedBookings.map(
                                                (b) => (
                                                    <div
                                                        key={b.bookingId}
                                                        className="wo-impact-item"
                                                    >
                                                        <strong>
                                                            Booking #{b.bookingId} —{" "}
                                                            {b.userName} ({b.currentStatus})
                                                        </strong>
                                                        <span>
                                                            {formatDate(b.startTime)} →{" "}
                                                            {formatDate(b.endTime)}
                                                        </span>
                                                        <small>
                                                            Reason: {b.cancellationReason}
                                                        </small>
                                                    </div>
                                                )
                                            )}
                                        </div>
                                    ) : (
                                        <p style={{ margin: 0, color: "#64748b", fontSize: 13 }}>
                                            No pending or approved bookings overlap this period.
                                        </p>
                                    )}
                                </div>

                                <div>
                                    <h4 style={{ margin: "0 0 8px" }}>
                                        Waitlist Offers to Expire
                                    </h4>
                                    {previewModal.data?.affectedWaitlistOffers
                                        ?.length > 0 ? (
                                        <div className="wo-impact-list">
                                            {previewModal.data.affectedWaitlistOffers.map(
                                                (w) => (
                                                    <div
                                                        key={w.id}
                                                        className="wo-impact-item"
                                                    >
                                                        <strong>
                                                            Offer #{w.id} — {w.userName}
                                                        </strong>
                                                        <span>
                                                            {formatDate(
                                                                w.offeredStartTime
                                                            )}{" "}
                                                            →{" "}
                                                            {formatDate(w.offeredEndTime)}
                                                        </span>
                                                    </div>
                                                )
                                            )}
                                        </div>
                                    ) : (
                                        <p style={{ margin: 0, color: "#64748b", fontSize: 13 }}>
                                            No active waitlist offers overlap this period.
                                        </p>
                                    )}
                                </div>

                                <div className="wo-form-actions">
                                    <button
                                        type="button"
                                        className="wo-cancel-btn"
                                        onClick={() => setPreviewModal(null)}
                                        disabled={startingWork || extendingWork}
                                    >
                                        Back
                                    </button>
                                    <button
                                        type="button"
                                        className="wo-submit-btn"
                                        onClick={confirmPreviewAction}
                                        disabled={
                                            startingWork ||
                                            extendingWork ||
                                            previewModal.data
                                                ?.hasActiveBookingConflict
                                        }
                                    >
                                        {startingWork || extendingWork
                                            ? "Processing..."
                                            : previewModal.mode === "start"
                                            ? "Confirm Start Maintenance"
                                            : "Confirm Extension"}
                                    </button>
                                </div>
                            </div>
                        </div>
                    </div>
                )}

                {/* CANCEL WORK ORDER MODAL */}
                {showCancelModal && (
                    <div
                        className="wo-modal-overlay"
                        onClick={() => !cancellingWork && setShowCancelModal(false)}
                    >
                        <div
                            className="wo-modal"
                            onClick={(e) => e.stopPropagation()}
                        >
                            <div className="wo-modal-header">
                                <div>
                                    <h2>Cancel Work Order</h2>
                                    <p>
                                        {workOrder?.workOrderNumber} —{" "}
                                        {workOrder?.equipmentName}
                                    </p>
                                </div>
                                <button
                                    type="button"
                                    className="wo-modal-close"
                                    onClick={() => setShowCancelModal(false)}
                                    disabled={cancellingWork}
                                >
                                    <X size={20} />
                                </button>
                            </div>

                            <form className="wo-form" onSubmit={handleCancelWorkOrder}>
                                <label>
                                    Cancellation Notes
                                    <textarea
                                        value={cancelNotes}
                                        onChange={(e) =>
                                            setCancelNotes(e.target.value)
                                        }
                                        placeholder="Enter reason for cancelling this work order..."
                                        rows={4}
                                        maxLength={2000}
                                    />
                                </label>

                                {cancelError && (
                                    <div className="wo-form-error">{cancelError}</div>
                                )}

                                <div className="wo-form-actions">
                                    <button
                                        type="button"
                                        className="wo-cancel-btn"
                                        onClick={() => setShowCancelModal(false)}
                                        disabled={cancellingWork}
                                    >
                                        Keep Work Order
                                    </button>
                                    <button
                                        type="submit"
                                        className="wo-cancel-order-btn"
                                        disabled={cancellingWork}
                                    >
                                        {cancellingWork
                                            ? "Cancelling..."
                                            : "Confirm Cancel"}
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

export default WorkOrderDetails;
