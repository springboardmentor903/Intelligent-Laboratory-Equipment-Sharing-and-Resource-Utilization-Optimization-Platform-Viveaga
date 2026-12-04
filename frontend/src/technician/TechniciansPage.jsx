import { useCallback, useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import {
    Users,
    RefreshCw,
    UserPlus,
    ExternalLink,
    AlertTriangle,
    CheckCircle2,
    X,
} from "lucide-react";
import api from "../api";
import DashboardLayout from "../dashboards/DashboardLayout";
import "./TechniciansPage.css";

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

export default function TechniciansPage() {
    const navigate = useNavigate();
    const role = (sessionStorage.getItem("userRole") || "").toUpperCase();
    const isManager = role === "LAB_MANAGER";

    const [technicians, setTechnicians] = useState([]);
    const [assignableOrders, setAssignableOrders] = useState([]);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState("");
    const [notice, setNotice] = useState("");

    // Assign modal
    const [assignTarget, setAssignTarget] = useState(null);
    const [selectedWorkOrderId, setSelectedWorkOrderId] = useState("");
    const [assigning, setAssigning] = useState(false);
    const [assignError, setAssignError] = useState("");

    const loadData = useCallback(async () => {
        setLoading(true);
        setError("");
        try {
            const requests = [api.get("/maintenance/technicians/workload")];
            if (isManager) {
                requests.push(
                    api.get("/maintenance/work-orders", {
                        params: { page: 0, size: 100, sortBy: "createdAt", sortDir: "desc" },
                    })
                );
            }

            const responses = await Promise.all(requests);
            setTechnicians(
                Array.isArray(responses[0].data) ? responses[0].data : []
            );

            if (isManager && responses[1]) {
                const orders = responses[1].data?.content || [];
                setAssignableOrders(
                    orders.filter(
                        (wo) => wo.status === "OPEN" || wo.status === "ASSIGNED"
                    )
                );
            }
        } catch (err) {
            setError(getApiError(err, "Unable to load technicians and workload."));
        } finally {
            setLoading(false);
        }
    }, [isManager]);

    useEffect(() => {
        let active = true;
        Promise.resolve().then(async () => {
            if (!active) return;
            await loadData();
        });
        return () => {
            active = false;
        };
    }, [loadData]);

    const openAssignDialog = (tech) => {
        setAssignTarget(tech);
        setSelectedWorkOrderId("");
        setAssignError("");
    };

    const handleAssignSubmit = async (e) => {
        e.preventDefault();
        if (!assignTarget || !selectedWorkOrderId) {
            setAssignError("Please select a work order to assign.");
            return;
        }
        setAssigning(true);
        setAssignError("");
        setNotice("");
        try {
            await api.patch(
                `/maintenance/work-orders/${selectedWorkOrderId}/assign`,
                { technicianId: assignTarget.technicianId }
            );
            setNotice(
                `Work order assigned to ${assignTarget.fullName} successfully.`
            );
            setAssignTarget(null);
            await loadData();
        } catch (err) {
            setAssignError(getApiError(err, "Failed to assign work order."));
        } finally {
            setAssigning(false);
        }
    };

    const totalActiveTasks = technicians.reduce(
        (sum, t) => sum + Number(t.activeTaskCount || 0),
        0
    );
    const totalOverdue = technicians.reduce(
        (sum, t) => sum + Number(t.overdueCount || 0),
        0
    );
    const availableCount = technicians.filter(
        (t) => t.availabilityStatus === "AVAILABLE"
    ).length;

    return (
        <DashboardLayout title="Technicians & Workload">
            <div className="tech-page">
                <div className="tech-header">
                    <div>
                        <h2>Technicians & Workload</h2>
                        <p>
                            Monitor technician availability, active task load,
                            and assign maintenance or calibration work orders.
                        </p>
                    </div>

                    <button
                        type="button"
                        className="tech-btn-secondary"
                        onClick={loadData}
                        disabled={loading}
                    >
                        <RefreshCw size={16} />
                        Refresh
                    </button>
                </div>

                {notice && (
                    <div className="tech-success" role="status">
                        <CheckCircle2 size={18} />
                        <span>{notice}</span>
                    </div>
                )}

                {error && (
                    <div className="tech-error" role="alert">
                        <AlertTriangle size={18} />
                        <span>{error}</span>
                    </div>
                )}

                {/* WORKLOAD SUMMARY */}
                <div className="tech-stats">
                    <div className="tech-stat-card">
                        <span>Total Technicians</span>
                        <strong>{technicians.length}</strong>
                    </div>
                    <div className="tech-stat-card">
                        <span>Available Now</span>
                        <strong style={{ color: "#16a34a" }}>
                            {availableCount}
                        </strong>
                    </div>
                    <div className="tech-stat-card">
                        <span>Active Assigned Tasks</span>
                        <strong>{totalActiveTasks}</strong>
                    </div>
                    <div className="tech-stat-card">
                        <span>Overdue Tasks</span>
                        <strong style={{ color: "#dc2626" }}>
                            {totalOverdue}
                        </strong>
                    </div>
                </div>

                {/* TECHNICIAN LIST */}
                {loading ? (
                    <div className="tech-empty">Loading technicians...</div>
                ) : technicians.length === 0 ? (
                    <div className="tech-empty">
                        <Users size={36} />
                        <h3>No Lab Technicians found in your institution</h3>
                        <p>
                            Once Lab Technician accounts are approved, their
                            workload and tasks will appear here.
                        </p>
                    </div>
                ) : (
                    <div className="tech-grid">
                        {technicians.map((tech) => (
                            <article key={tech.technicianId} className="tech-card">
                                <div className="tech-card-top">
                                    <div>
                                        <h3>{tech.fullName}</h3>
                                        <p>
                                            {tech.email} ·{" "}
                                            {tech.departmentName || "No department"}
                                        </p>
                                    </div>

                                    <span
                                        className={`tech-avail avail-${(
                                            tech.availabilityStatus || "available"
                                        ).toLowerCase()}`}
                                    >
                                        {(
                                            tech.availabilityStatus || "AVAILABLE"
                                        ).replaceAll("_", " ")}
                                    </span>
                                </div>

                                <div className="tech-metrics">
                                    <div>
                                        <span>Active</span>
                                        <strong>{tech.activeTaskCount}</strong>
                                    </div>
                                    <div>
                                        <span>Assigned</span>
                                        <strong>{tech.assignedCount}</strong>
                                    </div>
                                    <div>
                                        <span>In Progress</span>
                                        <strong>{tech.inProgressCount}</strong>
                                    </div>
                                    <div>
                                        <span>Overdue</span>
                                        <strong
                                            style={{
                                                color:
                                                    tech.overdueCount > 0
                                                        ? "#dc2626"
                                                        : undefined,
                                            }}
                                        >
                                            {tech.overdueCount}
                                        </strong>
                                    </div>
                                    <div>
                                        <span>Completed</span>
                                        <strong>{tech.completedCount}</strong>
                                    </div>
                                    <div>
                                        <span>Next Due</span>
                                        <strong>
                                            {formatDate(tech.nextDueDate)}
                                        </strong>
                                    </div>
                                </div>

                                {/* ASSIGNED TASKS */}
                                <div className="tech-tasks-box">
                                    <h4>Active Assigned Tasks</h4>
                                    {tech.assignedTasks?.length > 0 ? (
                                        <div className="tech-task-list">
                                            {tech.assignedTasks.map((t) => (
                                                <div
                                                    key={t.workOrderId}
                                                    className="tech-task-item"
                                                >
                                                    <div>
                                                        <button
                                                            type="button"
                                                            className="tech-link"
                                                            onClick={() =>
                                                                navigate(
                                                                    `/work-orders/${t.workOrderId}`
                                                                )
                                                            }
                                                        >
                                                            {t.workOrderNumber} —{" "}
                                                            {t.title}
                                                            <ExternalLink size={12} />
                                                        </button>
                                                        <small>
                                                            {t.equipmentName} ·{" "}
                                                            {t.type} · {t.priority} ·
                                                            Due:{" "}
                                                            {formatDate(
                                                                t.effectiveDueDate
                                                            )}
                                                        </small>
                                                    </div>
                                                    <span className="tech-task-st">
                                                        {t.status?.replaceAll(
                                                            "_",
                                                            " "
                                                        )}
                                                    </span>
                                                </div>
                                            ))}
                                        </div>
                                    ) : (
                                        <p className="tech-no-tasks">
                                            No active tasks assigned.
                                        </p>
                                    )}
                                </div>

                                {isManager && (
                                    <div className="tech-card-actions">
                                        <button
                                            type="button"
                                            className="tech-btn-primary"
                                            onClick={() => openAssignDialog(tech)}
                                        >
                                            <UserPlus size={15} />
                                            Assign Work Order
                                        </button>
                                    </div>
                                )}
                            </article>
                        ))}
                    </div>
                )}

                {/* ASSIGN DIALOG */}
                {isManager && assignTarget && (
                    <div
                        className="tech-modal-overlay"
                        onClick={() => !assigning && setAssignTarget(null)}
                    >
                        <div
                            className="tech-modal"
                            onClick={(e) => e.stopPropagation()}
                        >
                            <div className="tech-modal-header">
                                <div>
                                    <h3>
                                        Assign Work Order to{" "}
                                        {assignTarget.fullName}
                                    </h3>
                                    <p>
                                        Select an OPEN or ASSIGNED work order to
                                        assign/reassign.
                                    </p>
                                </div>
                                <button
                                    type="button"
                                    className="tech-modal-close"
                                    onClick={() => setAssignTarget(null)}
                                    disabled={assigning}
                                >
                                    <X size={18} />
                                </button>
                            </div>

                            <form className="tech-form" onSubmit={handleAssignSubmit}>
                                <label>
                                    Work Order *
                                    <select
                                        value={selectedWorkOrderId}
                                        onChange={(e) =>
                                            setSelectedWorkOrderId(e.target.value)
                                        }
                                        required
                                    >
                                        <option value="">
                                            -- Select Work Order --
                                        </option>
                                        {assignableOrders.map((wo) => (
                                            <option key={wo.id} value={String(wo.id)}>
                                                {wo.workOrderNumber} — {wo.title} (
                                                {wo.equipmentName}) [{wo.status}]
                                            </option>
                                        ))}
                                    </select>
                                </label>

                                {assignError && (
                                    <div className="tech-error">{assignError}</div>
                                )}

                                <div className="tech-form-actions">
                                    <button
                                        type="button"
                                        className="tech-btn-secondary"
                                        onClick={() => setAssignTarget(null)}
                                        disabled={assigning}
                                    >
                                        Cancel
                                    </button>
                                    <button
                                        type="submit"
                                        className="tech-btn-primary"
                                        disabled={assigning}
                                    >
                                        {assigning
                                            ? "Assigning..."
                                            : "Confirm Assignment"}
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
