import { useState, useEffect, useCallback } from "react";
import { useNavigate } from "react-router-dom";
import DashboardLayout from "../dashboards/DashboardLayout";
import api from "../api";
import "./InvoiceManagement.css";
import "../FinancePages.css";
import {
    Search,
    FileText,
    IndianRupee,
    Clock,
    CheckCircle,
    AlertCircle,
    Eye,
    Plus,
    RefreshCw,
    X,
    Receipt,
    ChevronLeft,
    ChevronRight,
} from "lucide-react";

const money = (value, currency = "INR") =>
    Number(value || 0).toLocaleString("en-IN", {
        style: "currency",
        currency,
        maximumFractionDigits: 2,
    });

const dateFormat = (value) => {
    if (!value) return "—";
    return new Date(value).toLocaleDateString("en-IN");
};

const statusClass = (status) =>
    String(status || "UNKNOWN").toLowerCase().replaceAll("_", "-");

export default function InvoiceManagement() {
    const navigate = useNavigate();
    const role = sessionStorage.getItem("userRole");
    const isInstitutionAdmin = role === "INSTITUTION_ADMINISTRATOR";
    const institutionId = sessionStorage.getItem("institutionId");

    const [activeTab, setActiveTab] = useState(isInstitutionAdmin ? "ISSUED" : "ALL");
    const [invoices, setInvoices] = useState([]);
    const [summary, setSummary] = useState(null);
    const [financeConfig, setFinanceConfig] = useState(null);

    const [departments, setDepartments] = useState([]);
    const [institutions, setInstitutions] = useState([]);

    const [loading, setLoading] = useState(true);
    const [refreshing, setRefreshing] = useState(false);
    const [search, setSearch] = useState("");
    const [statusFilter, setStatusFilter] = useState("ALL");
    const [typeFilter, setTypeFilter] = useState("ALL");

    const [page, setPage] = useState(0);
    const [totalPages, setTotalPages] = useState(0);
    const [totalElements, setTotalElements] = useState(0);

    const [showGenerate, setShowGenerate] = useState(false);
    const [form, setForm] = useState({
        invoiceType: "INTERNAL",
        receiverInstitutionId: "",
        departmentId: "",
        periodStart: "",
        periodEnd: "",
        dueDate: "",
        taxRate: "0",
    });
    const [preview, setPreview] = useState(null);
    const [previewLoading, setPreviewLoading] = useState(false);
    const [generating, setGenerating] = useState(false);

    const [error, setError] = useState("");
    const [success, setSuccess] = useState("");

    useEffect(() => {
        if (!isInstitutionAdmin) return;
        const loadMetadata = async () => {
            try {
                const [cfgRes, deptRes, instRes] = await Promise.all([
                    api.get("/finance/config"),
                    api.get("/departments"),
                    api.get("/institutions"),
                ]);
                const cfg = cfgRes.data || null;
                setFinanceConfig(cfg);
                if (cfg) {
                    const defaultDue = new Date();
                    defaultDue.setDate(defaultDue.getDate() + Number(cfg.defaultDueDays || 30));
                    const dueIso = defaultDue.toISOString().slice(0, 10);
                    setForm((prev) => ({
                        ...prev,
                        taxRate: String(cfg.defaultTaxRate ?? "0"),
                        dueDate: prev.dueDate || dueIso,
                    }));
                }

                const deptList = Array.isArray(deptRes.data) ? deptRes.data : [];
                setDepartments(
                    institutionId
                        ? deptList.filter((d) => String(d.institutionId) === String(institutionId))
                        : deptList
                );

                const instList = Array.isArray(instRes.data) ? instRes.data : [];
                setInstitutions(
                    institutionId
                        ? instList.filter((i) => String(i.id) !== String(institutionId))
                        : instList
                );
            } catch (err) {
                console.error("Failed to load invoice metadata:", err);
            }
        };
        loadMetadata();
    }, [isInstitutionAdmin, institutionId]);

    const loadData = useCallback(async (silent = false) => {
        if (silent) setRefreshing(true);
        else setLoading(true);
        setError("");

        try {
            let endpoint = "/invoices";
            const params = {
                page,
                size: 10,
                sortBy: "createdAt",
                sortDir: "desc",
            };
            if (search.trim()) params.search = search.trim();

            if (isInstitutionAdmin) {
                if (activeTab === "ISSUED") {
                    endpoint = "/invoices/issued";
                    if (statusFilter !== "ALL") params.status = statusFilter;
                    if (typeFilter !== "ALL") params.invoiceType = typeFilter;
                } else if (activeTab === "RECEIVED") {
                    endpoint = "/invoices/received";
                    if (statusFilter !== "ALL") params.status = statusFilter;
                } else if (activeTab === "DRAFTS") {
                    endpoint = "/invoices/drafts";
                    if (typeFilter !== "ALL") params.invoiceType = typeFilter;
                } else {
                    endpoint = "/invoices";
                    if (statusFilter !== "ALL") params.status = statusFilter;
                    if (typeFilter !== "ALL") params.invoiceType = typeFilter;
                }

                const [invRes, sumRes] = await Promise.all([
                    api.get(endpoint, { params }),
                    api.get("/invoices/summary"),
                ]);
                setInvoices(invRes.data?.content || []);
                setTotalPages(invRes.data?.totalPages || 0);
                setTotalElements(invRes.data?.totalElements || 0);
                setSummary(sumRes.data || null);
            } else {
                if (statusFilter !== "ALL") params.status = statusFilter;
                const invRes = await api.get("/invoices", { params });
                setInvoices(invRes.data?.content || []);
                setTotalPages(invRes.data?.totalPages || 0);
                setTotalElements(invRes.data?.totalElements || 0);
                setSummary(null);
            }
        } catch (err) {
            setError(
                err.response?.data?.message ||
                "Unable to load invoice records."
            );
        } finally {
            setLoading(false);
            setRefreshing(false);
        }
    }, [activeTab, page, search, statusFilter, typeFilter, isInstitutionAdmin]);

    useEffect(() => {
        const timer = setTimeout(() => {
            loadData();
        }, 120);
        return () => clearTimeout(timer);
    }, [loadData]);

    const updateForm = (field, value) => {
        setPreview(null);
        setForm((prev) => ({
            ...prev,
            [field]: value,
            ...(field === "invoiceType"
                ? { receiverInstitutionId: "", departmentId: "" }
                : {}),
        }));
    };

    const runPreview = async () => {
        if (!form.periodStart || !form.periodEnd) {
            setError("Select billing period start and end dates to preview charges.");
            return;
        }
        if (form.invoiceType === "INTERNAL" && !form.departmentId) {
            setError("Select a department to preview internal charges.");
            return;
        }
        if (form.invoiceType === "EXTERNAL" && !form.receiverInstitutionId) {
            setError("Select a receiver institution to preview external charges.");
            return;
        }

        try {
            setPreviewLoading(true);
            setError("");
            const res = await api.get("/invoices/preview", {
                params: {
                    invoiceType: form.invoiceType,
                    receiverInstitutionId:
                        form.invoiceType === "EXTERNAL" ? Number(form.receiverInstitutionId) : undefined,
                    departmentId:
                        form.invoiceType === "INTERNAL" ? Number(form.departmentId) : undefined,
                    periodStart: form.periodStart,
                    periodEnd: form.periodEnd,
                    taxRate: form.taxRate !== "" ? Number(form.taxRate) : undefined,
                },
            });
            setPreview(res.data);
        } catch (err) {
            setPreview(null);
            setError(err.response?.data?.message || "Failed to preview eligible charges.");
        } finally {
            setPreviewLoading(false);
        }
    };

    const generateInvoice = async (e) => {
        e.preventDefault();
        setGenerating(true);
        setError("");
        setSuccess("");

        try {
            const payload = {
                invoiceType: form.invoiceType,
                receiverInstitutionId:
                    form.invoiceType === "EXTERNAL" ? Number(form.receiverInstitutionId) : null,
                departmentId:
                    form.invoiceType === "INTERNAL" ? Number(form.departmentId) : null,
                periodStart: form.periodStart,
                periodEnd: form.periodEnd,
                dueDate: form.dueDate || null,
                taxRate: form.taxRate !== "" ? Number(form.taxRate) : 0,
            };

            const res = await api.post("/invoices/generate", payload);
            setShowGenerate(false);
            setPreview(null);
            setSuccess(`Draft invoice ${res.data.invoiceNumber} created with ${res.data.chargeCount} charge(s).`);
            navigate(`/invoices/${res.data.id}`);
        } catch (err) {
            setError(err.response?.data?.message || "Failed to generate draft invoice.");
        } finally {
            setGenerating(false);
        }
    };

    return (
        <DashboardLayout title="Invoices">
            <div className="invoice-page">
                <div className="invoice-header">
                    <div>
                        <h1>Invoice Management</h1>
                        <p>
                            {isInstitutionAdmin
                                ? "Generate, review, issue, and track internal department and external institutional invoices"
                                : "View internal billing invoices issued for your department"}
                        </p>
                    </div>
                    <div className="invoice-header-actions">
                        <button
                            className="iv-btn iv-btn-secondary"
                            onClick={() => loadData(true)}
                            disabled={refreshing || loading}
                        >
                            <RefreshCw size={16} className={refreshing ? "iv-spin" : ""} />
                            Refresh
                        </button>
                        {isInstitutionAdmin && (
                            <button
                                className="iv-btn iv-btn-primary"
                                onClick={() => {
                                    setError("");
                                    setSuccess("");
                                    setPreview(null);
                                    setShowGenerate(true);
                                }}
                            >
                                <Plus size={17} />
                                Generate Draft Invoice
                            </button>
                        )}
                    </div>
                </div>

                {error && (
                    <div className="iv-alert iv-alert-error">
                        <AlertCircle size={18} />
                        <span>{error}</span>
                    </div>
                )}

                {success && (
                    <div className="iv-alert iv-alert-success">
                        <CheckCircle size={18} />
                        <span>{success}</span>
                    </div>
                )}

                {isInstitutionAdmin && summary && (
                    <div className="invoice-stats-grid">
                        <div className="invoice-stat-card">
                            <div className="invoice-stat-icon iv-blue"><IndianRupee size={20} /></div>
                            <div className="invoice-stat-content">
                                <span className="invoice-stat-title">Issued Billed</span>
                                <strong>{money(summary.issuedBilledTotal, summary.currency)}</strong>
                                <small>{summary.totalInvoices ?? 0} issued/draft invoices</small>
                            </div>
                        </div>

                        <div className="invoice-stat-card">
                            <div className="invoice-stat-icon iv-green"><CheckCircle size={20} /></div>
                            <div className="invoice-stat-content">
                                <span className="invoice-stat-title">Collected (Paid)</span>
                                <strong>{money(summary.issuedPaidTotal, summary.currency)}</strong>
                                <small>{summary.paidInvoices ?? 0} paid invoices</small>
                            </div>
                        </div>

                        <div className="invoice-stat-card">
                            <div className="invoice-stat-icon iv-orange"><Clock size={20} /></div>
                            <div className="invoice-stat-content">
                                <span className="invoice-stat-title">Awaiting Payment</span>
                                <strong>{money(summary.issuedPendingTotal, summary.currency)}</strong>
                                <small>Overdue: {money(summary.issuedOverdueTotal, summary.currency)}</small>
                            </div>
                        </div>

                        <div className="invoice-stat-card">
                            <div className="invoice-stat-icon iv-red"><Receipt size={20} /></div>
                            <div className="invoice-stat-content">
                                <span className="invoice-stat-title">Received Payable</span>
                                <strong>{money(summary.receivedPayableTotal, summary.currency)}</strong>
                                <small>
                                    {summary.receivedInvoicesCount ?? 0} external invoices · Pending {money(summary.receivedPendingTotal, summary.currency)}
                                </small>
                            </div>
                        </div>
                    </div>
                )}

                {isInstitutionAdmin && (
                    <div className="fin-tabs">
                        {[
                            { id: "ISSUED", label: "Issued Invoices" },
                            { id: "RECEIVED", label: "Received Invoices" },
                            { id: "DRAFTS", label: `Drafts (${summary?.draftInvoices ?? 0})` },
                            { id: "ALL", label: "All Scoped" },
                        ].map((tab) => (
                            <button
                                key={tab.id}
                                type="button"
                                className={`fin-tab ${activeTab === tab.id ? "active" : ""}`}
                                onClick={() => {
                                    setActiveTab(tab.id);
                                    setPage(0);
                                }}
                            >
                                {tab.label}
                            </button>
                        ))}
                    </div>
                )}

                <div className="invoice-table-card">
                    <div className="invoice-table-top">
                        <div>
                            <h2>
                                {activeTab === "RECEIVED"
                                    ? "Received External Invoices"
                                    : activeTab === "DRAFTS"
                                        ? "Draft Invoices"
                                        : activeTab === "ISSUED"
                                            ? "Issued Invoices"
                                            : "Invoices"}
                            </h2>
                            <p>Click any row or action button to inspect charge details and lifecycle controls</p>
                        </div>
                        <span className="invoice-count">{totalElements} records</span>
                    </div>

                    <div className="invoice-toolbar">
                        <div className="invoice-search">
                            <Search size={17} />
                            <input
                                value={search}
                                onChange={(e) => {
                                    setSearch(e.target.value);
                                    setPage(0);
                                }}
                                placeholder="Search invoice number, institution, department..."
                            />
                            {search && (
                                <button onClick={() => { setSearch(""); setPage(0); }} aria-label="Clear search">
                                    <X size={15} />
                                </button>
                            )}
                        </div>

                        {activeTab !== "DRAFTS" && (
                            <select
                                className="invoice-filter"
                                value={statusFilter}
                                onChange={(e) => {
                                    setStatusFilter(e.target.value);
                                    setPage(0);
                                }}
                            >
                                <option value="ALL">All statuses</option>
                                {activeTab !== "RECEIVED" && <option value="DRAFT">Draft</option>}
                                <option value="ISSUED">Issued</option>
                                <option value="PAID">Paid</option>
                                <option value="CANCELLED">Cancelled</option>
                            </select>
                        )}

                        {isInstitutionAdmin && activeTab !== "RECEIVED" && (
                            <select
                                className="invoice-filter"
                                value={typeFilter}
                                onChange={(e) => {
                                    setTypeFilter(e.target.value);
                                    setPage(0);
                                }}
                            >
                                <option value="ALL">All types</option>
                                <option value="INTERNAL">Internal</option>
                                <option value="EXTERNAL">External</option>
                            </select>
                        )}
                    </div>

                    <div className="invoice-table-wrap">
                        <table className="invoice-table">
                            <thead>
                                <tr>
                                    <th>Invoice</th>
                                    <th>Type</th>
                                    <th>Counterparty / Department</th>
                                    <th>Billing Period</th>
                                    <th>Due Date</th>
                                    <th>Charges</th>
                                    <th>Amount</th>
                                    <th>Status</th>
                                    <th>Action</th>
                                </tr>
                            </thead>
                            <tbody>
                                {loading ? (
                                    <tr>
                                        <td colSpan="9" className="invoice-empty">Loading invoices...</td>
                                    </tr>
                                ) : invoices.length === 0 ? (
                                    <tr>
                                        <td colSpan="9" className="invoice-empty">
                                            <FileText size={35} />
                                            <strong>No invoices found</strong>
                                            <span>Adjust filters or generate a new draft invoice.</span>
                                        </td>
                                    </tr>
                                ) : (
                                    invoices.map((invoice) => (
                                        <tr key={invoice.id}>
                                            <td>
                                                <button
                                                    type="button"
                                                    onClick={() => navigate(`/invoices/${invoice.id}`)}
                                                    style={{
                                                        background: "none",
                                                        border: "none",
                                                        padding: 0,
                                                        color: "#4f46e5",
                                                        cursor: "pointer",
                                                        fontWeight: 700,
                                                        display: "inline-flex",
                                                        alignItems: "center",
                                                        gap: "6px",
                                                    }}
                                                >
                                                    <FileText size={15} />
                                                    {invoice.invoiceNumber}
                                                </button>
                                            </td>
                                            <td>
                                                <span className={`iv-type-badge ${statusClass(invoice.invoiceType)}`}>
                                                    {invoice.invoiceType}
                                                </span>
                                            </td>
                                            <td>
                                                <div className="iv-institution-cell">
                                                    <strong>
                                                        {invoice.invoiceType === "INTERNAL"
                                                            ? invoice.departmentName || "Internal Department"
                                                            : activeTab === "RECEIVED"
                                                                ? invoice.issuerInstitutionName
                                                                : invoice.receiverInstitutionName}
                                                    </strong>
                                                    <small>
                                                        {invoice.invoiceType === "INTERNAL"
                                                            ? invoice.issuerInstitutionName
                                                            : activeTab === "RECEIVED"
                                                                ? `Issuer: ${invoice.issuerInstitutionName}`
                                                                : `From: ${invoice.issuerInstitutionName}`}
                                                    </small>
                                                </div>
                                            </td>
                                            <td>
                                                <div className="iv-date-range">
                                                    {dateFormat(invoice.periodStart)} <span>to</span> {dateFormat(invoice.periodEnd)}
                                                </div>
                                            </td>
                                            <td>
                                                <span className={invoice.overdue ? "iv-overdue-date" : ""}>
                                                    {dateFormat(invoice.dueDate)}
                                                </span>
                                                {invoice.overdue && <small className="iv-overdue-label">Overdue</small>}
                                            </td>
                                            <td>{invoice.chargeCount ?? 0}</td>
                                            <td>
                                                <strong className="iv-amount">
                                                    {money(invoice.total, invoice.currency)}
                                                </strong>
                                            </td>
                                            <td>
                                                <span className={`iv-status-badge ${statusClass(invoice.invoiceStatus)}`}>
                                                    <span className="iv-status-dot" />
                                                    {invoice.invoiceStatus}
                                                </span>
                                            </td>
                                            <td>
                                                <button
                                                    className="iv-view-btn"
                                                    onClick={() => navigate(`/invoices/${invoice.id}`)}
                                                    title="Open invoice details"
                                                >
                                                    <Eye size={16} />
                                                </button>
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
                                    disabled={page === 0}
                                    onClick={() => setPage((p) => Math.max(0, p - 1))}
                                >
                                    <ChevronLeft size={16} /> Previous
                                </button>
                                <button
                                    className="fin-btn fin-btn-secondary"
                                    disabled={page >= totalPages - 1}
                                    onClick={() => setPage((p) => Math.min(totalPages - 1, p + 1))}
                                >
                                    Next <ChevronRight size={16} />
                                </button>
                            </div>
                        </div>
                    )}
                </div>

                {showGenerate && isInstitutionAdmin && (
                    <div className="iv-modal-overlay" onClick={() => !generating && setShowGenerate(false)}>
                        <div className="iv-modal" onClick={(e) => e.stopPropagation()}>
                            <div className="iv-modal-header">
                                <div>
                                    <div className="iv-modal-icon"><Receipt size={20} /></div>
                                    <h2>Generate Draft Invoice</h2>
                                    <p>Aggregate eligible pending usage charges for a billing window</p>
                                </div>
                                <button className="iv-close-btn" onClick={() => setShowGenerate(false)} disabled={generating}>
                                    <X size={20} />
                                </button>
                            </div>

                            <form onSubmit={generateInvoice}>
                                <div className="iv-form-grid">
                                    <div className="iv-form-group iv-full-width">
                                        <label>Invoice Type *</label>
                                        <select
                                            value={form.invoiceType}
                                            onChange={(e) => updateForm("invoiceType", e.target.value)}
                                            required
                                        >
                                            <option value="INTERNAL">Internal Department Chargeback</option>
                                            <option value="EXTERNAL">External Inter-Institution Invoice</option>
                                        </select>
                                    </div>

                                    {form.invoiceType === "INTERNAL" ? (
                                        <div className="iv-form-group iv-full-width">
                                            <label>Target Department *</label>
                                            <select
                                                value={form.departmentId}
                                                onChange={(e) => updateForm("departmentId", e.target.value)}
                                                required
                                            >
                                                <option value="">Select department</option>
                                                {departments.map((d) => (
                                                    <option key={d.id} value={d.id}>{d.name}</option>
                                                ))}
                                            </select>
                                        </div>
                                    ) : (
                                        <div className="iv-form-group iv-full-width">
                                            <label>Receiver Institution *</label>
                                            <select
                                                value={form.receiverInstitutionId}
                                                onChange={(e) => updateForm("receiverInstitutionId", e.target.value)}
                                                required
                                            >
                                                <option value="">Select receiver institution</option>
                                                {institutions.map((inst) => (
                                                    <option key={inst.id} value={inst.id}>{inst.name}</option>
                                                ))}
                                            </select>
                                        </div>
                                    )}

                                    <div className="iv-form-group">
                                        <label>Period Start *</label>
                                        <input
                                            type="date"
                                            value={form.periodStart}
                                            onChange={(e) => updateForm("periodStart", e.target.value)}
                                            required
                                        />
                                    </div>

                                    <div className="iv-form-group">
                                        <label>Period End *</label>
                                        <input
                                            type="date"
                                            value={form.periodEnd}
                                            min={form.periodStart || undefined}
                                            onChange={(e) => updateForm("periodEnd", e.target.value)}
                                            required
                                        />
                                    </div>

                                    <div className="iv-form-group">
                                        <label>Due Date</label>
                                        <input
                                            type="date"
                                            value={form.dueDate}
                                            onChange={(e) => updateForm("dueDate", e.target.value)}
                                        />
                                    </div>

                                    <div className="iv-form-group">
                                        <label>Tax Rate (%)</label>
                                        <input
                                            type="number"
                                            min="0"
                                            max="100"
                                            step="0.01"
                                            value={form.taxRate}
                                            onChange={(e) => updateForm("taxRate", e.target.value)}
                                        />
                                    </div>
                                </div>

                                <div style={{ marginTop: "12px", display: "flex", justifyContent: "flex-end" }}>
                                    <button
                                        type="button"
                                        className="fin-btn fin-btn-secondary"
                                        onClick={runPreview}
                                        disabled={previewLoading}
                                    >
                                        {previewLoading ? "Checking..." : "Preview Eligible Charges"}
                                    </button>
                                </div>

                                {preview && (
                                    <div className="fin-preview-box">
                                        <div className="fin-preview-grid">
                                            <div>
                                                <span>Eligible Charges</span>
                                                <strong>{preview.eligibleChargeCount}</strong>
                                            </div>
                                            <div>
                                                <span>Subtotal</span>
                                                <strong>{money(preview.subtotal, preview.currency)}</strong>
                                            </div>
                                            <div>
                                                <span>Estimated Tax ({preview.taxRate}%)</span>
                                                <strong>{money(preview.estimatedTax, preview.currency)}</strong>
                                            </div>
                                            <div>
                                                <span>Estimated Total</span>
                                                <strong>{money(preview.estimatedTotal, preview.currency)}</strong>
                                            </div>
                                        </div>
                                        {preview.eligibleChargeCount === 0 && (
                                            <p style={{ margin: "10px 0 0", color: "#b91c1c", fontSize: "13px" }}>
                                                No eligible pending usage charges exist in this period.
                                            </p>
                                        )}
                                    </div>
                                )}

                                <div className="iv-form-note" style={{ marginTop: "14px" }}>
                                    <AlertCircle size={16} />
                                    All subtotals and taxes are computed server-side using BigDecimal precision. Default currency: {financeConfig?.currency || "INR"}.
                                </div>

                                <div className="iv-modal-footer">
                                    <button
                                        type="button"
                                        className="iv-btn iv-btn-secondary"
                                        onClick={() => setShowGenerate(false)}
                                        disabled={generating}
                                    >
                                        Cancel
                                    </button>
                                    <button
                                        type="submit"
                                        className="iv-btn iv-btn-primary"
                                        disabled={generating || (preview && preview.eligibleChargeCount === 0)}
                                    >
                                        {generating ? "Creating Draft..." : "Create Draft Invoice"}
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
