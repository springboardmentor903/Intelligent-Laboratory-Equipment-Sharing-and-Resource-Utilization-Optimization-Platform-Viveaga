import { useState, useEffect, useCallback } from "react";
import { Link } from "react-router-dom";
import DashboardLayout from "./dashboards/DashboardLayout";
import api from "./api";
import "./FinancePages.css";
import {
    RefreshCw,
    AlertCircle,
    ArrowRight,
} from "lucide-react";

export default function FinancialSummary() {
    const [summary, setSummary] = useState(null);
    const [fromDate, setFromDate] = useState("");
    const [toDate, setToDate] = useState("");
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState("");

    const loadSummary = useCallback(async () => {
        try {
            setLoading(true);
            setError("");
            const params = {};
            if (fromDate) params.fromDate = fromDate;
            if (toDate) params.toDate = toDate;
            const res = await api.get("/financial-summary", { params });
            setSummary(res.data || null);
        } catch (err) {
            setError(err.response?.data?.message || "Failed to load financial summary.");
        } finally {
            setLoading(false);
        }
    }, [fromDate, toDate]);

    useEffect(() => {
        const timer = setTimeout(() => {
            loadSummary();
        }, 120);
        return () => clearTimeout(timer);
    }, [loadSummary]);

    const currency = summary?.currency || "INR";
    const money = (v) =>
        new Intl.NumberFormat("en-IN", {
            style: "currency",
            currency,
            maximumFractionDigits: 2,
        }).format(Number(v || 0));

    const totalCostMix =
        Number(summary?.totalUsageCost || 0) + Number(summary?.totalMaintenanceCost || 0);
    const usagePct = totalCostMix > 0
        ? (Number(summary?.totalUsageCost || 0) / totalCostMix) * 100
        : 0;
    const maintPct = totalCostMix > 0
        ? (Number(summary?.totalMaintenanceCost || 0) / totalCostMix) * 100
        : 0;

    return (
        <DashboardLayout title="Financial Summary">
            <div>
                <div className="fin-section-header">
                    <div>
                        <h1 style={{ margin: 0, fontSize: "24px", color: "#0f172a" }}>
                            Institutional Financial Summary
                        </h1>
                        <p>
                            {summary?.institutionName
                                ? `${summary.institutionName} · Receivable, payable, unbilled charges, and operational costs`
                                : "Consolidated financial overview across invoices, pending charges, usage cost, and maintenance cost"}
                        </p>
                    </div>
                    <button className="fin-btn fin-btn-secondary" onClick={loadSummary} disabled={loading}>
                        <RefreshCw size={16} /> Refresh
                    </button>
                </div>

                {error && (
                    <div className="fin-banner-error">
                        <AlertCircle size={18} />
                        <span>{error}</span>
                    </div>
                )}

                <div className="fin-filter-bar">
                    <div className="fin-filter-group">
                        <label htmlFor="fs-from">From Date</label>
                        <input
                            id="fs-from"
                            type="date"
                            value={fromDate}
                            onChange={(e) => setFromDate(e.target.value)}
                        />
                    </div>
                    <div className="fin-filter-group">
                        <label htmlFor="fs-to">To Date</label>
                        <input
                            id="fs-to"
                            type="date"
                            value={toDate}
                            onChange={(e) => setToDate(e.target.value)}
                        />
                    </div>
                    <button
                        type="button"
                        className="fin-btn fin-btn-secondary"
                        style={{ marginTop: "18px" }}
                        onClick={() => {
                            setFromDate("");
                            setToDate("");
                        }}
                    >
                        Clear Period
                    </button>
                </div>

                {loading ? (
                    <div className="fin-section-card" style={{ textAlign: "center", padding: "32px", color: "#64748b" }}>
                        Loading financial summary...
                    </div>
                ) : summary && (
                    <>
                        <div className="fin-section-card">
                            <div className="fin-section-header">
                                <div>
                                    <h2>Issued Invoices (Receivable)</h2>
                                    <p>Internal chargebacks and external billing issued by your institution</p>
                                </div>
                                <Link to="/invoices" className="fin-btn fin-btn-secondary">
                                    Manage Invoices <ArrowRight size={15} />
                                </Link>
                            </div>
                            <div className="fin-grid-4" style={{ marginBottom: 0 }}>
                                <div className="fin-kpi-card">
                                    <small>Total Billed (Issued + Paid)</small>
                                    <strong>{money(summary.issuedBilledTotal)}</strong>
                                    <span>Drafts unissued: {money(summary.issuedDraftTotal)} ({summary.draftInvoices})</span>
                                </div>
                                <div className="fin-kpi-card">
                                    <small>Collected (Paid)</small>
                                    <strong>{money(summary.issuedPaidTotal)}</strong>
                                    <span>{summary.paidInvoices} paid invoices</span>
                                </div>
                                <div className="fin-kpi-card">
                                    <small>Outstanding (Pending)</small>
                                    <strong>{money(summary.issuedPendingTotal)}</strong>
                                    <span>{summary.pendingInvoices} issued invoices</span>
                                </div>
                                <div className="fin-kpi-card">
                                    <small>Overdue Receivable</small>
                                    <strong style={{ color: Number(summary.issuedOverdueTotal) > 0 ? "#dc2626" : "#0f172a" }}>
                                        {money(summary.issuedOverdueTotal)}
                                    </strong>
                                    <span>{summary.overdueInvoices} overdue issued invoices</span>
                                </div>
                            </div>
                        </div>

                        <div className="fin-section-card">
                            <div className="fin-section-header">
                                <div>
                                    <h2>Received External Invoices (Payable)</h2>
                                    <p>External equipment sharing invoices billed to your institution (never double-counted with issued revenue)</p>
                                </div>
                            </div>
                            <div className="fin-grid-4" style={{ marginBottom: 0 }}>
                                <div className="fin-kpi-card">
                                    <small>Total Payable Billed</small>
                                    <strong>{money(summary.receivedPayableTotal)}</strong>
                                    <span>{summary.receivedInvoicesCount} external invoices</span>
                                </div>
                                <div className="fin-kpi-card">
                                    <small>Payable Settled (Paid)</small>
                                    <strong>{money(summary.receivedPaidTotal)}</strong>
                                    <span>Completed settlements</span>
                                </div>
                                <div className="fin-kpi-card">
                                    <small>Payable Outstanding</small>
                                    <strong>{money(summary.receivedPendingTotal)}</strong>
                                    <span>Due to partner institutions</span>
                                </div>
                                <div className="fin-kpi-card">
                                    <small>Payable Overdue</small>
                                    <strong style={{ color: Number(summary.receivedOverdueTotal) > 0 ? "#dc2626" : "#0f172a" }}>
                                        {money(summary.receivedOverdueTotal)}
                                    </strong>
                                    <span>Past due date</span>
                                </div>
                            </div>
                        </div>

                        <div className="fin-grid-4">
                            <div className="fin-kpi-card">
                                <small>Unbilled Pending Charges</small>
                                <strong>{money(summary.pendingUsageChargesAmount)}</strong>
                                <span>
                                    Internal: {money(summary.pendingInternalChargesAmount)} · External: {money(summary.pendingExternalChargesAmount)}
                                </span>
                            </div>
                            <div className="fin-kpi-card">
                                <small>Unassigned Usage Cost</small>
                                <strong>{money(summary.unassignedChargesAmount)}</strong>
                                <span>Excluded from automatic invoice generation</span>
                            </div>
                            <div className="fin-kpi-card">
                                <small>Total Equipment Usage Cost</small>
                                <strong>{money(summary.totalUsageCost)}</strong>
                                <span>Calculated from recorded minutes &amp; rate snapshots</span>
                            </div>
                            <div className="fin-kpi-card">
                                <small>Total Maintenance Cost (Separate)</small>
                                <strong>{money(summary.totalMaintenanceCost)}</strong>
                                <span>Work order actual costs (tracked separately)</span>
                            </div>
                        </div>

                        <div className="fin-section-card">
                            <div className="fin-section-header">
                                <div>
                                    <h2>Usage Cost vs Maintenance Cost Comparison</h2>
                                    <p>Operational usage charges compared alongside work order maintenance costs</p>
                                </div>
                                <Link to="/cost-overview" className="fin-btn fin-btn-secondary">
                                    View Cost Breakdown <ArrowRight size={15} />
                                </Link>
                            </div>
                            <div className="fin-bar-track" style={{ height: "16px" }}>
                                <div
                                    className="fin-bar-internal"
                                    style={{ width: `${usagePct}%` }}
                                    title={`Usage Cost: ${money(summary.totalUsageCost)}`}
                                />
                                <div
                                    className="fin-bar-maint"
                                    style={{ width: `${maintPct}%` }}
                                    title={`Maintenance Cost: ${money(summary.totalMaintenanceCost)}`}
                                />
                            </div>
                            <div className="fin-legend">
                                <span className="fin-legend-item">
                                    <span className="fin-legend-dot fin-bar-internal" /> Usage Cost: {money(summary.totalUsageCost)} ({usagePct.toFixed(1)}%)
                                </span>
                                <span className="fin-legend-item">
                                    <span className="fin-legend-dot fin-bar-maint" /> Maintenance Cost: {money(summary.totalMaintenanceCost)} ({maintPct.toFixed(1)}%)
                                </span>
                            </div>
                        </div>
                    </>
                )}
            </div>
        </DashboardLayout>
    );
}
