import { useState, useEffect, useCallback } from "react";
import { useParams, useNavigate } from "react-router-dom";
import DashboardLayout from "../dashboards/DashboardLayout";
import api from "../api";
import "./InvoiceManagement.css";
import "../FinancePages.css";
import {
    ArrowLeft,
    FileText,
    CheckCircle,
    Send,
    Ban,
    AlertCircle,
    AlertTriangle,
} from "lucide-react";

const money = (value, currency = "INR") =>
    Number(value || 0).toLocaleString("en-IN", {
        style: "currency",
        currency,
        maximumFractionDigits: 2,
    });

const formatDate = (value) => (value ? new Date(value).toLocaleDateString("en-IN") : "—");
const formatDateTime = (value) => (value ? new Date(value).toLocaleString("en-IN") : "—");

export default function InvoiceDetails() {
    const { id } = useParams();
    const navigate = useNavigate();

    const role = sessionStorage.getItem("userRole");
    const userInstitutionId = sessionStorage.getItem("institutionId");

    const [invoice, setInvoice] = useState(null);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState("");
    const [success, setSuccess] = useState("");
    const [pendingAction, setPendingAction] = useState(null);
    const [submittingAction, setSubmittingAction] = useState(false);

    const loadInvoice = useCallback(async () => {
        try {
            setLoading(true);
            setError("");
            const res = await api.get(`/invoices/${id}`);
            setInvoice(res.data);
        } catch (err) {
            setError(err.response?.data?.message || "Failed to load invoice details.");
        } finally {
            setLoading(false);
        }
    }, [id]);

    useEffect(() => {
        const timer = setTimeout(() => {
            loadInvoice();
        }, 0);
        return () => clearTimeout(timer);
    }, [loadInvoice]);

    const isIssuerAdmin =
        role === "INSTITUTION_ADMINISTRATOR" &&
        invoice &&
        String(invoice.issuerInstitutionId) === String(userInstitutionId);

    const executeAction = async () => {
        if (!pendingAction || !invoice) return;
        try {
            setSubmittingAction(true);
            setError("");
            setSuccess("");
            const res = await api.put(`/invoices/${invoice.id}/${pendingAction}`);
            setInvoice(res.data);
            setSuccess(
                pendingAction === "issue"
                    ? "Invoice issued and linked usage charges marked INVOICED."
                    : pendingAction === "pay"
                        ? "Invoice marked as PAID and linked usage charges marked PAID."
                        : "Invoice cancelled and linked charges released back to PENDING."
            );
            setPendingAction(null);
        } catch (err) {
            setError(err.response?.data?.message || `Failed to ${pendingAction} invoice.`);
        } finally {
            setSubmittingAction(false);
        }
    };

    const actionDialogCopy = {
        issue: {
            title: "Issue Draft Invoice?",
            body: `Issuing ${invoice?.invoiceNumber} will finalize it for billing and update all linked usage charges to INVOICED.`,
            confirmLabel: "Confirm & Issue",
            btnClass: "fin-btn-primary",
        },
        pay: {
            title: "Mark Invoice as Paid?",
            body: `Confirm payment received for ${invoice?.invoiceNumber}. Linked usage charges will transition to PAID.`,
            confirmLabel: "Confirm Paid",
            btnClass: "fin-btn-success",
        },
        cancel: {
            title: "Cancel Invoice?",
            body: `Cancelling ${invoice?.invoiceNumber} will unlink its charges and reset all linked usage charges back to PENDING so they can be re-billed later.`,
            confirmLabel: "Confirm Cancel",
            btnClass: "fin-btn-danger",
        },
    };

    return (
        <DashboardLayout title="Invoice Details">
            <div>
                <div style={{ marginBottom: "16px", display: "flex", justifyContent: "space-between", alignItems: "center", flexWrap: "wrap", gap: "12px" }}>
                    <button
                        type="button"
                        className="fin-btn fin-btn-secondary"
                        onClick={() => navigate("/invoices")}
                    >
                        <ArrowLeft size={16} /> Back to Invoices
                    </button>

                    {isIssuerAdmin && invoice && (
                        <div style={{ display: "flex", gap: "10px", flexWrap: "wrap" }}>
                            {invoice.invoiceStatus === "DRAFT" && (
                                <button
                                    type="button"
                                    className="fin-btn fin-btn-primary"
                                    onClick={() => setPendingAction("issue")}
                                >
                                    <Send size={15} /> Issue Invoice
                                </button>
                            )}
                            {invoice.invoiceStatus === "ISSUED" && (
                                <button
                                    type="button"
                                    className="fin-btn fin-btn-success"
                                    onClick={() => setPendingAction("pay")}
                                >
                                    <CheckCircle size={15} /> Mark as Paid
                                </button>
                            )}
                            {(invoice.invoiceStatus === "DRAFT" || invoice.invoiceStatus === "ISSUED") && (
                                <button
                                    type="button"
                                    className="fin-btn fin-btn-danger"
                                    onClick={() => setPendingAction("cancel")}
                                >
                                    <Ban size={15} /> Cancel Invoice
                                </button>
                            )}
                        </div>
                    )}
                </div>

                {error && (
                    <div className="fin-banner-error">
                        <AlertCircle size={18} />
                        <span>{error}</span>
                    </div>
                )}

                {success && (
                    <div className="fin-banner-success">
                        <CheckCircle size={18} />
                        <span>{success}</span>
                    </div>
                )}

                {loading ? (
                    <div className="fin-section-card" style={{ textAlign: "center", padding: "36px", color: "#64748b" }}>
                        Loading invoice details...
                    </div>
                ) : !invoice ? null : (
                    <>
                        <div className="fin-section-card">
                            <div className="fin-section-header">
                                <div>
                                    <div style={{ display: "flex", alignItems: "center", gap: "10px", flexWrap: "wrap" }}>
                                        <FileText size={22} color="#4f46e5" />
                                        <h1 style={{ margin: 0, fontSize: "24px", color: "#0f172a" }}>
                                            {invoice.invoiceNumber}
                                        </h1>
                                        <span className="fin-badge fin-badge-indigo">{invoice.invoiceType}</span>
                                        <span
                                            className={`fin-badge ${
                                                invoice.invoiceStatus === "PAID"
                                                    ? "fin-badge-emerald"
                                                    : invoice.invoiceStatus === "CANCELLED"
                                                        ? "fin-badge-rose"
                                                        : invoice.invoiceStatus === "ISSUED"
                                                            ? "fin-badge-indigo"
                                                            : "fin-badge-amber"
                                            }`}
                                        >
                                            {invoice.invoiceStatus}
                                        </span>
                                        {invoice.overdue && (
                                            <span className="fin-badge fin-badge-rose">
                                                <AlertTriangle size={13} /> OVERDUE
                                            </span>
                                        )}
                                    </div>
                                    <p>
                                        Billing Period: {formatDate(invoice.periodStart)} to {formatDate(invoice.periodEnd)}
                                    </p>
                                </div>
                                <div style={{ textAlign: "right" }}>
                                    <small style={{ color: "#64748b", display: "block" }}>Invoice Total</small>
                                    <strong style={{ fontSize: "28px", color: "#0f172a" }}>
                                        {money(invoice.total, invoice.currency)}
                                    </strong>
                                </div>
                            </div>

                            <div className="fin-grid-4">
                                <div className="fin-kpi-card">
                                    <small>Issuer Institution</small>
                                    <strong style={{ fontSize: "16px" }}>{invoice.issuerInstitutionName || "—"}</strong>
                                    <span>Created: {formatDateTime(invoice.createdAt)}</span>
                                </div>
                                <div className="fin-kpi-card">
                                    <small>{invoice.invoiceType === "EXTERNAL" ? "Receiver Institution" : "Department"}</small>
                                    <strong style={{ fontSize: "16px" }}>
                                        {invoice.invoiceType === "EXTERNAL"
                                            ? invoice.receiverInstitutionName || "—"
                                            : invoice.departmentName || "—"}
                                    </strong>
                                    <span>Due Date: {formatDate(invoice.dueDate)}</span>
                                </div>
                                <div className="fin-kpi-card">
                                    <small>Subtotal & Tax</small>
                                    <strong style={{ fontSize: "16px" }}>{money(invoice.subtotal, invoice.currency)}</strong>
                                    <span>
                                        Tax ({Number(invoice.taxRate || 0).toFixed(2)}%): {money(invoice.tax, invoice.currency)}
                                    </span>
                                </div>
                                <div className="fin-kpi-card">
                                    <small>Lifecycle Timestamps</small>
                                    <strong style={{ fontSize: "14px" }}>Issued: {formatDateTime(invoice.issuedAt)}</strong>
                                    <span>
                                        {invoice.paidAt
                                            ? `Paid: ${formatDateTime(invoice.paidAt)}`
                                            : invoice.cancelledAt
                                                ? `Cancelled: ${formatDateTime(invoice.cancelledAt)}`
                                                : "Not settled yet"}
                                    </span>
                                </div>
                            </div>
                        </div>

                        <div className="fin-section-card">
                            <div className="fin-section-header">
                                <div>
                                    <h2>Linked Usage Charges ({invoice.charges?.length ?? 0})</h2>
                                    <p>Snapshot rates and exact usage minutes locked on each billed booking</p>
                                </div>
                            </div>

                            {!invoice.charges?.length ? (
                                <p style={{ color: "#64748b" }}>
                                    {invoice.invoiceStatus === "CANCELLED"
                                        ? "Charges were released back to PENDING when this invoice was cancelled."
                                        : "No usage charges attached to this invoice."}
                                </p>
                            ) : (
                                <div className="fin-table-wrap">
                                    <table className="fin-table">
                                        <thead>
                                            <tr>
                                                <th>Booking</th>
                                                <th>Equipment</th>
                                                <th>User</th>
                                                <th>Charge Date</th>
                                                <th>Usage</th>
                                                <th>Hourly Rate</th>
                                                <th>Amount</th>
                                                <th>Status</th>
                                            </tr>
                                        </thead>
                                        <tbody>
                                            {invoice.charges.map((ch) => (
                                                <tr key={ch.chargeId}>
                                                    <td>#{ch.bookingId ?? "—"}</td>
                                                    <td>
                                                        <strong>{ch.equipmentName}</strong>
                                                        <small style={{ display: "block", color: "#64748b" }}>
                                                            {ch.assetTag || "—"}
                                                        </small>
                                                    </td>
                                                    <td>{ch.userName || ch.departmentName || "—"}</td>
                                                    <td>{ch.chargeDate || formatDate(ch.createdAt)}</td>
                                                    <td>
                                                        {ch.usageMinutes ?? 0} min
                                                        <small style={{ display: "block", color: "#64748b" }}>
                                                            {Number(ch.usageHours ?? 0).toFixed(2)} hrs
                                                        </small>
                                                    </td>
                                                    <td>{money(ch.hourlyRate, invoice.currency)}/hr</td>
                                                    <td><strong>{money(ch.amount, invoice.currency)}</strong></td>
                                                    <td><span className="fin-badge fin-badge-slate">{ch.chargeStatus}</span></td>
                                                </tr>
                                            ))}
                                        </tbody>
                                    </table>
                                </div>
                            )}

                            <div className="iv-total-breakdown" style={{ marginTop: "20px" }}>
                                <div><span>Subtotal</span><strong>{money(invoice.subtotal, invoice.currency)}</strong></div>
                                <div><span>Tax ({Number(invoice.taxRate || 0).toFixed(2)}%)</span><strong>{money(invoice.tax, invoice.currency)}</strong></div>
                                <div className="iv-grand-total"><span>Total</span><strong>{money(invoice.total, invoice.currency)}</strong></div>
                            </div>
                        </div>
                    </>
                )}

                {pendingAction && (
                    <div className="fin-confirm-overlay" onClick={() => !submittingAction && setPendingAction(null)}>
                        <div className="fin-confirm-modal" onClick={(e) => e.stopPropagation()}>
                            <h3>{actionDialogCopy[pendingAction].title}</h3>
                            <p>{actionDialogCopy[pendingAction].body}</p>
                            <div className="fin-confirm-actions">
                                <button
                                    type="button"
                                    className="fin-btn fin-btn-secondary"
                                    onClick={() => setPendingAction(null)}
                                    disabled={submittingAction}
                                >
                                    Keep Current Status
                                </button>
                                <button
                                    type="button"
                                    className={`fin-btn ${actionDialogCopy[pendingAction].btnClass}`}
                                    onClick={executeAction}
                                    disabled={submittingAction}
                                >
                                    {submittingAction ? "Processing..." : actionDialogCopy[pendingAction].confirmLabel}
                                </button>
                            </div>
                        </div>
                    </div>
                )}
            </div>
        </DashboardLayout>
    );
}
