import { useState, useEffect, useCallback } from "react";
import { Link } from "react-router-dom";
import DashboardLayout from "./dashboards/DashboardLayout";
import api from "./api";
import "./FinancePages.css";
import {
    ReceiptIndianRupee,
    RefreshCw,
    AlertCircle,
    ChevronLeft,
    ChevronRight,
} from "lucide-react";

export default function InstitutionalCharges() {
    const institutionId = sessionStorage.getItem("institutionId");

    const [charges, setCharges] = useState([]);
    const [summary, setSummary] = useState(null);
    const [departments, setDepartments] = useState([]);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState("");

    const [page, setPage] = useState(0);
    const [totalPages, setTotalPages] = useState(0);
    const [totalElements, setTotalElements] = useState(0);

    const [fromDate, setFromDate] = useState("");
    const [toDate, setToDate] = useState("");
    const [departmentId, setDepartmentId] = useState("");
    const [chargeType, setChargeType] = useState("ALL");
    const [chargeStatus, setChargeStatus] = useState("ALL");
    const [search, setSearch] = useState("");

    useEffect(() => {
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
    }, [institutionId]);

    const loadCharges = useCallback(async () => {
        try {
            setLoading(true);
            setError("");

            const params = {};
            if (fromDate) params.fromDate = fromDate;
            if (toDate) params.toDate = toDate;
            if (departmentId) params.departmentId = departmentId;
            if (chargeType !== "ALL") params.chargeType = chargeType;
            if (chargeStatus !== "ALL") params.chargeStatus = chargeStatus;
            if (search.trim()) params.search = search.trim();

            const [listRes, summaryRes] = await Promise.all([
                api.get("/usage-charges/institution", {
                    params: { ...params, page, size: 10, sortBy: "createdAt", sortDir: "desc" },
                }),
                api.get("/usage-charges/institution/summary", { params }),
            ]);

            setCharges(listRes.data?.content || []);
            setTotalPages(listRes.data?.totalPages || 0);
            setTotalElements(listRes.data?.totalElements || 0);
            setSummary(summaryRes.data || null);
        } catch (err) {
            setError(err.response?.data?.message || "Failed to load institutional usage charges.");
        } finally {
            setLoading(false);
        }
    }, [fromDate, toDate, departmentId, chargeType, chargeStatus, search, page]);

    useEffect(() => {
        const timer = setTimeout(() => {
            loadCharges();
        }, 120);
        return () => clearTimeout(timer);
    }, [loadCharges]);

    const money = (v) =>
        new Intl.NumberFormat("en-IN", {
            style: "currency",
            currency: summary?.currency || "INR",
            maximumFractionDigits: 2,
        }).format(Number(v || 0));

    const resetFilters = () => {
        setFromDate("");
        setToDate("");
        setDepartmentId("");
        setChargeType("ALL");
        setChargeStatus("ALL");
        setSearch("");
        setPage(0);
    };

    const statusBadgeClass = (st) => {
        if (st === "PAID") return "fin-badge fin-badge-emerald";
        if (st === "INVOICED") return "fin-badge fin-badge-indigo";
        if (st === "PENDING") return "fin-badge fin-badge-amber";
        return "fin-badge fin-badge-slate";
    };

    return (
        <DashboardLayout title="Institutional Usage Charges">
            <div>
                <div className="fin-section-header">
                    <div>
                        <h1 style={{ margin: 0, fontSize: "24px", color: "#0f172a" }}>
                            Institutional Usage Charges
                        </h1>
                        <p>
                            Review billable usage charges generated for equipment owned by your institution.
                        </p>
                    </div>
                    <button
                        className="fin-btn fin-btn-secondary"
                        onClick={loadCharges}
                        disabled={loading}
                    >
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

                <div className="fin-grid-4">
                    <div className="fin-kpi-card">
                        <small>Total Filtered Charges</small>
                        <strong>{money(summary?.totalAmount)}</strong>
                        <span>{summary?.totalRecords ?? totalElements} charge records</span>
                    </div>
                    <div className="fin-kpi-card">
                        <small>Pending Billing</small>
                        <strong>{money(summary?.pendingAmount)}</strong>
                        <span>Eligible for invoice generation</span>
                    </div>
                    <div className="fin-kpi-card">
                        <small>Invoiced (Unpaid)</small>
                        <strong>{money(summary?.invoicedAmount)}</strong>
                        <span>Linked to issued invoices</span>
                    </div>
                    <div className="fin-kpi-card">
                        <small>Collected (Paid)</small>
                        <strong>{money(summary?.paidAmount)}</strong>
                        <span>
                            Internal: {money(summary?.byChargeType?.INTERNAL?.totalAmount)} · External: {money(summary?.byChargeType?.EXTERNAL?.totalAmount)}
                        </span>
                    </div>
                </div>

                <div className="fin-filter-bar">
                    <div className="fin-filter-group fin-search-grow">
                        <label htmlFor="inst-charge-search">Search</label>
                        <input
                            id="inst-charge-search"
                            type="text"
                            placeholder="User, equipment, asset tag, department..."
                            value={search}
                            onChange={(e) => {
                                setSearch(e.target.value);
                                setPage(0);
                            }}
                        />
                    </div>

                    <div className="fin-filter-group">
                        <label htmlFor="inst-charge-dept">Department</label>
                        <select
                            id="inst-charge-dept"
                            value={departmentId}
                            onChange={(e) => {
                                setDepartmentId(e.target.value);
                                setPage(0);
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

                    <div className="fin-filter-group">
                        <label htmlFor="inst-charge-type">Type</label>
                        <select
                            id="inst-charge-type"
                            value={chargeType}
                            onChange={(e) => {
                                setChargeType(e.target.value);
                                setPage(0);
                            }}
                        >
                            <option value="ALL">All Types</option>
                            <option value="INTERNAL">Internal</option>
                            <option value="EXTERNAL">External</option>
                            <option value="UNASSIGNED">Unassigned</option>
                        </select>
                    </div>

                    <div className="fin-filter-group">
                        <label htmlFor="inst-charge-status">Status</label>
                        <select
                            id="inst-charge-status"
                            value={chargeStatus}
                            onChange={(e) => {
                                setChargeStatus(e.target.value);
                                setPage(0);
                            }}
                        >
                            <option value="ALL">All Statuses</option>
                            <option value="PENDING">Pending</option>
                            <option value="INVOICED">Invoiced</option>
                            <option value="PAID">Paid</option>
                            <option value="CANCELLED">Cancelled</option>
                        </select>
                    </div>

                    <div className="fin-filter-group">
                        <label htmlFor="inst-charge-from">From</label>
                        <input
                            id="inst-charge-from"
                            type="date"
                            value={fromDate}
                            onChange={(e) => {
                                setFromDate(e.target.value);
                                setPage(0);
                            }}
                        />
                    </div>

                    <div className="fin-filter-group">
                        <label htmlFor="inst-charge-to">To</label>
                        <input
                            id="inst-charge-to"
                            type="date"
                            value={toDate}
                            onChange={(e) => {
                                setToDate(e.target.value);
                                setPage(0);
                            }}
                        />
                    </div>

                    <button
                        type="button"
                        className="fin-btn fin-btn-secondary"
                        onClick={resetFilters}
                        style={{ marginTop: "18px" }}
                    >
                        Reset
                    </button>
                </div>

                <div className="fin-section-card">
                    <div className="fin-table-wrap">
                        <table className="fin-table">
                            <thead>
                                <tr>
                                    <th>Date</th>
                                    <th>User</th>
                                    <th>Equipment</th>
                                    <th>Department / User Inst.</th>
                                    <th>Actual Usage</th>
                                    <th>Rate</th>
                                    <th>Amount</th>
                                    <th>Type</th>
                                    <th>Status</th>
                                    <th>Invoice</th>
                                </tr>
                            </thead>
                            <tbody>
                                {loading ? (
                                    <tr>
                                        <td colSpan="10" style={{ textAlign: "center", padding: "28px", color: "#64748b" }}>
                                            Loading charges...
                                        </td>
                                    </tr>
                                ) : charges.length === 0 ? (
                                    <tr>
                                        <td colSpan="10" style={{ textAlign: "center", padding: "32px", color: "#64748b" }}>
                                            <ReceiptIndianRupee size={28} style={{ marginBottom: "8px", opacity: 0.5 }} />
                                            <div>No institutional usage charges match these filters.</div>
                                        </td>
                                    </tr>
                                ) : (
                                    charges.map((ch) => (
                                        <tr key={ch.id}>
                                            <td>{ch.chargeDate || (ch.createdAt ? ch.createdAt.slice(0, 10) : "—")}</td>
                                            <td>{ch.userName || "—"}</td>
                                            <td>
                                                <strong>{ch.equipmentName}</strong>
                                                <small style={{ display: "block", color: "#64748b" }}>
                                                    {ch.assetTag || `Booking #${ch.bookingId}`}
                                                </small>
                                            </td>
                                            <td>
                                                {ch.chargeType === "EXTERNAL"
                                                    ? ch.userInstitutionName || "External Institution"
                                                    : ch.departmentName || "Unassigned"}
                                            </td>
                                            <td>
                                                {ch.actualUsageMinutes ?? 0} min
                                                <small style={{ display: "block", color: "#64748b" }}>
                                                    {(Number(ch.actualUsageMinutes || 0) / 60).toFixed(2)} hrs
                                                </small>
                                            </td>
                                            <td>{money(ch.hourlyRate)}/hr</td>
                                            <td><strong>{money(ch.amount)}</strong></td>
                                            <td>
                                                <span className="fin-badge fin-badge-slate">{ch.chargeType}</span>
                                            </td>
                                            <td>
                                                <span className={statusBadgeClass(ch.chargeStatus)}>
                                                    {ch.chargeStatus}
                                                </span>
                                            </td>
                                            <td>
                                                {ch.invoiceId ? (
                                                    <Link to={`/invoices/${ch.invoiceId}`} style={{ color: "#4f46e5", fontWeight: 600 }}>
                                                        {ch.invoiceNumber}
                                                    </Link>
                                                ) : (
                                                    "—"
                                                )}
                                            </td>
                                        </tr>
                                    ))
                                )}
                            </tbody>
                        </table>
                    </div>

                    {!loading && totalPages > 0 && (
                        <div className="fin-pagination">
                            <span>
                                Page {page + 1} of {totalPages} · {totalElements} records
                            </span>
                            <div className="fin-pagination-actions">
                                <button
                                    className="fin-btn fin-btn-secondary"
                                    onClick={() => setPage((p) => Math.max(0, p - 1))}
                                    disabled={page === 0}
                                >
                                    <ChevronLeft size={16} /> Previous
                                </button>
                                <button
                                    className="fin-btn fin-btn-secondary"
                                    onClick={() => setPage((p) => Math.min(totalPages - 1, p + 1))}
                                    disabled={page >= totalPages - 1}
                                >
                                    Next <ChevronRight size={16} />
                                </button>
                            </div>
                        </div>
                    )}
                </div>
            </div>
        </DashboardLayout>
    );
}
