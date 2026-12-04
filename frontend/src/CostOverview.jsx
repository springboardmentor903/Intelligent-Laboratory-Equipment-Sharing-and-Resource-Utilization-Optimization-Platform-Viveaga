import { useState, useEffect, useCallback } from "react";
import DashboardLayout from "./dashboards/DashboardLayout";
import api from "./api";
import {
    ChartColumn,
    Microscope,
    Building2,
    Wallet,
    Clock3,
    ArrowLeftRight,
    Wrench,
    AlertCircle,
    ChevronLeft,
    ChevronRight,
    RefreshCw,
} from "lucide-react";
import "./CostOverview.css";
import "./FinancePages.css";

function CostOverview() {
    const role = sessionStorage.getItem("userRole");
    const institutionId = sessionStorage.getItem("institutionId");
    const isDepartmentHead = role === "DEPARTMENT_HEAD";

    const [activeTab, setActiveTab] = useState("equipment");
    const [fromDate, setFromDate] = useState("");
    const [toDate, setToDate] = useState("");
    const [departmentId, setDepartmentId] = useState("");
    const [search, setSearch] = useState("");
    const [departments, setDepartments] = useState([]);

    const [eqPage, setEqPage] = useState(0);
    const [eqTotalPages, setEqTotalPages] = useState(0);
    const [eqTotalElements, setEqTotalElements] = useState(0);
    const [equipmentRows, setEquipmentRows] = useState([]);
    const [equipmentSummary, setEquipmentSummary] = useState(null);

    const [deptResponse, setDeptResponse] = useState(null);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState("");

    useEffect(() => {
        if (isDepartmentHead) return;
        const loadDepartments = async () => {
            try {
                const res = await api.get("/departments");
                const list = Array.isArray(res.data) ? res.data : [];
                setDepartments(
                    institutionId
                        ? list.filter((d) => String(d.institutionId) === String(institutionId))
                        : list
                );
            } catch (err) {
                console.error("Failed to load departments:", err);
            }
        };
        loadDepartments();
    }, [institutionId, isDepartmentHead]);

    const loadCostData = useCallback(async () => {
        try {
            setLoading(true);
            setError("");

            const commonParams = {};
            if (fromDate) commonParams.fromDate = fromDate;
            if (toDate) commonParams.toDate = toDate;
            if (departmentId && !isDepartmentHead) commonParams.departmentId = departmentId;

            if (activeTab === "equipment") {
                const eqParams = { ...commonParams };
                if (search.trim()) eqParams.search = search.trim();

                const [listRes, summaryRes] = await Promise.all([
                    api.get("/costs/equipment", {
                        params: { ...eqParams, page: eqPage, size: 10, sortBy: "totalCost", sortDir: "desc" },
                    }),
                    api.get("/costs/equipment/summary", { params: eqParams }),
                ]);

                setEquipmentRows(listRes.data?.content || []);
                setEqTotalPages(listRes.data?.totalPages || 0);
                setEqTotalElements(listRes.data?.totalElements || 0);
                setEquipmentSummary(summaryRes.data || null);
            } else {
                const res = await api.get("/costs/department-allocation", {
                    params: { ...commonParams, page: 0, size: 50 },
                });
                setDeptResponse(res.data || null);
            }
        } catch (err) {
            setError(err.response?.data?.message || "Failed to load cost analytics data.");
        } finally {
            setLoading(false);
        }
    }, [activeTab, fromDate, toDate, departmentId, search, eqPage, isDepartmentHead]);

    useEffect(() => {
        const timer = setTimeout(() => {
            loadCostData();
        }, 120);
        return () => clearTimeout(timer);
    }, [loadCostData]);

    const currency = equipmentSummary?.currency || deptResponse?.currency || "INR";
    const money = (v) =>
        new Intl.NumberFormat("en-IN", {
            style: "currency",
            currency,
            maximumFractionDigits: 2,
        }).format(Number(v || 0));

    const maxEqChartCost = equipmentRows.reduce(
        (max, r) => Math.max(max, Number(r.combinedCost ?? r.totalUsageCost ?? 0)),
        0
    );

    const deptRows = deptResponse?.departments || [];
    const maxDeptChartCost = deptRows.reduce(
        (max, r) => Math.max(max, Number(r.totalCost || 0)),
        0
    );

    return (
        <DashboardLayout title="Cost Overview">
            <div className="cost-overview-page">
                <div className="cost-overview-header" style={{ display: "flex", justifyContent: "space-between", alignItems: "flex-start", gap: "12px" }}>
                    <div>
                        <h1>Cost Overview</h1>
                        <p>
                            Analyze laboratory equipment usage costs, maintenance expenses, and department-wise cost allocation.
                        </p>
                    </div>
                    <button className="fin-btn fin-btn-secondary" onClick={loadCostData} disabled={loading}>
                        <RefreshCw size={16} />
                        Refresh
                    </button>
                </div>

                {error && (
                    <div className="fin-banner-error">
                        <AlertCircle size={18} />
                        <span>{error}</span>
                    </div>
                )}

                <div className="cost-overview-tabs">
                    <button
                        className={activeTab === "equipment" ? "active" : ""}
                        onClick={() => setActiveTab("equipment")}
                    >
                        <Microscope size={18} />
                        Equipment Cost
                    </button>
                    <button
                        className={activeTab === "department" ? "active" : ""}
                        onClick={() => setActiveTab("department")}
                    >
                        <ChartColumn size={18} />
                        Department Allocation
                    </button>
                </div>

                <div className="fin-filter-bar">
                    {activeTab === "equipment" && (
                        <div className="fin-filter-group fin-search-grow">
                            <label htmlFor="cost-eq-search">Search Equipment</label>
                            <input
                                id="cost-eq-search"
                                type="text"
                                placeholder="Equipment name, asset tag, department..."
                                value={search}
                                onChange={(e) => {
                                    setSearch(e.target.value);
                                    setEqPage(0);
                                }}
                            />
                        </div>
                    )}

                    {!isDepartmentHead && (
                        <div className="fin-filter-group">
                            <label htmlFor="cost-dept-filter">Department</label>
                            <select
                                id="cost-dept-filter"
                                value={departmentId}
                                onChange={(e) => {
                                    setDepartmentId(e.target.value);
                                    setEqPage(0);
                                }}
                            >
                                <option value="">All Departments</option>
                                {departments.map((d) => (
                                    <option key={d.id} value={d.id}>
                                        {d.name}
                                    </option>
                                ))}
                            </select>
                        </div>
                    )}

                    <div className="fin-filter-group">
                        <label htmlFor="cost-from">From Date</label>
                        <input
                            id="cost-from"
                            type="date"
                            value={fromDate}
                            onChange={(e) => {
                                setFromDate(e.target.value);
                                setEqPage(0);
                            }}
                        />
                    </div>

                    <div className="fin-filter-group">
                        <label htmlFor="cost-to">To Date</label>
                        <input
                            id="cost-to"
                            type="date"
                            value={toDate}
                            onChange={(e) => {
                                setToDate(e.target.value);
                                setEqPage(0);
                            }}
                        />
                    </div>

                    <button
                        type="button"
                        className="fin-btn fin-btn-secondary"
                        style={{ marginTop: "18px" }}
                        onClick={() => {
                            setFromDate("");
                            setToDate("");
                            setDepartmentId("");
                            setSearch("");
                            setEqPage(0);
                        }}
                    >
                        Reset
                    </button>
                </div>

                {activeTab === "equipment" && (
                    <div className="cost-tab-content">
                        <div className="cost-metrics-grid">
                            <div className="cost-metric-card">
                                <div className="cost-metric-icon blue"><Wallet size={21} /></div>
                                <div className="cost-metric-content">
                                    <p>Total Usage Cost</p>
                                    <h2>{money(equipmentSummary?.totalUsageCost)}</h2>
                                    <span>Usage charges only</span>
                                </div>
                            </div>
                            <div className="cost-metric-card">
                                <div className="cost-metric-icon green"><Clock3 size={21} /></div>
                                <div className="cost-metric-content">
                                    <p>Total Usage Hours</p>
                                    <h2>{Number(equipmentSummary?.totalUsageHours || 0).toFixed(2)} hrs</h2>
                                    <span>{equipmentSummary?.totalActualUsageMinutes || 0} recorded minutes</span>
                                </div>
                            </div>
                            <div className="cost-metric-card">
                                <div className="cost-metric-icon purple"><Building2 size={21} /></div>
                                <div className="cost-metric-content">
                                    <p>Internal Usage Cost</p>
                                    <h2>{money(equipmentSummary?.internalUsageCost)}</h2>
                                    <span>External: {money(equipmentSummary?.externalUsageCost)}</span>
                                </div>
                            </div>
                            <div className="cost-metric-card">
                                <div className="cost-metric-icon orange"><Wrench size={21} /></div>
                                <div className="cost-metric-content">
                                    <p>Maintenance Cost (Separate)</p>
                                    <h2>{money(equipmentSummary?.totalMaintenanceCost)}</h2>
                                    <span>From completed work orders</span>
                                </div>
                            </div>
                        </div>

                        <div className="fin-section-card">
                            <div className="fin-section-header">
                                <div>
                                    <h2>Equipment Cost Breakdown Chart</h2>
                                    <p>Usage costs (internal, external, unassigned) displayed separately from work-order maintenance costs</p>
                                </div>
                            </div>

                            {loading ? (
                                <p style={{ color: "#64748b" }}>Loading chart...</p>
                            ) : equipmentRows.length === 0 ? (
                                <p style={{ color: "#64748b" }}>No equipment records available for the selected filters.</p>
                            ) : (
                                <>
                                    <div className="fin-chart-list">
                                        {equipmentRows.slice(0, 8).map((row) => {
                                            const scale = maxEqChartCost > 0 ? 100 / maxEqChartCost : 0;
                                            return (
                                                <div key={row.equipmentId} className="fin-chart-row">
                                                    <div className="fin-chart-label-row">
                                                        <strong>
                                                            {row.equipmentName}
                                                            <small style={{ fontWeight: 400, color: "#64748b" }}>
                                                                {row.assetTag ? ` (${row.assetTag})` : ""}
                                                            </small>
                                                        </strong>
                                                        <span>
                                                            Usage: {money(row.totalUsageCost)} · Maint: {money(row.maintenanceCost)}
                                                        </span>
                                                    </div>
                                                    <div className="fin-bar-track">
                                                        <div
                                                            className="fin-bar-internal"
                                                            style={{ width: `${Number(row.internalUsageCost || 0) * scale}%` }}
                                                            title={`Internal Usage: ${money(row.internalUsageCost)}`}
                                                        />
                                                        <div
                                                            className="fin-bar-external"
                                                            style={{ width: `${Number(row.externalUsageCost || 0) * scale}%` }}
                                                            title={`External Usage: ${money(row.externalUsageCost)}`}
                                                        />
                                                        <div
                                                            className="fin-bar-unassigned"
                                                            style={{ width: `${Number(row.unassignedUsageCost || 0) * scale}%` }}
                                                            title={`Unassigned Usage: ${money(row.unassignedUsageCost)}`}
                                                        />
                                                        <div
                                                            className="fin-bar-maint"
                                                            style={{ width: `${Number(row.maintenanceCost || 0) * scale}%` }}
                                                            title={`Maintenance Cost: ${money(row.maintenanceCost)}`}
                                                        />
                                                    </div>
                                                </div>
                                            );
                                        })}
                                    </div>
                                    <div className="fin-legend">
                                        <span className="fin-legend-item"><span className="fin-legend-dot fin-bar-internal" /> Internal Usage</span>
                                        <span className="fin-legend-item"><span className="fin-legend-dot fin-bar-external" /> External Usage</span>
                                        <span className="fin-legend-item"><span className="fin-legend-dot fin-bar-unassigned" /> Unassigned Usage</span>
                                        <span className="fin-legend-item"><span className="fin-legend-dot fin-bar-maint" /> Maintenance (Work Orders)</span>
                                    </div>
                                </>
                            )}
                        </div>

                        <div className="fin-section-card">
                            <div className="fin-section-header">
                                <div>
                                    <h2>Equipment Cost Details</h2>
                                    <p>{eqTotalElements} equipment assets</p>
                                </div>
                            </div>

                            <div className="fin-table-wrap">
                                <table className="fin-table">
                                    <thead>
                                        <tr>
                                            <th>Equipment</th>
                                            <th>Department</th>
                                            <th>Actual Usage</th>
                                            <th>Internal</th>
                                            <th>External</th>
                                            <th>Usage Cost</th>
                                            <th>Maintenance Cost</th>
                                            <th>Combined Total</th>
                                        </tr>
                                    </thead>
                                    <tbody>
                                        {loading ? (
                                            <tr><td colSpan="8" style={{ textAlign: "center", padding: "24px", color: "#64748b" }}>Loading...</td></tr>
                                        ) : equipmentRows.length === 0 ? (
                                            <tr><td colSpan="8" style={{ textAlign: "center", padding: "24px", color: "#64748b" }}>No equipment cost data found.</td></tr>
                                        ) : (
                                            equipmentRows.map((row) => (
                                                <tr key={row.equipmentId}>
                                                    <td>
                                                        <strong>{row.equipmentName}</strong>
                                                        <small style={{ display: "block", color: "#64748b" }}>{row.assetTag || "—"}</small>
                                                    </td>
                                                    <td>{row.departmentName || "—"}</td>
                                                    <td>{Number(row.usageHours || 0).toFixed(2)} hrs ({row.totalActualUsageMinutes} min)</td>
                                                    <td>{money(row.internalUsageCost)}</td>
                                                    <td>{money(row.externalUsageCost)}</td>
                                                    <td><strong>{money(row.totalUsageCost)}</strong></td>
                                                    <td>{money(row.maintenanceCost)}</td>
                                                    <td><strong>{money(row.combinedCost)}</strong></td>
                                                </tr>
                                            ))
                                        )}
                                    </tbody>
                                </table>
                            </div>

                            {!loading && eqTotalPages > 0 && (
                                <div className="fin-pagination">
                                    <span>Page {eqPage + 1} of {eqTotalPages} · {eqTotalElements} items</span>
                                    <div className="fin-pagination-actions">
                                        <button
                                            className="fin-btn fin-btn-secondary"
                                            disabled={eqPage === 0}
                                            onClick={() => setEqPage((p) => Math.max(0, p - 1))}
                                        >
                                            <ChevronLeft size={16} /> Previous
                                        </button>
                                        <button
                                            className="fin-btn fin-btn-secondary"
                                            disabled={eqPage >= eqTotalPages - 1}
                                            onClick={() => setEqPage((p) => Math.min(eqTotalPages - 1, p + 1))}
                                        >
                                            Next <ChevronRight size={16} />
                                        </button>
                                    </div>
                                </div>
                            )}
                        </div>
                    </div>
                )}

                {activeTab === "department" && (
                    <div className="cost-tab-content">
                        <div className="cost-metrics-grid">
                            <div className="cost-metric-card">
                                <div className="cost-metric-icon blue"><Wallet size={21} /></div>
                                <div className="cost-metric-content">
                                    <p>Total Allocated Cost</p>
                                    <h2>{money(deptResponse?.totalAllocatedCost)}</h2>
                                    <span>Department-attributed usage charges</span>
                                </div>
                            </div>
                            <div className="cost-metric-card">
                                <div className="cost-metric-icon green"><Building2 size={21} /></div>
                                <div className="cost-metric-content">
                                    <p>Internal Usage</p>
                                    <h2>{money(deptResponse?.totalInternalCost)}</h2>
                                    <span>Department member bookings</span>
                                </div>
                            </div>
                            <div className="cost-metric-card">
                                <div className="cost-metric-icon purple"><ArrowLeftRight size={21} /></div>
                                <div className="cost-metric-content">
                                    <p>External Usage</p>
                                    <h2>{money(deptResponse?.totalExternalCost)}</h2>
                                    <span>Inter-institution shared usage</span>
                                </div>
                            </div>
                            <div className="cost-metric-card">
                                <div className="cost-metric-icon orange"><AlertCircle size={21} /></div>
                                <div className="cost-metric-content">
                                    <p>Unallocated Cost</p>
                                    <h2>{money(deptResponse?.totalUnallocatedCost)}</h2>
                                    <span>
                                        {deptResponse?.unallocatedCharges
                                            ? `${deptResponse.unallocatedCharges.numberOfCharges ?? 0} unallocated charges`
                                            : "No unallocated group"}
                                    </span>
                                </div>
                            </div>
                        </div>

                        <div className="fin-section-card">
                            <div className="fin-section-header">
                                <div>
                                    <h2>Department Allocation Distribution</h2>
                                    <p>Cost share across departments based on recorded usage charges</p>
                                </div>
                            </div>

                            {loading ? (
                                <p style={{ color: "#64748b" }}>Loading chart...</p>
                            ) : deptRows.length === 0 ? (
                                <p style={{ color: "#64748b" }}>No department allocation data for this period.</p>
                            ) : (
                                <div className="fin-chart-list">
                                    {deptRows.map((row) => {
                                        const scale = maxDeptChartCost > 0 ? 100 / maxDeptChartCost : 0;
                                        return (
                                            <div key={row.departmentId || row.departmentName} className="fin-chart-row">
                                                <div className="fin-chart-label-row">
                                                    <strong>{row.departmentName}</strong>
                                                    <span>
                                                        {money(row.totalCost)} ({Number(row.percentageShare || 0).toFixed(1)}%)
                                                    </span>
                                                </div>
                                                <div className="fin-bar-track">
                                                    <div
                                                        className="fin-bar-internal"
                                                        style={{ width: `${Number(row.internalCost || 0) * scale}%` }}
                                                        title={`Internal: ${money(row.internalCost)}`}
                                                    />
                                                    <div
                                                        className="fin-bar-external"
                                                        style={{ width: `${Number(row.externalCost || 0) * scale}%` }}
                                                        title={`External: ${money(row.externalCost)}`}
                                                    />
                                                </div>
                                            </div>
                                        );
                                    })}
                                </div>
                            )}
                        </div>

                        <div className="fin-section-card">
                            <div className="fin-section-header">
                                <div>
                                    <h2>Department Breakdown</h2>
                                    <p>Detailed internal, external, and unallocated cost distribution</p>
                                </div>
                            </div>

                            <div className="cost-table-wrapper">
                                <table className="department-cost-table">
                                    <thead>
                                        <tr>
                                            <th>Department</th>
                                            <th>Charges</th>
                                            <th>Usage Hours</th>
                                            <th>Internal Cost</th>
                                            <th>External Cost</th>
                                            <th>Total Cost</th>
                                            <th>Allocation %</th>
                                        </tr>
                                    </thead>
                                    <tbody>
                                        {loading ? (
                                            <tr><td colSpan="7" className="department-empty-row">Loading department breakdown...</td></tr>
                                        ) : deptRows.length === 0 && !deptResponse?.unallocatedCharges ? (
                                            <tr><td colSpan="7" className="department-empty-row">No department cost records found.</td></tr>
                                        ) : (
                                            <>
                                                {deptRows.map((row) => (
                                                    <tr key={row.departmentId}>
                                                        <td><strong>{row.departmentName}</strong></td>
                                                        <td>{row.numberOfCharges ?? 0}</td>
                                                        <td>{Number(row.totalUsageHours || 0).toFixed(2)} hrs</td>
                                                        <td>{money(row.internalCost)}</td>
                                                        <td>{money(row.externalCost)}</td>
                                                        <td><strong>{money(row.totalCost)}</strong></td>
                                                        <td>{Number(row.percentageShare || 0).toFixed(2)}%</td>
                                                    </tr>
                                                ))}
                                                {deptResponse?.unallocatedCharges && (
                                                    <tr style={{ background: "#fffbeb" }}>
                                                        <td><strong>Unallocated Charges</strong></td>
                                                        <td>{deptResponse.unallocatedCharges.numberOfCharges ?? 0}</td>
                                                        <td>{Number(deptResponse.unallocatedCharges.totalUsageHours || 0).toFixed(2)} hrs</td>
                                                        <td>{money(deptResponse.unallocatedCharges.internalCost)}</td>
                                                        <td>{money(deptResponse.unallocatedCharges.externalCost)}</td>
                                                        <td><strong>{money(deptResponse.unallocatedCharges.totalCost)}</strong></td>
                                                        <td>{Number(deptResponse.unallocatedCharges.percentageShare || 0).toFixed(2)}%</td>
                                                    </tr>
                                                )}
                                            </>
                                        )}
                                    </tbody>
                                </table>
                            </div>
                        </div>
                    </div>
                )}
            </div>
        </DashboardLayout>
    );
}

export default CostOverview;
