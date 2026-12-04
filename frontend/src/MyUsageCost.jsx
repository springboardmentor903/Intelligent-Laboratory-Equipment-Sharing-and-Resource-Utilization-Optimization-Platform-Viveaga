import { useState, useEffect, useCallback } from "react";
import DashboardLayout from "./dashboards/DashboardLayout";
import "./MyUsageCost.css";
import "./FinancePages.css";
import {
    Clock,
    Wallet,
    Activity,
    RefreshCw,
    ChevronLeft,
    ChevronRight,
    AlertCircle,
} from "lucide-react";
import api from "./api";

function MyUsageCost() {
    const [charges, setCharges] = useState([]);
    const [summary, setSummary] = useState(null);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState("");

    const [page, setPage] = useState(0);
    const [totalPages, setTotalPages] = useState(0);
    const [totalElements, setTotalElements] = useState(0);

    const [chargeType, setChargeType] = useState("ALL");
    const [chargeStatus, setChargeStatus] = useState("ALL");
    const [fromDate, setFromDate] = useState("");
    const [toDate, setToDate] = useState("");
    const [search, setSearch] = useState("");

    const fetchCharges = useCallback(async () => {
        try {
            setLoading(true);
            setError("");

            const commonParams = {};
            if (chargeType !== "ALL") commonParams.chargeType = chargeType;
            if (chargeStatus !== "ALL") commonParams.chargeStatus = chargeStatus;
            if (fromDate) commonParams.fromDate = fromDate;
            if (toDate) commonParams.toDate = toDate;
            if (search.trim()) commonParams.search = search.trim();

            const [listRes, summaryRes] = await Promise.all([
                api.get("/usage-charges/my", {
                    params: {
                        ...commonParams,
                        page,
                        size: 10,
                        sortBy: "createdAt",
                        sortDir: "desc",
                    },
                }),
                api.get("/usage-charges/my/summary", {
                    params: commonParams,
                }),
            ]);

            const data = listRes.data || {};
            setCharges(data.content || []);
            setTotalPages(data.totalPages || 0);
            setTotalElements(data.totalElements || 0);
            setSummary(summaryRes.data || null);
        } catch (err) {
            console.error("Usage charges loading error:", err);
            setError(
                err.response?.data?.message ||
                "Unable to load your usage costs."
            );
        } finally {
            setLoading(false);
        }
    }, [page, chargeType, chargeStatus, fromDate, toDate, search]);

    useEffect(() => {
        const timer = setTimeout(() => {
            fetchCharges();
        }, 120);
        return () => clearTimeout(timer);
    }, [fetchCharges]);

    const handleFilterReset = () => {
        setChargeType("ALL");
        setChargeStatus("ALL");
        setFromDate("");
        setToDate("");
        setSearch("");
        setPage(0);
    };

    const formatCurrency = (amount) =>
        new Intl.NumberFormat("en-IN", {
            style: "currency",
            currency: summary?.currency || "INR",
            maximumFractionDigits: 2,
        }).format(Number(amount || 0));

    const formatDate = (date) => {
        if (!date) return "—";
        return new Date(date).toLocaleString("en-IN", {
            dateStyle: "medium",
            timeStyle: "short",
        });
    };

    const getStatusClass = (status) => {
        switch (status) {
            case "PAID":
                return "charge-status paid";
            case "INVOICED":
                return "charge-status invoiced";
            case "PENDING":
                return "charge-status pending";
            case "CANCELLED":
                return "charge-status cancelled";
            default:
                return "charge-status";
        }
    };

    return (
        <DashboardLayout title="My Usage Cost">
            <div className="usage-cost-page">
                <div className="usage-cost-header">
                    <div>
                        <h1>My Usage Cost</h1>
                        <p>
                            Track your laboratory equipment usage based on actual recorded minutes and snapshot billing rates.
                        </p>
                    </div>

                    <button
                        className="usage-refresh-btn"
                        onClick={fetchCharges}
                        disabled={loading}
                    >
                        <RefreshCw size={17} />
                        {loading ? "Loading..." : "Refresh"}
                    </button>
                </div>

                {error && (
                    <div className="fin-banner-error">
                        <AlertCircle size={18} />
                        <span>{error}</span>
                    </div>
                )}

                <div className="usage-summary-grid">
                    <div className="usage-summary-card">
                        <div className="usage-card-icon cost-icon">
                            <Wallet size={22} />
                        </div>
                        <div>
                            <p>Total Usage Cost</p>
                            <h2>{formatCurrency(summary?.totalAmount)}</h2>
                            <span>Across all matching records</span>
                        </div>
                    </div>

                    <div className="usage-summary-card">
                        <div className="usage-card-icon hours-icon">
                            <Clock size={22} />
                        </div>
                        <div>
                            <p>Total Usage Time</p>
                            <h2>{Number(summary?.totalUsageHours || 0).toFixed(2)} hrs</h2>
                            <span>{summary?.totalUsageMinutes || 0} actual minutes</span>
                        </div>
                    </div>

                    <div className="usage-summary-card">
                        <div className="usage-card-icon records-icon">
                            <Activity size={22} />
                        </div>
                        <div>
                            <p>Total Records</p>
                            <h2>{summary?.totalRecords ?? totalElements}</h2>
                            <span>
                                Pending: {formatCurrency(summary?.pendingAmount)} · Paid: {formatCurrency(summary?.paidAmount)}
                            </span>
                        </div>
                    </div>
                </div>

                <div className="fin-filter-bar">
                    <div className="fin-filter-group fin-search-grow">
                        <label htmlFor="my-usage-search">Search Equipment</label>
                        <input
                            id="my-usage-search"
                            type="text"
                            placeholder="Equipment name, asset tag, department..."
                            value={search}
                            onChange={(e) => {
                                setSearch(e.target.value);
                                setPage(0);
                            }}
                        />
                    </div>

                    <div className="fin-filter-group">
                        <label htmlFor="my-usage-from">From Date</label>
                        <input
                            id="my-usage-from"
                            type="date"
                            value={fromDate}
                            onChange={(e) => {
                                setFromDate(e.target.value);
                                setPage(0);
                            }}
                        />
                    </div>

                    <div className="fin-filter-group">
                        <label htmlFor="my-usage-to">To Date</label>
                        <input
                            id="my-usage-to"
                            type="date"
                            value={toDate}
                            onChange={(e) => {
                                setToDate(e.target.value);
                                setPage(0);
                            }}
                        />
                    </div>

                    <div className="fin-filter-group">
                        <label htmlFor="my-usage-type">Charge Type</label>
                        <select
                            id="my-usage-type"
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
                        <label htmlFor="my-usage-status">Status</label>
                        <select
                            id="my-usage-status"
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

                    <button
                        type="button"
                        className="fin-btn fin-btn-secondary"
                        onClick={handleFilterReset}
                        style={{ marginTop: "18px" }}
                    >
                        Reset
                    </button>
                </div>

                <div className="fin-section-card">
                    {loading ? (
                        <div style={{ padding: "28px", textAlign: "center", color: "#64748b" }}>
                            Loading usage charges...
                        </div>
                    ) : charges.length === 0 ? (
                        <div style={{ padding: "32px", textAlign: "center", color: "#64748b" }}>
                            No usage charges match the selected filters.
                        </div>
                    ) : (
                        <div className="usage-table-scroll">
                            <table className="usage-cost-table">
                                <thead>
                                    <tr>
                                        <th>Equipment</th>
                                        <th>Date</th>
                                        <th>Actual Usage</th>
                                        <th>Rate Snapshot</th>
                                        <th>Amount</th>
                                        <th>Type</th>
                                        <th>Status</th>
                                        <th>Invoice</th>
                                    </tr>
                                </thead>
                                <tbody>
                                    {charges.map((charge) => (
                                        <tr key={charge.id}>
                                            <td>
                                                <div className="usage-equipment-name">
                                                    {charge.equipmentName || "Equipment"}
                                                </div>
                                                <small>
                                                    {charge.assetTag ? `${charge.assetTag} · ` : ""}
                                                    Booking #{charge.bookingId}
                                                </small>
                                            </td>
                                            <td>{charge.chargeDate || formatDate(charge.createdAt)}</td>
                                            <td>
                                                {Number(charge.actualUsageMinutes || 0)} min
                                                <small style={{ display: "block", color: "#64748b" }}>
                                                    {(Number(charge.actualUsageMinutes || 0) / 60).toFixed(2)} hrs
                                                </small>
                                            </td>
                                            <td>
                                                {formatCurrency(charge.hourlyRate)}
                                                <small>/hr</small>
                                            </td>
                                            <td className="usage-amount">{formatCurrency(charge.amount)}</td>
                                            <td>
                                                <span className={`charge-type ${charge.chargeType?.toLowerCase()}`}>
                                                    {charge.chargeType || "—"}
                                                </span>
                                            </td>
                                            <td>
                                                <span className={getStatusClass(charge.chargeStatus)}>
                                                    {charge.chargeStatus || "—"}
                                                </span>
                                            </td>
                                            <td>{charge.invoiceNumber || "—"}</td>
                                        </tr>
                                    ))}
                                </tbody>
                            </table>
                        </div>
                    )}

                    {!loading && totalPages > 0 && (
                        <div className="usage-pagination">
                            <span>
                                Page {page + 1} of {totalPages} · {totalElements} records
                            </span>

                            <div className="usage-pagination-buttons">
                                <button
                                    onClick={() => setPage((p) => Math.max(0, p - 1))}
                                    disabled={page === 0 || loading}
                                >
                                    <ChevronLeft size={18} />
                                    Previous
                                </button>

                                <button
                                    onClick={() => setPage((p) => Math.min(totalPages - 1, p + 1))}
                                    disabled={page >= totalPages - 1 || loading}
                                >
                                    Next
                                    <ChevronRight size={18} />
                                </button>
                            </div>
                        </div>
                    )}
                </div>
            </div>
        </DashboardLayout>
    );
}

export default MyUsageCost;
