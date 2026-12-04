import { useCallback, useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import {
    BarChart3,
    RefreshCw,
    Wrench,
    Clock,
    AlertTriangle,
    DollarSign,
    CheckCircle2,
} from "lucide-react";
import api from "../api";
import DashboardLayout from "../dashboards/DashboardLayout";
import "./MaintenanceAnalytics.css";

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

export default function MaintenanceAnalytics() {
    const navigate = useNavigate();
    const role = (sessionStorage.getItem("userRole") || "").toUpperCase();
    const isTechnician = role === "LAB_TECHNICIAN";
    const isDeptHead = role === "DEPARTMENT_HEAD";
    const canViewAnalytics = !isTechnician;
    const canSelectDept =
        role === "LAB_MANAGER" || role === "INSTITUTION_ADMINISTRATOR";
    const canSelectTechnician =
        role === "LAB_MANAGER" || role === "INSTITUTION_ADMINISTRATOR";
    const canOpenWorkOrder =
        role === "LAB_MANAGER" ||
        role === "INSTITUTION_ADMINISTRATOR" ||
        role === "LAB_TECHNICIAN";

    const [fromDate, setFromDate] = useState(daysAgoIso(29));
    const [toDate, setToDate] = useState(todayIso());
    const [equipmentId, setEquipmentId] = useState("");
    const [departmentId, setDepartmentId] = useState("");
    const [technicianId, setTechnicianId] = useState("");

    const [equipmentList, setEquipmentList] = useState([]);
    const [departments, setDepartments] = useState([]);
    const [technicians, setTechnicians] = useState([]);

    const [summary, setSummary] = useState(null);
    const [equipmentDowntime, setEquipmentDowntime] = useState([]);
    const [history, setHistory] = useState([]);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState("");

    useEffect(() => {
        api.get("/equipment", { params: { page: 0, size: 100 } })
            .then((res) => {
                const data = res.data;
                setEquipmentList(Array.isArray(data) ? data : data?.content || []);
            })
            .catch(() => {});

        if (canSelectDept) {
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

        if (canSelectTechnician) {
            api.get("/maintenance/technicians")
                .then((res) => {
                    setTechnicians(Array.isArray(res.data) ? res.data : []);
                })
                .catch(() => {});
        }
    }, [canSelectDept, canSelectTechnician]);

    const loadAnalytics = useCallback(async () => {
        setLoading(true);
        setError("");

        try {
            const commonParams = {
                fromDate,
                toDate,
            };
            if (equipmentId) commonParams.equipmentId = Number(equipmentId);
            if (departmentId && canSelectDept) {
                commonParams.departmentId = Number(departmentId);
            }

            const historyParams = {
                ...commonParams,
                completedOnly: true,
            };
            if (technicianId && canSelectTechnician) {
                historyParams.technicianId = Number(technicianId);
            }

            if (canViewAnalytics) {
                const [sumRes, eqRes, histRes] = await Promise.all([
                    api.get("/maintenance/analytics/downtime/summary", {
                        params: commonParams,
                    }),
                    api.get("/maintenance/analytics/downtime/equipment", {
                        params: commonParams,
                    }),
                    api.get("/maintenance/analytics/history", {
                        params: historyParams,
                    }),
                ]);
                setSummary(sumRes.data);
                setEquipmentDowntime(
                    Array.isArray(eqRes.data) ? eqRes.data : []
                );
                setHistory(Array.isArray(histRes.data) ? histRes.data : []);
            } else {
                const histRes = await api.get("/maintenance/analytics/history", {
                    params: historyParams,
                });
                setHistory(Array.isArray(histRes.data) ? histRes.data : []);
                setSummary(null);
                setEquipmentDowntime([]);
            }
        } catch (err) {
            setError(
                getApiError(err, "Failed to load maintenance analytics and history.")
            );
        } finally {
            setLoading(false);
        }
    }, [
        fromDate,
        toDate,
        equipmentId,
        departmentId,
        technicianId,
        canSelectDept,
        canSelectTechnician,
        canViewAnalytics,
    ]);

    useEffect(() => {
        let active = true;
        Promise.resolve().then(async () => {
            if (!active) return;
            await loadAnalytics();
        });
        return () => {
            active = false;
        };
    }, [loadAnalytics]);

    const maxDowntime = Math.max(
        1,
        ...equipmentDowntime.map((d) =>
            Math.max(
                Number(d.totalDowntimeMinutes || 0),
                Number(d.downtimeDuringOpenHoursMinutes || 0)
            )
        )
    );

    const technicianTotalMinutes = history.reduce(
        (acc, item) => acc + Number(item.downtimeMinutes || 0),
        0
    );
    const technicianTotalCost = history.reduce(
        (acc, item) => acc + Number(item.actualCost || 0),
        0
    );

    return (
        <DashboardLayout title="Maintenance Analytics & History">
            <div className="ma-page">
                <div className="ma-header">
                    <div>
                        <h2>
                            {isTechnician
                                ? "My Maintenance History"
                                : isDeptHead
                                ? "Department Maintenance History & Downtime"
                                : "Maintenance Overview & Downtime Analytics"}
                        </h2>
                        <p>
                            {isTechnician
                                ? "Review completed maintenance work orders you executed, recorded downtime, and costs."
                                : "Analyze completed work orders, maintenance costs, raw downtime, and downtime during operating hours."}
                        </p>
                    </div>

                    <button
                        type="button"
                        className="ma-btn-secondary"
                        onClick={loadAnalytics}
                        disabled={loading}
                    >
                        <RefreshCw size={16} />
                        Refresh
                    </button>
                </div>

                {/* FILTERS */}
                <div className="ma-filters">
                    <label>
                        From
                        <input
                            type="date"
                            value={fromDate}
                            onChange={(e) => setFromDate(e.target.value)}
                        />
                    </label>
                    <label>
                        To
                        <input
                            type="date"
                            value={toDate}
                            onChange={(e) => setToDate(e.target.value)}
                        />
                    </label>
                    <label>
                        Equipment
                        <select
                            value={equipmentId}
                            onChange={(e) => setEquipmentId(e.target.value)}
                        >
                            <option value="">All Equipment</option>
                            {equipmentList.map((eq) => (
                                <option key={eq.id} value={String(eq.id)}>
                                    {eq.name} ({eq.assetTag})
                                </option>
                            ))}
                        </select>
                    </label>

                    {canSelectDept && (
                        <label>
                            Department
                            <select
                                value={departmentId}
                                onChange={(e) => setDepartmentId(e.target.value)}
                            >
                                <option value="">All Departments</option>
                                {departments.map((d) => (
                                    <option key={d.id} value={String(d.id)}>
                                        {d.name}
                                    </option>
                                ))}
                            </select>
                        </label>
                    )}

                    {canSelectTechnician && (
                        <label>
                            Technician
                            <select
                                value={technicianId}
                                onChange={(e) => setTechnicianId(e.target.value)}
                            >
                                <option value="">All Technicians</option>
                                {technicians.map((t) => (
                                    <option key={t.id} value={String(t.id)}>
                                        {t.fullName}
                                    </option>
                                ))}
                            </select>
                        </label>
                    )}
                </div>

                {error && (
                    <div className="ma-error" role="alert">
                        <AlertTriangle size={18} />
                        <span>{error}</span>
                    </div>
                )}

                {loading ? (
                    <div className="ma-loading">
                        Loading maintenance analytics...
                    </div>
                ) : (
                    <>
                        {/* OVERVIEW CARDS */}
                        {canViewAnalytics && summary ? (
                            <div className="ma-stats-grid">
                                <div className="ma-stat-card">
                                    <div className="ma-stat-icon blue">
                                        <Wrench size={20} />
                                    </div>
                                    <div>
                                        <span>Total / Completed WOs</span>
                                        <strong>
                                            {summary.totalWorkOrders ?? 0} /{" "}
                                            {summary.completedWorkOrders ?? 0}
                                        </strong>
                                    </div>
                                </div>

                                <div className="ma-stat-card">
                                    <div className="ma-stat-icon indigo">
                                        <Clock size={20} />
                                    </div>
                                    <div>
                                        <span>Raw Downtime (All Hours)</span>
                                        <strong>
                                            {summary.totalDowntimeMinutes ?? 0}{" "}
                                            min
                                        </strong>
                                    </div>
                                </div>

                                <div className="ma-stat-card">
                                    <div className="ma-stat-icon orange">
                                        <BarChart3 size={20} />
                                    </div>
                                    <div>
                                        <span>Operating-Hours Downtime</span>
                                        <strong>
                                            {summary.downtimeDuringOpenHoursMinutes ??
                                                0}{" "}
                                            min
                                        </strong>
                                    </div>
                                </div>

                                <div className="ma-stat-card">
                                    <div className="ma-stat-icon red">
                                        <AlertTriangle size={20} />
                                    </div>
                                    <div>
                                        <span>Operating Hours Lost</span>
                                        <strong>
                                            {summary.openHoursLostPercentage ?? 0}%
                                        </strong>
                                    </div>
                                </div>

                                <div className="ma-stat-card">
                                    <div className="ma-stat-icon teal">
                                        <Clock size={20} />
                                    </div>
                                    <div>
                                        <span>Avg Downtime / Work Order</span>
                                        <strong>
                                            {summary.averageDowntimePerWorkOrderMinutes ??
                                                0}{" "}
                                            min
                                        </strong>
                                    </div>
                                </div>

                                <div className="ma-stat-card">
                                    <div className="ma-stat-icon green">
                                        <DollarSign size={20} />
                                    </div>
                                    <div>
                                        <span>Total Maintenance Cost</span>
                                        <strong>
                                            {formatCurrency(
                                                summary.totalMaintenanceCost
                                            )}
                                        </strong>
                                    </div>
                                </div>
                            </div>
                        ) : (
                            <div className="ma-stats-grid">
                                <div className="ma-stat-card">
                                    <div className="ma-stat-icon green">
                                        <CheckCircle2 size={20} />
                                    </div>
                                    <div>
                                        <span>Completed Work Orders</span>
                                        <strong>{history.length}</strong>
                                    </div>
                                </div>
                                <div className="ma-stat-card">
                                    <div className="ma-stat-icon indigo">
                                        <Clock size={20} />
                                    </div>
                                    <div>
                                        <span>Total Downtime Recorded</span>
                                        <strong>{technicianTotalMinutes} min</strong>
                                    </div>
                                </div>
                                <div className="ma-stat-card">
                                    <div className="ma-stat-icon blue">
                                        <DollarSign size={20} />
                                    </div>
                                    <div>
                                        <span>Total Maintenance Cost</span>
                                        <strong>
                                            {formatCurrency(technicianTotalCost)}
                                        </strong>
                                    </div>
                                </div>
                            </div>
                        )}

                        {/* DOWNTIME CHART & TABLE */}
                        {canViewAnalytics && (
                            <section className="ma-panel">
                                <div className="ma-panel-header">
                                    <div>
                                        <h3>
                                            Equipment Downtime Comparison (Raw vs
                                            Operating Hours)
                                        </h3>
                                        <p>
                                            Blue = Raw downtime across 24/7
                                            calendar hours. Orange = Downtime during
                                            configured equipment operating hours.
                                        </p>
                                    </div>
                                    <div className="ma-legend">
                                        <span>
                                            <i className="leg-raw" /> Raw Downtime
                                        </span>
                                        <span>
                                            <i className="leg-open" /> Operating
                                            Hours Downtime
                                        </span>
                                    </div>
                                </div>

                                {equipmentDowntime.length === 0 ? (
                                    <div className="ma-empty">
                                        No downtime data in the selected range.
                                    </div>
                                ) : (
                                    <>
                                        <div className="ma-chart">
                                            {equipmentDowntime.map((eq) => (
                                                <div
                                                    key={eq.equipmentId}
                                                    className="ma-chart-row"
                                                >
                                                    <div className="ma-chart-label">
                                                        <button
                                                            type="button"
                                                            className="ma-link"
                                                            onClick={() =>
                                                                navigate(
                                                                    `/equipment/${eq.equipmentId}`
                                                                )
                                                            }
                                                        >
                                                            {eq.equipmentName}
                                                        </button>
                                                        <small>
                                                            {eq.assetTag} ·{" "}
                                                            {eq.departmentName ||
                                                                "—"}
                                                        </small>
                                                    </div>

                                                    <div className="ma-chart-bars">
                                                        <div className="ma-bar-line">
                                                            <div
                                                                className="ma-bar raw"
                                                                style={{
                                                                    width: `${(Number(eq.totalDowntimeMinutes || 0) / maxDowntime) * 100}%`,
                                                                }}
                                                            />
                                                            <span>
                                                                {eq.totalDowntimeMinutes ??
                                                                    0}{" "}
                                                                min
                                                            </span>
                                                        </div>
                                                        <div className="ma-bar-line">
                                                            <div
                                                                className="ma-bar open"
                                                                style={{
                                                                    width: `${(Number(eq.downtimeDuringOpenHoursMinutes || 0) / maxDowntime) * 100}%`,
                                                                }}
                                                            />
                                                            <span>
                                                                {eq.downtimeDuringOpenHoursMinutes ??
                                                                    0}{" "}
                                                                min (
                                                                {eq.openHoursLostPercentage ??
                                                                    0}
                                                                % lost)
                                                            </span>
                                                        </div>
                                                    </div>
                                                </div>
                                            ))}
                                        </div>

                                        <div className="ma-table-wrap">
                                            <table className="ma-table">
                                                <thead>
                                                    <tr>
                                                        <th>Equipment</th>
                                                        <th>Department</th>
                                                        <th>Work Orders</th>
                                                        <th>Raw Downtime</th>
                                                        <th>Operating-Hours Downtime</th>
                                                        <th>Avg / WO</th>
                                                        <th>Operating Hrs Lost</th>
                                                        <th>Cost</th>
                                                    </tr>
                                                </thead>
                                                <tbody>
                                                    {equipmentDowntime.map((eq) => (
                                                        <tr key={eq.equipmentId}>
                                                            <td>
                                                                <button
                                                                    type="button"
                                                                    className="ma-link"
                                                                    onClick={() =>
                                                                        navigate(
                                                                            `/equipment/${eq.equipmentId}`
                                                                        )
                                                                    }
                                                                >
                                                                    {
                                                                        eq.equipmentName
                                                                    }
                                                                </button>
                                                            </td>
                                                            <td>
                                                                {eq.departmentName ||
                                                                    "—"}
                                                            </td>
                                                            <td>
                                                                {eq.totalWorkOrders}{" "}
                                                                ({eq.completedWorkOrders}{" "}
                                                                done)
                                                            </td>
                                                            <td>
                                                                {
                                                                    eq.totalDowntimeMinutes
                                                                }{" "}
                                                                min
                                                            </td>
                                                            <td>
                                                                {
                                                                    eq.downtimeDuringOpenHoursMinutes
                                                                }{" "}
                                                                min
                                                            </td>
                                                            <td>
                                                                {
                                                                    eq.averageDowntimePerWorkOrderMinutes
                                                                }{" "}
                                                                min
                                                            </td>
                                                            <td>
                                                                {
                                                                    eq.openHoursLostPercentage
                                                                }
                                                                %
                                                            </td>
                                                            <td>
                                                                {formatCurrency(
                                                                    eq.totalMaintenanceCost
                                                                )}
                                                            </td>
                                                        </tr>
                                                    ))}
                                                </tbody>
                                            </table>
                                        </div>
                                    </>
                                )}
                            </section>
                        )}

                        {/* COMPLETED WORK ORDER HISTORY */}
                        <section className="ma-panel">
                            <div className="ma-panel-header">
                                <div>
                                    <h3>Completed Work Order History</h3>
                                    <p>
                                        Showing {history.length} completed
                                        maintenance work order(s).
                                    </p>
                                </div>
                            </div>

                            {history.length === 0 ? (
                                <div className="ma-empty">
                                    No completed work orders found for the selected
                                    filters.
                                </div>
                            ) : (
                                <div className="ma-table-wrap">
                                    <table className="ma-table">
                                        <thead>
                                            <tr>
                                                <th>Work Order</th>
                                                <th>Equipment</th>
                                                <th>Title</th>
                                                <th>Type</th>
                                                <th>Technician</th>
                                                <th>Started</th>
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
                                                                className="ma-link"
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
                                                    <td>
                                                        <button
                                                            type="button"
                                                            className="ma-link"
                                                            onClick={() =>
                                                                navigate(
                                                                    `/equipment/${item.equipmentId}`
                                                                )
                                                            }
                                                        >
                                                            {item.equipmentName}
                                                        </button>
                                                    </td>
                                                    <td>{item.title}</td>
                                                    <td>{item.type}</td>
                                                    <td>
                                                        {item.technicianName ||
                                                            "—"}
                                                    </td>
                                                    <td>
                                                        {formatDate(
                                                            item.actualStartAt
                                                        )}
                                                    </td>
                                                    <td>
                                                        {formatDate(
                                                            item.actualEndAt
                                                        )}
                                                    </td>
                                                    <td>
                                                        {item.downtimeMinutes ?? 0}{" "}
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
                    </>
                )}
            </div>
        </DashboardLayout>
    );
}
