import { useCallback, useEffect, useState } from "react";
import { useNavigate, useSearchParams } from "react-router-dom";
import {
    Search,
    RefreshCw,
    ClipboardList,
    Plus,
    X,
    ChevronLeft,
    ChevronRight,
    UserCheck,
} from "lucide-react";
import api from "../api";
import DashboardLayout from "../dashboards/DashboardLayout";
import "./WorkOrders.css";

const formatDate = (value) => {
    if (!value) return "Not scheduled";

    return new Date(value).toLocaleString("en-IN", {
        dateStyle: "medium",
        ...(typeof value === "string" && value.includes("T")
            ? { timeStyle: "short" }
            : {}),
    });
};

const formatStatus = (value) =>
    (value || "UNKNOWN")
        .replaceAll("_", " ")
        .toLowerCase()
        .replace(/\b\w/g, (letter) => letter.toUpperCase());

const formatCurrency = (value) => {
    if (value == null) return "₹0.00";

    return Number(value).toLocaleString("en-IN", {
        style: "currency",
        currency: "INR",
    });
};

const getErrorMessage = (err) =>
    err.response?.data?.message ||
    err.response?.data?.error ||
    (typeof err.response?.data === "string"
        ? err.response.data
        : "Something went wrong. Please try again.");

const initialForm = {
    equipmentId: "",
    type: "CORRECTIVE",
    priority: "MEDIUM",
    title: "",
    description: "",
    scheduledDate: "",
    expectedStartAt: "",
    expectedEndAt: "",
};

const WORK_ORDER_STATUSES = [
    "OPEN",
    "ASSIGNED",
    "IN_PROGRESS",
    "COMPLETED",
    "CANCELLED",
];

const WORK_ORDER_TYPES = ["CORRECTIVE", "PREVENTIVE", "CALIBRATION"];
const PRIORITIES = ["LOW", "MEDIUM", "HIGH", "CRITICAL"];

export default function WorkOrders() {
    const navigate = useNavigate();
    const [searchParams] = useSearchParams();

    const role = (sessionStorage.getItem("userRole") || "").toUpperCase();
    const isManager = role === "LAB_MANAGER";
    const isTechnician = role === "LAB_TECHNICIAN";
    const canFilterTechnician =
        role === "LAB_MANAGER" || role === "INSTITUTION_ADMINISTRATOR";

    const [workOrders, setWorkOrders] = useState([]);
    const [equipmentList, setEquipmentList] = useState([]);
    const [technicians, setTechnicians] = useState([]);

    const [loading, setLoading] = useState(true);
    const [equipmentLoading, setEquipmentLoading] = useState(false);
    const [saving, setSaving] = useState(false);

    const [error, setError] = useState("");
    const [formError, setFormError] = useState("");

    // Filters, sorting, pagination
    const [search, setSearch] = useState("");
    const [statusFilter, setStatusFilter] = useState("");
    const [typeFilter, setTypeFilter] = useState("");
    const [priorityFilter, setPriorityFilter] = useState("");
    const [equipmentFilter, setEquipmentFilter] = useState(
        searchParams.get("equipmentId") || ""
    );
    const [technicianFilter, setTechnicianFilter] = useState("");
    const [fromDate, setFromDate] = useState("");
    const [toDate, setToDate] = useState("");
    const [assignedToMe, setAssignedToMe] = useState(isTechnician);
    const [sortBy, setSortBy] = useState("createdAt");
    const [sortDir, setSortDir] = useState("desc");
    const [page, setPage] = useState(0);
    const [size, setSize] = useState(10);
    const [totalPages, setTotalPages] = useState(0);
    const [totalElements, setTotalElements] = useState(0);

    const [showCreateModal, setShowCreateModal] = useState(false);
    const [form, setForm] = useState(initialForm);

    // Load equipment & technicians for filters
    const fetchEquipment = useCallback(async () => {
        setEquipmentLoading(true);
        try {
            const response = await api.get("/equipment", {
                params: { page: 0, size: 100 },
            });
            const data = response.data;
            const equipmentData = Array.isArray(data)
                ? data
                : data?.content || [];
            setEquipmentList(equipmentData);
        } catch (err) {
            setFormError(getErrorMessage(err));
        } finally {
            setEquipmentLoading(false);
        }
    }, []);

    useEffect(() => {
        let active = true;
        Promise.resolve().then(async () => {
            if (!active) return;
            await fetchEquipment();
        });
        if (canFilterTechnician) {
            api.get("/maintenance/technicians")
                .then((res) => {
                    if (!active) return;
                    setTechnicians(Array.isArray(res.data) ? res.data : []);
                })
                .catch(() => {});
        }
        return () => {
            active = false;
        };
    }, [fetchEquipment, canFilterTechnician]);

    // Fetch work orders
    const fetchWorkOrders = useCallback(async () => {
        setLoading(true);
        setError("");

        try {
            const params = {
                page,
                size,
                sortBy,
                sortDir,
                assignedToMe: isTechnician ? true : assignedToMe,
            };
            if (search.trim()) params.search = search.trim();
            if (statusFilter) params.status = statusFilter;
            if (typeFilter) params.type = typeFilter;
            if (priorityFilter) params.priority = priorityFilter;
            if (equipmentFilter) params.equipmentId = Number(equipmentFilter);
            if (technicianFilter && canFilterTechnician) {
                params.technicianId = Number(technicianFilter);
            }
            if (fromDate) params.fromDate = fromDate;
            if (toDate) params.toDate = toDate;

            const response = await api.get("/maintenance/work-orders", { params });
            const data = response.data;

            if (Array.isArray(data)) {
                setWorkOrders(data);
                setTotalPages(1);
                setTotalElements(data.length);
            } else {
                setWorkOrders(data?.content || []);
                setTotalPages(data?.totalPages ?? 0);
                setTotalElements(data?.totalElements ?? 0);
            }
        } catch (err) {
            setError(getErrorMessage(err));
        } finally {
            setLoading(false);
        }
    }, [
        page,
        size,
        sortBy,
        sortDir,
        isTechnician,
        assignedToMe,
        search,
        statusFilter,
        typeFilter,
        priorityFilter,
        equipmentFilter,
        technicianFilter,
        canFilterTechnician,
        fromDate,
        toDate,
    ]);

    useEffect(() => {
        let active = true;
        Promise.resolve().then(async () => {
            if (!active) return;
            await fetchWorkOrders();
        });
        return () => {
            active = false;
        };
    }, [fetchWorkOrders]);

    const handleOpenWorkOrder = (recordId) => {
        navigate(`/work-orders/${recordId}`);
    };

    const openCreateModal = () => {
        setForm(initialForm);
        setFormError("");
        setShowCreateModal(true);
        if (equipmentList.length === 0) {
            fetchEquipment();
        }
    };

    const handleFormChange = (e) => {
        const { name, value } = e.target;
        setForm((previous) => ({
            ...previous,
            [name]: value,
        }));
    };

    const handleCreateWorkOrder = async (e) => {
        e.preventDefault();
        setFormError("");

        if (!form.equipmentId) {
            setFormError("Please select equipment.");
            return;
        }
        if (!form.title.trim()) {
            setFormError("Please enter a work order title.");
            return;
        }
        if (
            (form.expectedStartAt && !form.expectedEndAt) ||
            (!form.expectedStartAt && form.expectedEndAt)
        ) {
            setFormError("Please provide both expected start and end times.");
            return;
        }
        if (
            form.expectedStartAt &&
            form.expectedEndAt &&
            new Date(form.expectedEndAt) <= new Date(form.expectedStartAt)
        ) {
            setFormError("Expected end time must be after expected start time.");
            return;
        }

        const payload = {
            equipmentId: Number(form.equipmentId),
            type: form.type,
            priority: form.priority,
            title: form.title.trim(),
            description: form.description.trim(),
            scheduledDate: form.scheduledDate || null,
            expectedStartAt: form.expectedStartAt || null,
            expectedEndAt: form.expectedEndAt || null,
        };

        setSaving(true);
        try {
            await api.post("/maintenance/work-orders", payload);
            setShowCreateModal(false);
            setForm(initialForm);
            setPage(0);
            await fetchWorkOrders();
        } catch (err) {
            setFormError(getErrorMessage(err));
        } finally {
            setSaving(false);
        }
    };

    const resetFilters = () => {
        setSearch("");
        setStatusFilter("");
        setTypeFilter("");
        setPriorityFilter("");
        setEquipmentFilter("");
        setTechnicianFilter("");
        setFromDate("");
        setToDate("");
        setAssignedToMe(isTechnician);
        setSortBy("createdAt");
        setSortDir("desc");
        setPage(0);
    };

    return (
        <DashboardLayout title="Work Orders">
            <div className="wo-page">
                {/* HEADER */}
                <div className="wo-header">
                    <div>
                        <h2>
                            {isTechnician
                                ? "Assigned to Me — Work Orders"
                                : "Maintenance Work Orders"}
                        </h2>
                        <p>
                            {isTechnician
                                ? "View and execute maintenance work orders assigned to you."
                                : "Track, filter, assign, and manage equipment maintenance work orders."}
                        </p>
                    </div>

                    <div className="wo-header-actions">
                        {isTechnician && (
                            <span className="wo-assigned-pill">
                                <UserCheck size={15} />
                                Assigned to Me
                            </span>
                        )}

                        {isManager && (
                            <button
                                className="wo-create-btn"
                                type="button"
                                onClick={openCreateModal}
                            >
                                <Plus size={17} />
                                Create Work Order
                            </button>
                        )}

                        <button
                            className="wo-refresh-btn"
                            onClick={fetchWorkOrders}
                            disabled={loading}
                            type="button"
                        >
                            <RefreshCw
                                size={17}
                                className={loading ? "wo-spin" : ""}
                            />
                            Refresh
                        </button>
                    </div>
                </div>

                {/* STATISTICS */}
                <div className="wo-stats">
                    <div className="wo-stat-card">
                        <span>Matching Work Orders</span>
                        <strong>{totalElements}</strong>
                    </div>

                    <div className="wo-stat-card">
                        <span>Preventive (Page)</span>
                        <strong>
                            {
                                workOrders.filter(
                                    (record) => record.type === "PREVENTIVE"
                                ).length
                            }
                        </strong>
                    </div>

                    <div className="wo-stat-card">
                        <span>Corrective (Page)</span>
                        <strong>
                            {
                                workOrders.filter(
                                    (record) => record.type === "CORRECTIVE"
                                ).length
                            }
                        </strong>
                    </div>

                    <div className="wo-stat-card">
                        <span>In Progress (Page)</span>
                        <strong>
                            {
                                workOrders.filter(
                                    (record) => record.status === "IN_PROGRESS"
                                ).length
                            }
                        </strong>
                    </div>
                </div>

                {/* SEARCH AND FILTERS */}
                <div className="wo-filters-panel">
                    <div className="wo-toolbar">
                        <div className="wo-search">
                            <Search size={18} />
                            <input
                                type="text"
                                placeholder="Search number, title, equipment, asset tag, technician..."
                                value={search}
                                onChange={(e) => {
                                    setSearch(e.target.value);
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
                            {WORK_ORDER_STATUSES.map((status) => (
                                <option key={status} value={status}>
                                    {formatStatus(status)}
                                </option>
                            ))}
                        </select>

                        <select
                            value={typeFilter}
                            onChange={(e) => {
                                setTypeFilter(e.target.value);
                                setPage(0);
                            }}
                        >
                            <option value="">All Types</option>
                            {WORK_ORDER_TYPES.map((type) => (
                                <option key={type} value={type}>
                                    {formatStatus(type)}
                                </option>
                            ))}
                        </select>

                        <select
                            value={priorityFilter}
                            onChange={(e) => {
                                setPriorityFilter(e.target.value);
                                setPage(0);
                            }}
                        >
                            <option value="">All Priorities</option>
                            {PRIORITIES.map((priority) => (
                                <option key={priority} value={priority}>
                                    {formatStatus(priority)}
                                </option>
                            ))}
                        </select>
                    </div>

                    <div className="wo-toolbar">
                        <select
                            value={equipmentFilter}
                            onChange={(e) => {
                                setEquipmentFilter(e.target.value);
                                setPage(0);
                            }}
                        >
                            <option value="">All Equipment</option>
                            {equipmentList.map((eq) => (
                                <option key={eq.id} value={String(eq.id)}>
                                    {eq.name} ({eq.assetTag})
                                </option>
                            ))}
                        </select>

                        {canFilterTechnician && (
                            <select
                                value={technicianFilter}
                                onChange={(e) => {
                                    setTechnicianFilter(e.target.value);
                                    setPage(0);
                                }}
                            >
                                <option value="">All Technicians</option>
                                {technicians.map((tech) => (
                                    <option key={tech.id} value={String(tech.id)}>
                                        {tech.fullName}
                                    </option>
                                ))}
                            </select>
                        )}

                        <input
                            type="date"
                            value={fromDate}
                            onChange={(e) => {
                                setFromDate(e.target.value);
                                setPage(0);
                            }}
                            title="Created From Date"
                            className="wo-date-input"
                        />

                        <input
                            type="date"
                            value={toDate}
                            onChange={(e) => {
                                setToDate(e.target.value);
                                setPage(0);
                            }}
                            title="Created To Date"
                            className="wo-date-input"
                        />

                        <select
                            value={`${sortBy}:${sortDir}`}
                            onChange={(e) => {
                                const [field, dir] = e.target.value.split(":");
                                setSortBy(field);
                                setSortDir(dir);
                                setPage(0);
                            }}
                        >
                            <option value="createdAt:desc">Newest First</option>
                            <option value="createdAt:asc">Oldest First</option>
                            <option value="scheduledDate:asc">Scheduled Date (Earliest)</option>
                            <option value="scheduledDate:desc">Scheduled Date (Latest)</option>
                            <option value="priority:desc">Priority (Z-A)</option>
                            <option value="status:asc">Status (A-Z)</option>
                        </select>

                        <button
                            type="button"
                            className="wo-refresh-btn"
                            onClick={resetFilters}
                        >
                            Reset
                        </button>
                    </div>
                </div>

                {/* ERROR */}
                {error && (
                    <div className="wo-error">
                        {error}
                        <button type="button" onClick={fetchWorkOrders}>
                            Retry
                        </button>
                    </div>
                )}

                {/* LOADING / EMPTY / LIST */}
                {loading ? (
                    <div className="wo-message">Loading work orders...</div>
                ) : workOrders.length === 0 ? (
                    <div className="wo-empty">
                        <ClipboardList size={40} />
                        <h3>No work orders found</h3>
                        <p>
                            Try adjusting your filters or create a new work order.
                        </p>
                    </div>
                ) : (
                    <>
                        <div className="wo-list">
                            {workOrders.map((record) => (
                                <article
                                    className="wo-card"
                                    key={record.id}
                                    onClick={() => handleOpenWorkOrder(record.id)}
                                    onKeyDown={(e) => {
                                        if (e.key === "Enter" || e.key === " ") {
                                            e.preventDefault();
                                            handleOpenWorkOrder(record.id);
                                        }
                                    }}
                                    role="button"
                                    tabIndex={0}
                                    aria-label={`View work order ${record.workOrderNumber || record.id}`}
                                >
                                    <div className="wo-card-top">
                                        <div>
                                            <span className="wo-number">
                                                {record.workOrderNumber || `WO-${record.id}`}
                                            </span>
                                            <h3>{record.title}</h3>
                                        </div>

                                        <span
                                            className={`wo-status status-${(
                                                record.status || "unknown"
                                            ).toLowerCase()}`}
                                        >
                                            {formatStatus(record.status)}
                                        </span>
                                    </div>

                                    <p className="wo-description">
                                        {record.description ||
                                            "No description provided."}
                                    </p>

                                    <div className="wo-card-details">
                                        <div>
                                            <span>Equipment</span>
                                            <strong>
                                                {record.equipmentName ||
                                                    `Equipment #${record.equipmentId}`}
                                            </strong>
                                        </div>

                                        <div>
                                            <span>Asset Tag</span>
                                            <strong>
                                                {record.assetTag || "Not available"}
                                            </strong>
                                        </div>

                                        <div>
                                            <span>Type</span>
                                            <strong>
                                                {formatStatus(record.type)}
                                            </strong>
                                        </div>

                                        <div>
                                            <span>Priority</span>
                                            <strong
                                                className={`priority-${(
                                                    record.priority || "medium"
                                                ).toLowerCase()}`}
                                            >
                                                {formatStatus(record.priority)}
                                            </strong>
                                        </div>

                                        <div>
                                            <span>Technician</span>
                                            <strong>
                                                {record.assignedTechnicianName ||
                                                    "Unassigned"}
                                            </strong>
                                        </div>

                                        <div>
                                            <span>Scheduled Date</span>
                                            <strong>
                                                {formatDate(record.scheduledDate)}
                                            </strong>
                                        </div>

                                        <div>
                                            <span>Expected End</span>
                                            <strong>
                                                {record.expectedEndAt
                                                    ? formatDate(record.expectedEndAt)
                                                    : "—"}
                                            </strong>
                                        </div>

                                        <div>
                                            <span>Maintenance Cost</span>
                                            <strong>
                                                {formatCurrency(record.actualCost)}
                                            </strong>
                                        </div>

                                        <div>
                                            <span>Downtime</span>
                                            <strong>
                                                {record.downtimeHours != null
                                                    ? `${record.downtimeHours} hrs (${record.downtimeMinutes || 0} min)`
                                                    : "0 hrs"}
                                            </strong>
                                        </div>
                                    </div>

                                    <div className="wo-view-hint">
                                        View work order details →
                                    </div>
                                </article>
                            ))}
                        </div>

                        {/* PAGINATION */}
                        {totalPages > 1 && (
                            <div className="wo-pagination">
                                <button
                                    type="button"
                                    className="wo-refresh-btn"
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
                                    className="wo-refresh-btn"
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
                    </>
                )}

                {/* CREATE WORK ORDER MODAL */}
                {isManager && showCreateModal && (
                    <div
                        className="wo-modal-overlay"
                        onClick={() => !saving && setShowCreateModal(false)}
                    >
                        <div
                            className="wo-modal"
                            onClick={(e) => e.stopPropagation()}
                        >
                            <div className="wo-modal-header">
                                <div>
                                    <h2>Create Work Order</h2>
                                    <p>Enter equipment maintenance details.</p>
                                </div>

                                <button
                                    type="button"
                                    className="wo-modal-close"
                                    onClick={() => setShowCreateModal(false)}
                                    disabled={saving}
                                >
                                    <X size={20} />
                                </button>
                            </div>

                            <form
                                className="wo-form"
                                onSubmit={handleCreateWorkOrder}
                            >
                                <label>
                                    Equipment *
                                    <select
                                        name="equipmentId"
                                        value={form.equipmentId}
                                        onChange={handleFormChange}
                                        required
                                        disabled={equipmentLoading}
                                    >
                                        <option value="">
                                            {equipmentLoading
                                                ? "Loading equipment..."
                                                : "Select equipment"}
                                        </option>

                                        {equipmentList.map((equipment) => (
                                            <option
                                                key={equipment.id}
                                                value={equipment.id}
                                            >
                                                {equipment.name} — {equipment.assetTag}
                                            </option>
                                        ))}
                                    </select>
                                </label>

                                <div className="wo-form-row">
                                    <label>
                                        Maintenance Type *
                                        <select
                                            name="type"
                                            value={form.type}
                                            onChange={handleFormChange}
                                            required
                                        >
                                            <option value="CORRECTIVE">
                                                Corrective
                                            </option>
                                            <option value="PREVENTIVE">
                                                Preventive
                                            </option>
                                            <option value="CALIBRATION">
                                                Calibration
                                            </option>
                                        </select>
                                    </label>

                                    <label>
                                        Priority *
                                        <select
                                            name="priority"
                                            value={form.priority}
                                            onChange={handleFormChange}
                                            required
                                        >
                                            <option value="LOW">Low</option>
                                            <option value="MEDIUM">Medium</option>
                                            <option value="HIGH">High</option>
                                            <option value="CRITICAL">Critical</option>
                                        </select>
                                    </label>
                                </div>

                                <label>
                                    Work Order Title *
                                    <input
                                        type="text"
                                        name="title"
                                        placeholder="e.g. Microscope maintenance"
                                        value={form.title}
                                        onChange={handleFormChange}
                                        maxLength={150}
                                        required
                                    />
                                </label>

                                <label>
                                    Description
                                    <textarea
                                        name="description"
                                        placeholder="Describe the maintenance issue or task..."
                                        value={form.description}
                                        onChange={handleFormChange}
                                        rows={3}
                                    />
                                </label>

                                <label>
                                    Scheduled Date
                                    <input
                                        type="date"
                                        name="scheduledDate"
                                        value={form.scheduledDate}
                                        onChange={handleFormChange}
                                    />
                                </label>

                                <div className="wo-form-row">
                                    <label>
                                        Expected Start
                                        <input
                                            type="datetime-local"
                                            name="expectedStartAt"
                                            value={form.expectedStartAt}
                                            onChange={handleFormChange}
                                        />
                                    </label>

                                    <label>
                                        Expected End
                                        <input
                                            type="datetime-local"
                                            name="expectedEndAt"
                                            value={form.expectedEndAt}
                                            onChange={handleFormChange}
                                        />
                                    </label>
                                </div>

                                {formError && (
                                    <div className="wo-form-error">
                                        {formError}
                                    </div>
                                )}

                                <div className="wo-form-actions">
                                    <button
                                        type="button"
                                        className="wo-cancel-btn"
                                        onClick={() => setShowCreateModal(false)}
                                        disabled={saving}
                                    >
                                        Cancel
                                    </button>

                                    <button
                                        type="submit"
                                        className="wo-submit-btn"
                                        disabled={saving || equipmentLoading}
                                    >
                                        {saving ? "Creating..." : "Create Work Order"}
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
