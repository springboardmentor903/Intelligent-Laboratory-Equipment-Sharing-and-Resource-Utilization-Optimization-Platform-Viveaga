import { useState, useEffect, useCallback } from "react";
import { useNavigate } from "react-router-dom";
import {
    Wrench,
    Plus,
    ClipboardList,
    AlertTriangle,
    Clock,
    CheckCircle2,
    X,
    RefreshCw,
    Check,
    Ban,
    Search,
    ChevronLeft,
    ChevronRight,
    ExternalLink,
} from "lucide-react";
import api from "../api";
import DashboardLayout from "../dashboards/DashboardLayout";
import "./MaintenanceRequests.css";

const PRIORITY_OPTIONS = ["LOW", "MEDIUM", "HIGH", "CRITICAL"];

export default function MaintenanceRequests() {
    const navigate = useNavigate();
    const role = (sessionStorage.getItem("userRole") || "").toUpperCase();
    const isManager = role === "LAB_MANAGER";
    const isInstitutionAdmin = role === "INSTITUTION_ADMINISTRATOR";
    const isQueueViewer = isManager || isInstitutionAdmin;
    const canCreateRequest = [
        "RESEARCHER_STUDENT",
        "DEPARTMENT_HEAD",
        "LAB_TECHNICIAN",
    ].includes(role);
    const canOpenWorkOrder = [
        "LAB_MANAGER",
        "INSTITUTION_ADMINISTRATOR",
        "LAB_TECHNICIAN",
    ].includes(role);

    const [showForm, setShowForm] = useState(false);
    const [submitMessage, setSubmitMessage] = useState("");
    const [feedbackBanner, setFeedbackBanner] = useState("");
    const [errorMessage, setErrorMessage] = useState("");
    const [loading, setLoading] = useState(false);
    const [requests, setRequests] = useState([]);
    const [equipmentOptions, setEquipmentOptions] = useState([]);

    // Filters, sorting, pagination
    const [statusFilter, setStatusFilter] = useState("");
    const [priorityFilter, setPriorityFilter] = useState("");
    const [equipmentFilter, setEquipmentFilter] = useState("");
    const [searchFilter, setSearchFilter] = useState("");
    const [sortBy, setSortBy] = useState("createdAt");
    const [sortDir, setSortDir] = useState("desc");
    const [page, setPage] = useState(0);
    const [size, setSize] = useState(10);
    const [totalPages, setTotalPages] = useState(0);
    const [totalElements, setTotalElements] = useState(0);

    // Review dialog state
    const [reviewTarget, setReviewTarget] = useState(null); // { request, action: 'approve' | 'reject' }
    const [reviewRemarks, setReviewRemarks] = useState("");
    const [reviewError, setReviewError] = useState("");
    const [reviewSubmitting, setReviewSubmitting] = useState(false);

    const [formData, setFormData] = useState({
        equipmentId: "",
        title: "",
        description: "",
        priority: "MEDIUM",
    });

    // Load equipment options for dropdowns
    useEffect(() => {
        let active = true;
        api.get("/equipment", { params: { page: 0, size: 100 } })
            .then((res) => {
                if (!active) return;
                const data = res.data;
                const items = Array.isArray(data)
                    ? data
                    : data?.content || [];
                setEquipmentOptions(items);
            })
            .catch(() => {
                // Non-fatal for list view
            });
        return () => {
            active = false;
        };
    }, []);

    // Load maintenance requests
    const loadRequests = useCallback(async () => {
        setLoading(true);
        setErrorMessage("");

        try {
            const params = {
                page,
                size,
                sortBy,
                sortDir,
            };
            if (statusFilter) params.status = statusFilter;
            if (priorityFilter) params.priority = priorityFilter;
            if (equipmentFilter) params.equipmentId = Number(equipmentFilter);
            if (searchFilter.trim()) params.search = searchFilter.trim();

            const endpoint = isQueueViewer
                ? "/maintenance/requests/manager"
                : "/maintenance/requests/my/paged";

            const response = await api.get(endpoint, { params });
            const data = response.data;

            if (Array.isArray(data)) {
                setRequests(data);
                setTotalPages(1);
                setTotalElements(data.length);
            } else {
                setRequests(data?.content || []);
                setTotalPages(data?.totalPages ?? 0);
                setTotalElements(data?.totalElements ?? 0);
            }
        } catch (error) {
            console.error("Failed to load maintenance requests:", error);
            setErrorMessage(
                error.response?.data?.message ||
                error.response?.data?.error ||
                "Failed to load maintenance requests. Please try again."
            );
        } finally {
            setLoading(false);
        }
    }, [
        isQueueViewer,
        page,
        size,
        sortBy,
        sortDir,
        statusFilter,
        priorityFilter,
        equipmentFilter,
        searchFilter,
    ]);

    useEffect(() => {
        let active = true;
        Promise.resolve().then(async () => {
            if (!active) return;
            await loadRequests();
        });
        return () => {
            active = false;
        };
    }, [loadRequests]);

    const handleChange = (e) => {
        const { name, value } = e.target;
        setFormData((previous) => ({
            ...previous,
            [name]: value,
        }));
    };

    // Submit request
    const handleSubmit = async (e) => {
        e.preventDefault();
        setSubmitMessage("");
        setErrorMessage("");
        setFeedbackBanner("");

        try {
            setLoading(true);
            const payload = {
                equipmentId: Number(formData.equipmentId),
                title: formData.title.trim(),
                description: formData.description.trim(),
                priority: formData.priority,
            };

            await api.post("/maintenance/requests", payload);

            setFeedbackBanner("Maintenance request submitted successfully.");
            setFormData({
                equipmentId: "",
                title: "",
                description: "",
                priority: "MEDIUM",
            });
            setPage(0);
            setShowForm(false);
            await loadRequests();
        } catch (error) {
            console.error("Failed to submit request:", error);
            setSubmitMessage(
                error.response?.data?.message ||
                error.response?.data?.error ||
                "Failed to submit request. Please check the equipment selection and try again."
            );
        } finally {
            setLoading(false);
        }
    };

    const closeForm = () => {
        setShowForm(false);
        setSubmitMessage("");
        setFormData({
            equipmentId: "",
            title: "",
            description: "",
            priority: "MEDIUM",
        });
    };

    const openReviewDialog = (request, action) => {
        setReviewTarget({ request, action });
        setReviewRemarks("");
        setReviewError("");
    };

    const closeReviewDialog = () => {
        if (reviewSubmitting) return;
        setReviewTarget(null);
        setReviewRemarks("");
        setReviewError("");
    };

    const submitReview = async (e) => {
        e.preventDefault();
        if (!reviewTarget) return;

        const { request, action } = reviewTarget;
        const trimmed = reviewRemarks.trim();

        if (action === "reject" && !trimmed) {
            setReviewError("Rejection remarks are required.");
            return;
        }

        setReviewSubmitting(true);
        setReviewError("");
        setErrorMessage("");
        setFeedbackBanner("");

        try {
            const response = await api.patch(
                `/maintenance/requests/${request.id}/${action}`,
                { remarks: trimmed || null }
            );

            const updated = response.data;
            setFeedbackBanner(
                action === "approve"
                    ? `Request #${request.id} approved${updated?.workOrderNumber ? ` and work order ${updated.workOrderNumber} created.` : "."}`
                    : `Request #${request.id} rejected.`
            );
            setReviewTarget(null);
            setReviewRemarks("");
            await loadRequests();
        } catch (error) {
            setReviewError(
                error.response?.data?.message ||
                error.response?.data?.error ||
                `Failed to ${action} maintenance request.`
            );
        } finally {
            setReviewSubmitting(false);
        }
    };

    // Summary counts for current page/loaded view
    const pendingCount = requests.filter((request) =>
        ["PENDING", "SUBMITTED"].includes(request.status?.toUpperCase())
    ).length;

    const inProgressCount = requests.filter((request) => {
        const requestStatus = request.status?.toUpperCase();
        const workOrderStatus = request.workOrderStatus?.toUpperCase();
        if (workOrderStatus === "COMPLETED" || workOrderStatus === "CANCELLED") {
            return false;
        }
        return (
            ["APPROVED"].includes(requestStatus) ||
            ["OPEN", "ASSIGNED", "IN_PROGRESS"].includes(workOrderStatus)
        );
    }).length;

    const resolvedCount = requests.filter(
        (request) =>
            request.workOrderStatus?.toUpperCase() === "COMPLETED" ||
            ["RESOLVED", "COMPLETED", "CLOSED"].includes(
                request.status?.toUpperCase()
            )
    ).length;

    const getStatusColor = (status) => {
        switch (status?.toUpperCase()) {
            case "PENDING":
            case "SUBMITTED":
                return "#f59e0b";
            case "APPROVED":
            case "ASSIGNED":
            case "IN_PROGRESS":
            case "OPEN":
                return "#6366f1";
            case "RESOLVED":
            case "COMPLETED":
            case "CLOSED":
            case "AVAILABLE":
                return "#16a34a";
            case "REJECTED":
            case "CANCELLED":
                return "#dc2626";
            case "UNDER_MAINTENANCE":
                return "#ea580c";
            default:
                return "#64748b";
        }
    };

    const formatDate = (date) => {
        if (!date) return "—";
        return new Date(date).toLocaleString("en-IN", {
            dateStyle: "medium",
            timeStyle: "short",
        });
    };

    const getPriorityColor = (priority) => {
        switch (priority?.toUpperCase()) {
            case "CRITICAL":
            case "URGENT":
                return "#dc2626";
            case "HIGH":
                return "#ea580c";
            case "MEDIUM":
                return "#ca8a04";
            case "LOW":
                return "#16a34a";
            default:
                return "#64748b";
        }
    };

    const resetFilters = () => {
        setStatusFilter("");
        setPriorityFilter("");
        setEquipmentFilter("");
        setSearchFilter("");
        setSortBy("createdAt");
        setSortDir("desc");
        setPage(0);
    };

    const renderWorkOrderDetails = (request) => {
        if (!request.workOrderId) return null;

        const workOrderStatus = request.workOrderStatus;
        const equipmentStatus = request.equipmentStatus;
        const isCompleted = workOrderStatus?.toUpperCase() === "COMPLETED";

        return (
            <div className="maintenance-wo-box">
                <div className="maintenance-wo-box-header">
                    <strong>
                        <Wrench size={15} style={{ display: "inline", marginRight: "6px" }} />
                        Linked Work Order
                    </strong>

                    <div style={{ display: "flex", alignItems: "center", gap: 8, flexWrap: "wrap" }}>
                        {workOrderStatus && (
                            <span
                                style={{
                                    padding: "5px 10px",
                                    borderRadius: "20px",
                                    fontSize: "12px",
                                    fontWeight: 700,
                                    color: getStatusColor(workOrderStatus),
                                    background: `${getStatusColor(workOrderStatus)}15`,
                                }}
                            >
                                {workOrderStatus.replaceAll("_", " ")}
                            </span>
                        )}

                        {canOpenWorkOrder && (
                            <button
                                type="button"
                                className="maintenance-link-btn"
                                onClick={() => navigate(`/work-orders/${request.workOrderId}`)}
                            >
                                View Work Order
                                <ExternalLink size={13} />
                            </button>
                        )}
                    </div>
                </div>

                <div className="maintenance-wo-meta">
                    <span>
                        <strong>Work Order Number:</strong>{" "}
                        {request.workOrderNumber || `#${request.workOrderId}`}
                    </span>

                    {equipmentStatus && (
                        <span>
                            <strong>Equipment Status:</strong>{" "}
                            <span
                                style={{
                                    color: getStatusColor(equipmentStatus),
                                    fontWeight: 600,
                                }}
                            >
                                {equipmentStatus.replaceAll("_", " ")}
                            </span>
                        </span>
                    )}
                </div>

                {request.resolutionNotes && (
                    <div className="maintenance-wo-resolution">
                        <strong style={{ fontSize: "13px" }}>
                            <CheckCircle2
                                size={15}
                                style={{
                                    display: "inline",
                                    marginRight: "6px",
                                    color: "#16a34a",
                                }}
                            />
                            Technician Resolution
                        </strong>
                        <p>{request.resolutionNotes}</p>
                    </div>
                )}

                {isCompleted && request.workOrderCompletedAt && (
                    <div className="maintenance-wo-completed">
                        <CheckCircle2 size={15} style={{ display: "inline", marginRight: "6px" }} />
                        Completed on: {formatDate(request.workOrderCompletedAt)}
                    </div>
                )}
            </div>
        );
    };

    const renderRequest = (request) => (
        <div key={request.id} className="maintenance-request-card">
            <div className="maintenance-request-card-top">
                <div>
                    <h3 style={{ margin: "0 0 8px" }}>{request.title}</h3>
                    <p style={{ margin: 0, fontSize: "13px", opacity: 0.78 }}>
                        Request #{request.id} · Equipment:{" "}
                        {request.equipmentName || `ID ${request.equipmentId}`}
                    </p>
                </div>

                <span
                    style={{
                        padding: "5px 11px",
                        borderRadius: "20px",
                        fontSize: "12px",
                        fontWeight: 700,
                        color: getStatusColor(request.status),
                        background: `${getStatusColor(request.status)}15`,
                    }}
                >
                    {request.status?.replaceAll("_", " ") || "UNKNOWN"}
                </span>
            </div>

            <p style={{ margin: "14px 0", lineHeight: 1.6 }}>{request.description}</p>

            <div className="maintenance-request-meta">
                <span>
                    <strong>Priority:</strong>{" "}
                    <span style={{ color: getPriorityColor(request.priority), fontWeight: 700 }}>
                        {request.priority}
                    </span>
                </span>

                <span>
                    <strong>Reported:</strong> {formatDate(request.createdAt)}
                </span>

                {isQueueViewer && (
                    <span>
                        <strong>Requester:</strong>{" "}
                        {request.requesterName || `User ${request.requesterId}`}
                    </span>
                )}

                {request.reviewedByName && (
                    <span>
                        <strong>Reviewed By:</strong> {request.reviewedByName} (
                        {formatDate(request.reviewedAt)})
                    </span>
                )}
            </div>

            {request.managerRemarks && (
                <div className="maintenance-remarks-box">
                    <strong>Manager Remarks:</strong> {request.managerRemarks}
                </div>
            )}

            {renderWorkOrderDetails(request)}

            {isManager &&
                ["PENDING", "SUBMITTED"].includes(request.status?.toUpperCase()) && (
                    <div className="maintenance-card-actions">
                        <button
                            type="button"
                            className="maintenance-submit-button"
                            onClick={() => openReviewDialog(request, "approve")}
                            disabled={loading}
                        >
                            <Check size={16} /> Approve
                        </button>

                        <button
                            type="button"
                            className="maintenance-reject-button"
                            onClick={() => openReviewDialog(request, "reject")}
                            disabled={loading}
                        >
                            <Ban size={16} /> Reject
                        </button>
                    </div>
                )}
        </div>
    );

    return (
        <DashboardLayout title="Maintenance Requests">
            <div className="maintenance-requests-page">
                {/* PAGE HEADER */}
                <div className="maintenance-page-header">
                    <div>
                        <h2>
                            {isQueueViewer
                                ? "Maintenance Request Queue"
                                : "My Maintenance Requests"}
                        </h2>
                        <p>
                            {isManager
                                ? "Review equipment problems reported across your institution and generate corrective work orders."
                                : isInstitutionAdmin
                                ? "Monitor maintenance requests across your institution."
                                : "Report equipment issues and track your maintenance requests."}
                        </p>
                    </div>

                    {canCreateRequest && (
                        <button
                            className="maintenance-create-button"
                            type="button"
                            onClick={() => {
                                setSubmitMessage("");
                                setErrorMessage("");
                                setShowForm(true);
                            }}
                        >
                            <Plus size={18} />
                            Report a Problem
                        </button>
                    )}
                </div>

                {feedbackBanner && (
                    <div className="maintenance-success-banner" role="status">
                        <CheckCircle2 size={18} />
                        <span>{feedbackBanner}</span>
                    </div>
                )}

                {errorMessage && (
                    <div className="maintenance-api-notice" role="alert">
                        {errorMessage}
                    </div>
                )}

                {/* SUMMARY CARDS */}
                <div className="maintenance-summary-grid">
                    <div className="maintenance-summary-card">
                        <div className="maintenance-summary-icon blue">
                            <ClipboardList size={21} />
                        </div>
                        <div>
                            <span>{isQueueViewer ? "Total Matching Requests" : "Total Requests"}</span>
                            <h3>{totalElements}</h3>
                        </div>
                    </div>

                    <div className="maintenance-summary-card">
                        <div className="maintenance-summary-icon orange">
                            <Clock size={21} />
                        </div>
                        <div>
                            <span>Pending (Page)</span>
                            <h3>{pendingCount}</h3>
                        </div>
                    </div>

                    <div className="maintenance-summary-card">
                        <div className="maintenance-summary-icon purple">
                            <Wrench size={21} />
                        </div>
                        <div>
                            <span>Active Work Order (Page)</span>
                            <h3>{inProgressCount}</h3>
                        </div>
                    </div>

                    <div className="maintenance-summary-card">
                        <div className="maintenance-summary-icon green">
                            <CheckCircle2 size={21} />
                        </div>
                        <div>
                            <span>Resolved (Page)</span>
                            <h3>{resolvedCount}</h3>
                        </div>
                    </div>
                </div>

                {/* FILTERS */}
                <div className="maintenance-filters-bar">
                    <div className="maintenance-search-box">
                        <Search size={16} />
                        <input
                            type="text"
                            placeholder="Search title, description, or equipment..."
                            value={searchFilter}
                            onChange={(e) => {
                                setSearchFilter(e.target.value);
                                setPage(0);
                            }}
                        />
                    </div>

                    <select
                        value={statusFilter}
                        onChange={(e) => {
                            setStatusFilter(e.target.value);
                            setPage(0);
                        }}
                    >
                        <option value="">All Statuses</option>
                        <option value="PENDING">Pending</option>
                        <option value="APPROVED">Approved</option>
                        <option value="REJECTED">Rejected</option>
                    </select>

                    <select
                        value={priorityFilter}
                        onChange={(e) => {
                            setPriorityFilter(e.target.value);
                            setPage(0);
                        }}
                    >
                        <option value="">All Priorities</option>
                        {PRIORITY_OPTIONS.map((p) => (
                            <option key={p} value={p}>
                                {p}
                            </option>
                        ))}
                    </select>

                    <select
                        value={equipmentFilter}
                        onChange={(e) => {
                            setEquipmentFilter(e.target.value);
                            setPage(0);
                        }}
                    >
                        <option value="">All Equipment</option>
                        {equipmentOptions.map((eq) => (
                            <option key={eq.id} value={String(eq.id)}>
                                {eq.name} ({eq.assetTag})
                            </option>
                        ))}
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
                        <option value="createdAt:desc">Newest First</option>
                        <option value="createdAt:asc">Oldest First</option>
                        <option value="priority:desc">Priority (High-Low)</option>
                        <option value="status:asc">Status (A-Z)</option>
                    </select>

                    <button
                        type="button"
                        className="maintenance-cancel-button"
                        onClick={resetFilters}
                    >
                        Reset
                    </button>
                </div>

                {/* REQUEST LIST */}
                <div className="maintenance-list-panel">
                    <div className="maintenance-list-header">
                        <div>
                            <h3>
                                {isQueueViewer
                                    ? "Institution Maintenance Queue"
                                    : "My Maintenance Requests"}
                            </h3>
                            <p>
                                Showing {requests.length} of {totalElements} request(s)
                            </p>
                        </div>

                        <button
                            type="button"
                            className="maintenance-cancel-button"
                            onClick={loadRequests}
                            disabled={loading}
                        >
                            <RefreshCw size={16} />
                            Refresh
                        </button>
                    </div>

                    {loading && requests.length === 0 ? (
                        <div className="maintenance-empty-state">
                            <RefreshCw size={28} />
                            <h3>Loading maintenance requests...</h3>
                        </div>
                    ) : requests.length > 0 ? (
                        <div style={{ padding: "16px" }}>
                            {requests.map(renderRequest)}
                        </div>
                    ) : (
                        <div className="maintenance-empty-state">
                            <div className="maintenance-empty-icon">
                                {isQueueViewer ? (
                                    <ClipboardList size={30} />
                                ) : (
                                    <Wrench size={30} />
                                )}
                            </div>
                            <h3>No maintenance requests found</h3>
                            <p>
                                {isQueueViewer
                                    ? "No requests match the current filters."
                                    : "Your maintenance request history will appear here once you report a problem."}
                            </p>
                            {canCreateRequest && (
                                <button
                                    className="maintenance-create-button secondary"
                                    type="button"
                                    onClick={() => setShowForm(true)}
                                >
                                    <Plus size={17} />
                                    Report a Problem
                                </button>
                            )}
                        </div>
                    )}

                    {/* PAGINATION */}
                    {totalPages > 1 && (
                        <div className="maintenance-pagination">
                            <button
                                type="button"
                                className="maintenance-cancel-button"
                                disabled={page === 0 || loading}
                                onClick={() => setPage((p) => Math.max(0, p - 1))}
                            >
                                <ChevronLeft size={16} /> Previous
                            </button>
                            <span>
                                Page {page + 1} of {totalPages}
                            </span>
                            <button
                                type="button"
                                className="maintenance-cancel-button"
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
                                <option value={50}>50 / page</option>
                            </select>
                        </div>
                    )}
                </div>

                {/* REPORT PROBLEM MODAL */}
                {canCreateRequest && showForm && (
                    <div className="maintenance-modal-overlay" onClick={closeForm}>
                        <div
                            className="maintenance-modal"
                            onClick={(e) => e.stopPropagation()}
                        >
                            <div className="maintenance-modal-header">
                                <div>
                                    <h3>Report a Problem</h3>
                                    <p>Provide details about the equipment issue.</p>
                                </div>
                                <button
                                    className="maintenance-close-button"
                                    type="button"
                                    onClick={closeForm}
                                >
                                    <X size={20} />
                                </button>
                            </div>

                            <form onSubmit={handleSubmit}>
                                <div className="maintenance-form-group">
                                    <label>Equipment *</label>
                                    <select
                                        name="equipmentId"
                                        value={formData.equipmentId}
                                        onChange={handleChange}
                                        required
                                    >
                                        <option value="">-- Select equipment --</option>
                                        {equipmentOptions.map((eq) => (
                                            <option key={eq.id} value={String(eq.id)}>
                                                {eq.name} — {eq.assetTag}
                                            </option>
                                        ))}
                                    </select>
                                </div>

                                <div className="maintenance-form-group">
                                    <label>Problem Title *</label>
                                    <input
                                        type="text"
                                        name="title"
                                        placeholder="Briefly describe the problem"
                                        value={formData.title}
                                        onChange={handleChange}
                                        maxLength={150}
                                        required
                                    />
                                </div>

                                <div className="maintenance-form-group">
                                    <label>Priority *</label>
                                    <select
                                        name="priority"
                                        value={formData.priority}
                                        onChange={handleChange}
                                        required
                                    >
                                        <option value="LOW">Low</option>
                                        <option value="MEDIUM">Medium</option>
                                        <option value="HIGH">High</option>
                                        <option value="CRITICAL">Critical</option>
                                    </select>
                                </div>

                                <div className="maintenance-form-group">
                                    <label>Problem Description *</label>
                                    <textarea
                                        name="description"
                                        placeholder="Explain the issue, when it started, and any details that may help the maintenance team..."
                                        value={formData.description}
                                        onChange={handleChange}
                                        rows={5}
                                        maxLength={2000}
                                        required
                                    />
                                </div>

                                <div className="maintenance-form-note">
                                    <AlertTriangle size={17} />
                                    <span>
                                        For safety-critical equipment issues, stop using the
                                        equipment and notify your lab manager.
                                    </span>
                                </div>

                                {submitMessage && (
                                    <div className="maintenance-api-notice">
                                        {submitMessage}
                                    </div>
                                )}

                                <div className="maintenance-form-actions">
                                    <button
                                        type="button"
                                        className="maintenance-cancel-button"
                                        onClick={closeForm}
                                        disabled={loading}
                                    >
                                        Cancel
                                    </button>
                                    <button
                                        type="submit"
                                        className="maintenance-submit-button"
                                        disabled={loading}
                                    >
                                        {loading ? "Submitting..." : "Submit Request"}
                                    </button>
                                </div>
                            </form>
                        </div>
                    </div>
                )}

                {/* LAB MANAGER APPROVE / REJECT DIALOG */}
                {isManager && reviewTarget && (
                    <div
                        className="maintenance-modal-overlay"
                        onClick={closeReviewDialog}
                    >
                        <div
                            className="maintenance-modal"
                            onClick={(e) => e.stopPropagation()}
                        >
                            <div className="maintenance-modal-header">
                                <div>
                                    <h3>
                                        {reviewTarget.action === "approve"
                                            ? "Approve Maintenance Request"
                                            : "Reject Maintenance Request"}
                                    </h3>
                                    <p>
                                        Request #{reviewTarget.request.id} ·{" "}
                                        {reviewTarget.request.equipmentName}
                                    </p>
                                </div>
                                <button
                                    className="maintenance-close-button"
                                    type="button"
                                    onClick={closeReviewDialog}
                                    disabled={reviewSubmitting}
                                >
                                    <X size={20} />
                                </button>
                            </div>

                            <form onSubmit={submitReview}>
                                <div className="maintenance-remarks-box" style={{ marginBottom: 16 }}>
                                    <strong>{reviewTarget.request.title}</strong>
                                    <p style={{ margin: "6px 0 0", opacity: 0.85 }}>
                                        {reviewTarget.request.description}
                                    </p>
                                </div>

                                {reviewTarget.action === "approve" && (
                                    <div className="maintenance-form-note">
                                        <Wrench size={17} />
                                        <span>
                                            Approving this request will automatically create a
                                            CORRECTIVE Work Order for this equipment.
                                        </span>
                                    </div>
                                )}

                                <div className="maintenance-form-group">
                                    <label>
                                        {reviewTarget.action === "reject"
                                            ? "Rejection Remarks (Required) *"
                                            : "Approval Remarks (Optional)"}
                                    </label>
                                    <textarea
                                        value={reviewRemarks}
                                        onChange={(e) => {
                                            setReviewRemarks(e.target.value);
                                            setReviewError("");
                                        }}
                                        placeholder={
                                            reviewTarget.action === "reject"
                                                ? "Provide a clear reason for rejecting this request..."
                                                : "Optional remarks or instructions for the technician..."
                                        }
                                        rows={4}
                                        maxLength={1000}
                                        required={reviewTarget.action === "reject"}
                                    />
                                </div>

                                {reviewError && (
                                    <div className="maintenance-api-notice">
                                        {reviewError}
                                    </div>
                                )}

                                <div className="maintenance-form-actions">
                                    <button
                                        type="button"
                                        className="maintenance-cancel-button"
                                        onClick={closeReviewDialog}
                                        disabled={reviewSubmitting}
                                    >
                                        Cancel
                                    </button>
                                    <button
                                        type="submit"
                                        className={
                                            reviewTarget.action === "approve"
                                                ? "maintenance-submit-button"
                                                : "maintenance-reject-button"
                                        }
                                        disabled={reviewSubmitting}
                                    >
                                        {reviewSubmitting
                                            ? "Saving..."
                                            : reviewTarget.action === "approve"
                                            ? "Confirm Approve"
                                            : "Confirm Reject"}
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
