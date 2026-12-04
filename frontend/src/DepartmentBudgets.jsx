import { useState, useEffect, useCallback } from "react";
import DashboardLayout from "./dashboards/DashboardLayout";
import api from "./api";
import {
    Wallet,
    TrendingUp,
    CircleDollarSign,
    Building2,
    CalendarDays,
    Plus,
    AlertTriangle,
    CheckCircle2,
    XCircle,
    Pencil,
} from "lucide-react";
import "./DepartmentBudgets.css";
import "./FinancePages.css";

export default function DepartmentBudgets() {
    const role = sessionStorage.getItem("userRole");
    const isInstitutionAdmin = role === "INSTITUTION_ADMINISTRATOR";
    const isDepartmentHead = role === "DEPARTMENT_HEAD";
    const institutionId = sessionStorage.getItem("institutionId");

    const [fiscalYear, setFiscalYear] = useState("2026");
    const [financeConfig, setFinanceConfig] = useState(null);
    const [showForm, setShowForm] = useState(false);
    const [editingBudgetId, setEditingBudgetId] = useState(null);
    const [budgetData, setBudgetData] = useState([]);
    const [departments, setDepartments] = useState([]);
    const [loading, setLoading] = useState(true);
    const [saving, setSaving] = useState(false);
    const [error, setError] = useState("");
    const [success, setSuccess] = useState("");

    const [formData, setFormData] = useState({
        departmentId: "",
        fiscalYear: "2026",
        totalBudget: "",
    });

    useEffect(() => {
        const loadConfig = async () => {
            try {
                const res = await api.get("/finance/config");
                if (res.data) {
                    setFinanceConfig(res.data);
                    if (res.data.currentFiscalYear) {
                        const fy = String(res.data.currentFiscalYear);
                        setFiscalYear(fy);
                        setFormData((prev) => ({ ...prev, fiscalYear: fy }));
                    }
                }
            } catch (err) {
                console.error("Finance config load failed:", err);
            }
        };
        loadConfig();
    }, []);

    const loadBudgetData = useCallback(async () => {
        setLoading(true);
        setError("");

        try {
            if (isInstitutionAdmin) {
                const response = await api.get(
                    `/department-budgets/institution?fiscalYear=${fiscalYear}`
                );
                setBudgetData(Array.isArray(response.data) ? response.data : []);
            } else if (isDepartmentHead) {
                const response = await api.get(
                    `/department-budgets/my?fiscalYear=${fiscalYear}`
                );
                setBudgetData(response.data ? [response.data] : []);
            } else {
                setBudgetData([]);
                setError("You are not authorized to view department budgets.");
            }
        } catch (err) {
            console.error("Failed to load department budgets:", err);
            setBudgetData([]);
            setError(
                err.response?.data?.message ||
                "Failed to load department budget data."
            );
        } finally {
            setLoading(false);
        }
    }, [fiscalYear, isInstitutionAdmin, isDepartmentHead]);

    const loadDepartments = useCallback(async () => {
        if (!isInstitutionAdmin) return;
        try {
            const response = await api.get("/departments");
            const allDepartments = Array.isArray(response.data) ? response.data : [];
            const ownDepartments = institutionId
                ? allDepartments.filter(
                    (department) => String(department.institutionId) === String(institutionId)
                )
                : allDepartments;
            setDepartments(ownDepartments);
        } catch (err) {
            console.error("Failed to load departments:", err);
        }
    }, [isInstitutionAdmin, institutionId]);

    useEffect(() => {
        const timer = setTimeout(() => {
            loadBudgetData();
        }, 0);
        return () => clearTimeout(timer);
    }, [loadBudgetData]);

    useEffect(() => {
        const timer = setTimeout(() => {
            loadDepartments();
        }, 0);
        return () => clearTimeout(timer);
    }, [loadDepartments]);

    const summary = budgetData.reduce(
        (result, budget) => {
            result.totalBudget += Number(budget.totalBudget || 0);
            result.totalSpent += Number(budget.totalSpent || 0);
            result.remaining += Number(budget.remainingBudget || 0);
            return result;
        },
        { totalBudget: 0, totalSpent: 0, remaining: 0 }
    );
    summary.utilization = summary.totalBudget > 0
        ? (summary.totalSpent / summary.totalBudget) * 100
        : 0;

    const getBudgetStatus = (budgetRow) => {
        const backendStatus = budgetRow.status || budgetRow.budgetStatus;
        if (backendStatus === "EXCEEDED") {
            return { label: "Exceeded", className: "budget-status-exceeded" };
        }
        if (backendStatus === "WARNING") {
            return { label: "Warning", className: "budget-status-warning" };
        }
        if (backendStatus === "OK") {
            return { label: "OK", className: "budget-status-ok" };
        }
        if (backendStatus === "NO_BUDGET") {
            return { label: "No Budget", className: "budget-status-none" };
        }
        const totalBudget = Number(budgetRow.totalBudget || 0);
        const spent = Number(budgetRow.totalSpent || 0);
        if (totalBudget <= 0) return { label: "No Budget", className: "budget-status-none" };
        if (spent > totalBudget) return { label: "Exceeded", className: "budget-status-exceeded" };
        if ((spent / totalBudget) * 100 >= 80) return { label: "Warning", className: "budget-status-warning" };
        return { label: "OK", className: "budget-status-ok" };
    };

    const formatCurrency = (amount) =>
        new Intl.NumberFormat("en-IN", {
            style: "currency",
            currency: financeConfig?.currency || "INR",
            maximumFractionDigits: 2,
        }).format(Number(amount || 0));

    const handleInputChange = (e) => {
        const { name, value } = e.target;
        setFormData((prev) => ({ ...prev, [name]: value }));
    };

    const openCreateForm = () => {
        setEditingBudgetId(null);
        setFormData({
            departmentId: "",
            fiscalYear,
            totalBudget: "",
        });
        setError("");
        setSuccess("");
        setShowForm(true);
    };

    const openEditForm = (row) => {
        setEditingBudgetId(row.id || null);
        setFormData({
            departmentId: String(row.departmentId || ""),
            fiscalYear: String(row.fiscalYear || fiscalYear),
            totalBudget: Number(row.totalBudget || 0) > 0 ? String(row.totalBudget) : "",
        });
        setError("");
        setSuccess("");
        setShowForm(true);
    };

    const handleSubmit = async (e) => {
        e.preventDefault();
        if (!formData.departmentId || !formData.totalBudget) {
            setError("Please select a department and enter a budget amount.");
            return;
        }
        const amount = Number(formData.totalBudget);
        if (!Number.isFinite(amount) || amount <= 0) {
            setError("Budget amount must be greater than zero.");
            return;
        }

        setSaving(true);
        setError("");
        setSuccess("");

        try {
            if (editingBudgetId) {
                await api.put(`/department-budgets/${editingBudgetId}`, {
                    totalBudget: amount,
                });
                setSuccess("Department budget updated successfully.");
            } else {
                await api.post(
                    `/department-budgets/${formData.departmentId}?fiscalYear=${formData.fiscalYear}`,
                    { totalBudget: amount }
                );
                setSuccess("Department budget saved successfully.");
            }
            setShowForm(false);
            setEditingBudgetId(null);
            await loadBudgetData();
        } catch (err) {
            console.error("Failed to save budget:", err);
            setError(err.response?.data?.message || "Failed to save department budget.");
        } finally {
            setSaving(false);
        }
    };

    const handleFiscalYearChange = (e) => {
        const selectedYear = e.target.value;
        setFiscalYear(selectedYear);
        setFormData((prev) => ({ ...prev, fiscalYear: selectedYear }));
    };

    return (
        <DashboardLayout title="Department Budgets">
            <div className="department-budgets-page">
                <div className="budget-page-header">
                    <div>
                        <h1>Department Budgets</h1>
                        <p>
                            Monitor department spending against fiscal allocations
                            {financeConfig?.fiscalYearStartMonth
                                ? ` (Fiscal Year starts Month ${financeConfig.fiscalYearStartMonth})`
                                : ""}
                        </p>
                    </div>

                    {isInstitutionAdmin && (
                        <button className="budget-add-btn" onClick={openCreateForm}>
                            <Plus size={18} />
                            Set Department Budget
                        </button>
                    )}
                </div>

                {error && (
                    <div className="budget-message budget-error-message">
                        <AlertTriangle size={18} />
                        <span>{error}</span>
                    </div>
                )}

                {success && (
                    <div className="budget-message budget-success-message">
                        <CheckCircle2 size={18} />
                        <span>{success}</span>
                    </div>
                )}

                <div className="budget-filter-section">
                    <div className="budget-year-filter">
                        <CalendarDays size={18} />
                        <label htmlFor="fiscalYear">Fiscal Year</label>
                        <select id="fiscalYear" value={fiscalYear} onChange={handleFiscalYearChange}>
                            <option value="2025">2025</option>
                            <option value="2026">2026</option>
                            <option value="2027">2027</option>
                            <option value="2028">2028</option>
                        </select>
                    </div>
                </div>

                {showForm && isInstitutionAdmin && (
                    <div className="budget-form-card">
                        <div className="budget-form-header">
                            <h2>{editingBudgetId ? "Update Department Budget" : "Set Department Budget"}</h2>
                            <button
                                className="budget-close-btn"
                                type="button"
                                onClick={() => setShowForm(false)}
                            >
                                ×
                            </button>
                        </div>

                        <form onSubmit={handleSubmit}>
                            <div className="budget-form-grid">
                                <div className="budget-form-group">
                                    <label>Department</label>
                                    <select
                                        name="departmentId"
                                        value={formData.departmentId}
                                        onChange={handleInputChange}
                                        disabled={!!editingBudgetId}
                                        required
                                    >
                                        <option value="">Select Department</option>
                                        {departments.map((department) => (
                                            <option key={department.id} value={department.id}>
                                                {department.name}
                                            </option>
                                        ))}
                                    </select>
                                </div>

                                <div className="budget-form-group">
                                    <label>Fiscal Year</label>
                                    <select
                                        name="fiscalYear"
                                        value={formData.fiscalYear}
                                        onChange={handleInputChange}
                                        disabled={!!editingBudgetId}
                                        required
                                    >
                                        <option value="2025">2025</option>
                                        <option value="2026">2026</option>
                                        <option value="2027">2027</option>
                                        <option value="2028">2028</option>
                                    </select>
                                </div>

                                <div className="budget-form-group">
                                    <label>Total Budget</label>
                                    <input
                                        type="number"
                                        name="totalBudget"
                                        placeholder="Enter budget amount"
                                        min="1"
                                        step="0.01"
                                        value={formData.totalBudget}
                                        onChange={handleInputChange}
                                        required
                                    />
                                </div>
                            </div>

                            <div className="budget-form-actions">
                                <button
                                    type="button"
                                    className="budget-cancel-btn"
                                    onClick={() => setShowForm(false)}
                                    disabled={saving}
                                >
                                    Cancel
                                </button>
                                <button type="submit" className="budget-save-btn" disabled={saving}>
                                    {saving ? "Saving..." : editingBudgetId ? "Update Budget" : "Save Budget"}
                                </button>
                            </div>
                        </form>
                    </div>
                )}

                <div className="budget-summary-grid">
                    <div className="budget-summary-card">
                        <div className="budget-card-top">
                            <div className="budget-icon purple"><Wallet size={21} /></div>
                        </div>
                        <p>Total Budget</p>
                        <h2>{formatCurrency(summary.totalBudget)}</h2>
                        <span className="budget-card-note">Fiscal Year {fiscalYear}</span>
                    </div>

                    <div className="budget-summary-card">
                        <div className="budget-card-top">
                            <div className="budget-icon orange"><TrendingUp size={21} /></div>
                        </div>
                        <p>Total Spent</p>
                        <h2>{formatCurrency(summary.totalSpent)}</h2>
                        <span className="budget-card-note">Actual department usage charges</span>
                    </div>

                    <div className="budget-summary-card">
                        <div className="budget-card-top">
                            <div className="budget-icon green"><CircleDollarSign size={21} /></div>
                        </div>
                        <p>Remaining Budget</p>
                        <h2>{formatCurrency(summary.remaining)}</h2>
                        <span className="budget-card-note">Budget minus spending</span>
                    </div>

                    <div className="budget-summary-card">
                        <div className="budget-card-top">
                            <div className="budget-icon blue"><Building2 size={21} /></div>
                        </div>
                        <p>Budget Utilization</p>
                        <h2>{summary.utilization.toFixed(1)}%</h2>
                        <span className="budget-card-note">Warning at 80%+, Exceeded &gt; 100%</span>
                    </div>
                </div>

                <div className="budget-table-card">
                    <div className="budget-table-header">
                        <div>
                            <h2>Department Budget Breakdown</h2>
                            <p>Fiscal window allocation and spending by department</p>
                        </div>
                    </div>

                    <div className="budget-table-wrapper">
                        <table className="department-budget-table">
                            <thead>
                                <tr>
                                    <th>Department</th>
                                    <th>Allocated Budget</th>
                                    <th>Spent</th>
                                    <th>Remaining</th>
                                    <th>Utilization</th>
                                    <th>Status</th>
                                    {isInstitutionAdmin && <th>Actions</th>}
                                </tr>
                            </thead>
                            <tbody>
                                {loading ? (
                                    <tr>
                                        <td colSpan={isInstitutionAdmin ? "7" : "6"} className="budget-empty-state">
                                            Loading budgets...
                                        </td>
                                    </tr>
                                ) : budgetData.length === 0 ? (
                                    <tr>
                                        <td colSpan={isInstitutionAdmin ? "7" : "6"} className="budget-empty-state">
                                            <Wallet size={38} />
                                            <strong>No budget data available</strong>
                                            <span>No departments or budget records were found for {fiscalYear}.</span>
                                        </td>
                                    </tr>
                                ) : (
                                    budgetData.map((budget) => {
                                        const totalBudget = Number(budget.totalBudget || 0);
                                        const spent = Number(budget.totalSpent || 0);
                                        const remaining = Number(
                                            budget.remainingBudget ?? (totalBudget - spent)
                                        );
                                        const utilization = totalBudget > 0
                                            ? Number(budget.utilizationPercentage ?? (spent / totalBudget) * 100)
                                            : 0;
                                        const status = getBudgetStatus(budget);
                                        const StatusIcon = status.label === "OK"
                                            ? CheckCircle2
                                            : status.label === "No Budget"
                                                ? XCircle
                                                : AlertTriangle;

                                        return (
                                            <tr key={budget.departmentId}>
                                                <td>
                                                    <strong>{budget.departmentName}</strong>
                                                    {(budget.fiscalYearLabel || budget.fiscalPeriodLabel) && (
                                                        <small style={{ display: "block", color: "#64748b" }}>
                                                            {budget.fiscalYearLabel || budget.fiscalPeriodLabel}
                                                        </small>
                                                    )}
                                                </td>
                                                <td>{formatCurrency(totalBudget)}</td>
                                                <td>{formatCurrency(spent)}</td>
                                                <td>{formatCurrency(remaining)}</td>
                                                <td>
                                                    <div className="budget-utilization-cell">
                                                        <span>{utilization.toFixed(1)}%</span>
                                                        <div className="budget-progress">
                                                            <div
                                                                className={`budget-progress-fill ${status.className}`}
                                                                style={{
                                                                    width: `${Math.min(Math.max(utilization, 0), 100)}%`,
                                                                }}
                                                            />
                                                        </div>
                                                    </div>
                                                </td>
                                                <td>
                                                    <span className={`budget-status-badge ${status.className}`}>
                                                        <StatusIcon size={14} />
                                                        {status.label}
                                                    </span>
                                                </td>
                                                {isInstitutionAdmin && (
                                                    <td>
                                                        <button
                                                            type="button"
                                                            className="fin-btn fin-btn-secondary"
                                                            style={{ height: "32px", padding: "0 10px" }}
                                                            onClick={() => openEditForm(budget)}
                                                        >
                                                            <Pencil size={13} />
                                                            {budget.id ? "Edit" : "Set"}
                                                        </button>
                                                    </td>
                                                )}
                                            </tr>
                                        );
                                    })
                                )}
                            </tbody>
                        </table>
                    </div>
                </div>
            </div>
        </DashboardLayout>
    );
}
