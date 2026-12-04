
import { useCallback, useEffect, useRef, useState } from "react";
import { useLocation, useNavigate } from "react-router-dom";

import {
    LayoutDashboard,
    FlaskConical,
    CalendarCheck,
    ChartNoAxesCombined,
    LogOut,
    Menu,
    X,
    ShieldCheck,
    Activity,
    ListChecks,
    ClipboardList,
    Wrench,
    CalendarClock,
    BarChart3,
    ReceiptIndianRupee,
    ChartColumn,
    Wallet,
    FileText,
    ListTodo,
    Users,
    CircleDollarSign,
    Bell,
    SlidersHorizontal,
    UserRound,
} from "lucide-react";

import api from "../api";
import { disconnectWebSocket, subscribeNotificationCount } from "../websocket";
import { clearStoredPushToken, getStoredPushToken } from "../firebaseConfig";
import {
    getNotificationIcon,
    isWarningNotification,
    resolveNotificationDestination,
} from "../notifications/notificationNavigation";
import "../notifications/Notifications.css";
import "./DashboardLayout.css";

// ==========================================
// ROLE DASHBOARD ROUTES
// ==========================================

const dashboardRoutes = {
    RESEARCHER_STUDENT: "/student-dashboard",
    LAB_TECHNICIAN: "/technician-dashboard",
    LAB_MANAGER: "/manager-dashboard",
    DEPARTMENT_HEAD: "/department-head-dashboard",
    INSTITUTION_ADMINISTRATOR: "/institution-admin-dashboard",
    SYSTEM_ADMINISTRATOR: "/system-admin-dashboard",
};

// ==========================================
// NAVIGATION ITEMS
// ==========================================

const navItems = [
    {
        label: "Dashboard",
        pathType: "dashboard",
        icon: LayoutDashboard,
    },
    {
        label: "Equipment",
        path: "/equipment",
        icon: FlaskConical,
    },
    {
        label: "Live Monitoring",
        path: "/live-equipment",
        icon: Activity,
    },
    {
        label: "Bookings",
        path: "/bookings",
        icon: CalendarCheck,
    },
    {
        label: "My Usage Cost",
        path: "/my-usage-cost",
        icon: ReceiptIndianRupee,
        allowedRoles: [
            "RESEARCHER_STUDENT",
            "LAB_TECHNICIAN",
            "LAB_MANAGER",
            "DEPARTMENT_HEAD",
            "INSTITUTION_ADMINISTRATOR",
        ],
    },
    {
        label: "Usage Charges",
        path: "/charges",
        icon: ReceiptIndianRupee,
        allowedRoles: ["INSTITUTION_ADMINISTRATOR"],
    },
    {
        label: "Cost Overview",
        path: "/cost-overview",
        icon: ChartColumn,
        allowedRoles: [
            "INSTITUTION_ADMINISTRATOR",
            "LAB_MANAGER",
            "DEPARTMENT_HEAD",
        ],
    },
    {
        label: "Department Budgets",
        path: "/department-budgets",
        icon: Wallet,
        allowedRoles: [
            "INSTITUTION_ADMINISTRATOR",
            "DEPARTMENT_HEAD",
        ],
    },
    {
        label: "Invoices",
        path: "/invoices",
        icon: FileText,
        allowedRoles: [
            "INSTITUTION_ADMINISTRATOR",
            "DEPARTMENT_HEAD",
        ],
    },
    {
        label: "Financial Summary",
        path: "/financial-summary",
        icon: CircleDollarSign,
        allowedRoles: ["INSTITUTION_ADMINISTRATOR"],
    },
    {
        label: "My Waitlist",
        path: "/waitlist",
        icon: ListChecks,
        allowedRoles: [
            "RESEARCHER_STUDENT",
            "DEPARTMENT_HEAD",
        ],
    },
    {
        label: "Maintenance Requests",
        path: "/maintenance-requests",
        icon: Wrench,
        allowedRoles: [
            "RESEARCHER_STUDENT",
            "DEPARTMENT_HEAD",
            "LAB_TECHNICIAN",
            "LAB_MANAGER",
            "INSTITUTION_ADMINISTRATOR",
        ],
    },
    {
        label: "Work Orders",
        path: "/work-orders",
        icon: ClipboardList,
        allowedRoles: [
            "LAB_MANAGER",
            "LAB_TECHNICIAN",
            "INSTITUTION_ADMINISTRATOR",
        ],
    },
    {
        label: "Preventive Schedules",
        path: "/preventive-schedules",
        icon: CalendarClock,
        allowedRoles: [
            "LAB_MANAGER",
            "INSTITUTION_ADMINISTRATOR",
        ],
    },
    {
        label: "Maintenance Analytics",
        path: "/maintenance-analytics",
        icon: BarChart3,
        allowedRoles: [
            "LAB_MANAGER",
            "INSTITUTION_ADMINISTRATOR",
            "DEPARTMENT_HEAD",
            "LAB_TECHNICIAN",
        ],
    },
    {
        label: "My Tasks",
        path: "/my-tasks",
        icon: ListTodo,
        allowedRoles: ["LAB_TECHNICIAN"],
    },
    {
        label: "Calibration",
        path: "/calibration",
        icon: ShieldCheck,
        allowedRoles: [
            "LAB_MANAGER",
            "INSTITUTION_ADMINISTRATOR",
            "DEPARTMENT_HEAD",
            "LAB_TECHNICIAN",
        ],
    },
    {
        label: "Technicians",
        path: "/technicians",
        icon: Users,
        allowedRoles: [
            "LAB_MANAGER",
            "INSTITUTION_ADMINISTRATOR",
        ],
    },
    {
        label: "Reports",
        path: "/reports",
        icon: ChartNoAxesCombined,
    },
    {
        label: "Utilization Analytics",
        path: "/utilization-analytics",
        icon: ChartNoAxesCombined,
        allowedRoles: [
            "SYSTEM_ADMINISTRATOR",
            "INSTITUTION_ADMINISTRATOR",
            "LAB_MANAGER",
            "DEPARTMENT_HEAD",
        ],
    },
    {
        label: "Notifications",
        path: "/notifications",
        icon: Bell,
    },
    {
        label: "Notification Preferences",
        path: "/notification-preferences",
        icon: SlidersHorizontal,
    },
    {
        label: "My Profile",
        path: "/profile",
        icon: UserRound,
    },
];

// ==========================================
// DASHBOARD LAYOUT
// ==========================================

export default function DashboardLayout({ title, children }) {
    const navigate = useNavigate();
    const location = useLocation();

    const token = sessionStorage.getItem("token");
    const userId = sessionStorage.getItem("userId") || "";
    const role = sessionStorage.getItem("userRole");

    const userName = sessionStorage.getItem("userName") || "User";

    const formattedRole = (role || "USER")
        .replaceAll("_", " ")
        .toLowerCase()
        .replace(/\b\w/g, (letter) => letter.toUpperCase());

    const [menuOpen, setMenuOpen] = useState(false);

    const [notifState, setNotifState] = useState({
        ownerUserId: userId,
        unreadCount: 0,
        latestNotifications: [],
    });

    const [dropdownOpen, setDropdownOpen] = useState(false);
    const [loadingDropdown, setLoadingDropdown] = useState(false);

    const bellWrapperRef = useRef(null);
    const dropdownOpenRef = useRef(false);

    useEffect(() => {
        dropdownOpenRef.current = dropdownOpen;
    }, [dropdownOpen]);

    const unreadCount =
        notifState.ownerUserId === userId
            ? notifState.unreadCount
            : 0;

    const latestNotifications =
        notifState.ownerUserId === userId
            ? notifState.latestNotifications
            : [];

    const dashboardPath = dashboardRoutes[role] || "/";

    // ==========================================
    // FETCH UNREAD NOTIFICATION COUNT
    // ==========================================

    const fetchUnreadCount = useCallback(async () => {
        const currentToken = sessionStorage.getItem("token");
        const currentUid = sessionStorage.getItem("userId") || "";

        if (!currentToken) return;

        try {
            const res = await api.get("/notifications/unread-count");

            const count = Number(res.data?.unreadCount || 0);

            setNotifState((prev) => ({
                ownerUserId: currentUid,
                unreadCount: count,
                latestNotifications:
                    prev.ownerUserId === currentUid
                        ? prev.latestNotifications
                        : [],
            }));
        } catch {
            // Ignore transient notification errors.
        }
    }, []);

    // ==========================================
    // FETCH LATEST NOTIFICATIONS
    // ==========================================

    const fetchLatestNotifications = useCallback(async () => {
        const currentToken = sessionStorage.getItem("token");
        const currentUid = sessionStorage.getItem("userId") || "";

        if (!currentToken) return;

        setLoadingDropdown(true);

        try {
            const res = await api.get("/notifications", {
                params: {
                    page: 0,
                    size: 5,
                    unreadOnly: false,
                },
            });

            const items = Array.isArray(res.data?.content)
                ? res.data.content
                : [];

            setNotifState((prev) => ({
                ownerUserId: currentUid,
                unreadCount:
                    prev.ownerUserId === currentUid
                        ? prev.unreadCount
                        : 0,
                latestNotifications: items,
            }));
        } catch {
            setNotifState((prev) => ({
                ownerUserId: currentUid,
                unreadCount:
                    prev.ownerUserId === currentUid
                        ? prev.unreadCount
                        : 0,
                latestNotifications: [],
            }));
        } finally {
            setLoadingDropdown(false);
        }
    }, []);

    // ==========================================
    // NOTIFICATION EFFECT
    // ==========================================

    useEffect(() => {
        if (!token) return undefined;

        let cancelled = false;

        const loadInitialCount = async () => {
            const currentUid = sessionStorage.getItem("userId") || "";

            try {
                const res = await api.get("/notifications/unread-count");

                if (!cancelled) {
                    setNotifState({
                        ownerUserId: currentUid,
                        unreadCount: Number(
                            res.data?.unreadCount || 0
                        ),
                        latestNotifications: [],
                    });
                }
            } catch {
                // Ignore transient errors.
            }
        };

        loadInitialCount();

        const unsubscribeWs = subscribeNotificationCount(
            (payload) => {
                const currentUid =
                    sessionStorage.getItem("userId") || "";

                if (typeof payload?.unreadCount === "number") {
                    setNotifState((prev) => ({
                        ownerUserId: currentUid,
                        unreadCount: payload.unreadCount,
                        latestNotifications:
                            prev.ownerUserId === currentUid
                                ? prev.latestNotifications
                                : [],
                    }));
                } else {
                    fetchUnreadCount();
                }

                if (dropdownOpenRef.current) {
                    fetchLatestNotifications();
                }
            }
        );

        const pollTimer = setInterval(
            fetchUnreadCount,
            60000
        );

        const handleLocalUpdate = () => {
            fetchUnreadCount();

            if (dropdownOpenRef.current) {
                fetchLatestNotifications();
            }
        };

        window.addEventListener(
            "labresource:notifications-updated",
            handleLocalUpdate
        );

        return () => {
            cancelled = true;

            unsubscribeWs();
            clearInterval(pollTimer);

            window.removeEventListener(
                "labresource:notifications-updated",
                handleLocalUpdate
            );
        };
    }, [
        token,
        userId,
        fetchUnreadCount,
        fetchLatestNotifications,
    ]);

    // ==========================================
    // OUTSIDE CLICK
    // ==========================================

    useEffect(() => {
        const handleOutsideClick = (event) => {
            if (
                bellWrapperRef.current &&
                !bellWrapperRef.current.contains(event.target)
            ) {
                setDropdownOpen(false);
            }
        };

        document.addEventListener(
            "mousedown",
            handleOutsideClick
        );

        return () => {
            document.removeEventListener(
                "mousedown",
                handleOutsideClick
            );
        };
    }, []);

    // ==========================================
    // ROLE-BASED NAVIGATION
    // ==========================================

    const visibleNavItems = navItems.filter(
        (item) =>
            !item.allowedRoles ||
            item.allowedRoles.includes(role)
    );

    const handleNavigation = (item) => {
        const destination =
            item.pathType === "dashboard"
                ? dashboardPath
                : item.path;

        navigate(destination);
        setMenuOpen(false);
    };

    // ==========================================
    // LOGOUT
    // ==========================================

    const handleLogout = async () => {
        const currentPushToken = getStoredPushToken();

        if (
            currentPushToken &&
            sessionStorage.getItem("token")
        ) {
            try {
                await api.post(
                    "/notification-devices/unregister",
                    {
                        deviceToken: currentPushToken,
                    }
                );
            } catch {
                // Best-effort device cleanup.
            }
        }

        clearStoredPushToken();

        setNotifState({
            ownerUserId: "",
            unreadCount: 0,
            latestNotifications: [],
        });

        setDropdownOpen(false);

        disconnectWebSocket();

        [
            "token",
            "userRole",
            "userName",
            "userId",
            "email",
            "institutionId",
        ].forEach((key) => {
            sessionStorage.removeItem(key);
        });

        window.location.replace("/");
    };

    // ==========================================
    // NOTIFICATION BELL
    // ==========================================

    const handleToggleBell = () => {
        const nextOpen = !dropdownOpen;

        setDropdownOpen(nextOpen);

        if (nextOpen) {
            fetchLatestNotifications();
            fetchUnreadCount();
        }
    };

    // ==========================================
    // NOTIFICATION CLICK
    // ==========================================

    const handleNotificationItemClick = async (item) => {
        setDropdownOpen(false);

        if (!item.readStatus) {
            try {
                await api.patch(
                    `/notifications/${item.id}/read`
                );

                const currentUid =
                    sessionStorage.getItem("userId") || "";

                setNotifState((prev) => ({
                    ownerUserId: currentUid,

                    unreadCount: Math.max(
                        0,
                        (
                            prev.ownerUserId === currentUid
                                ? prev.unreadCount
                                : 1
                        ) - 1
                    ),

                    latestNotifications: (
                        prev.ownerUserId === currentUid
                            ? prev.latestNotifications
                            : []
                    ).map((n) =>
                        n.id === item.id
                            ? { ...n, readStatus: true }
                            : n
                    ),
                }));
            } catch {
                // Continue navigation.
            }
        }

        navigate(
            resolveNotificationDestination(item, role)
        );
    };

    // ==========================================
    // UI
    // ==========================================

    return (
        <div className="dashboard-layout">

            {/* SIDEBAR OVERLAY */}

            {menuOpen && (
                <button
                    type="button"
                    className="sidebar-overlay overlay-visible"
                    aria-label="Close navigation menu"
                    onClick={() => setMenuOpen(false)}
                />
            )}

            {/* SIDEBAR */}

            <aside
                className={`dashboard-sidebar ${
                    menuOpen ? "sidebar-open" : ""
                }`}
            >

                {/* SIDEBAR BRAND */}

                <div className="sidebar-brand">

                    <div className="brand-icon">
                        <ShieldCheck size={25} />
                    </div>

                    <div className="brand-text">
                        <h2>LabResource</h2>
                        <p>Resource Management</p>
                    </div>

                    <button
                        type="button"
                        className="mobile-close-button"
                        onClick={() => setMenuOpen(false)}
                        aria-label="Close menu"
                    >
                        <X size={21} />
                    </button>

                </div>

                {/* NAVIGATION */}

                <div className="sidebar-section-label">
                    MAIN MENU
                </div>

                <nav className="dashboard-navigation">

                    {visibleNavItems.map((item) => {
                        const Icon = item.icon;

                        const destination =
                            item.pathType === "dashboard"
                                ? dashboardPath
                                : item.path;

                        const isActive =
                            location.pathname === destination ||
                            (
                                item.path &&
                                item.path !== "/" &&
                                location.pathname.startsWith(
                                    item.path + "/"
                                )
                            );

                        return (
                            <button
                                key={item.label}
                                type="button"
                                className={`nav-item ${
                                    isActive ? "active" : ""
                                }`}
                                onClick={() =>
                                    handleNavigation(item)
                                }
                            >
                                <Icon size={19} />
                                <span>{item.label}</span>
                            </button>
                        );
                    })}

                </nav>

                {/* USER DETAILS AND LOGOUT */}

                <div className="sidebar-bottom">

                    <div className="sidebar-user">

                        <div className="user-avatar">
                            {userName.charAt(0).toUpperCase()}
                        </div>

                        <div className="user-info">
                            <h4>{userName}</h4>
                            <p>{formattedRole}</p>
                        </div>

                    </div>

                    <button
                        type="button"
                        className="logout-button"
                        onClick={handleLogout}
                    >
                        <LogOut size={18} />
                        <span>Logout</span>
                    </button>

                </div>

            </aside>

            {/* MAIN DASHBOARD */}

            <main className="dashboard-main">

                {/* TOPBAR */}

                <header className="dashboard-topbar">

                    <button
                        type="button"
                        className="mobile-menu-button"
                        onClick={() => setMenuOpen(true)}
                        aria-label="Open navigation menu"
                    >
                        <Menu size={23} />
                    </button>

                    <div className="topbar-heading">

                        <h1>{title}</h1>

                        <p>
                            Laboratory Resource Management Platform
                        </p>

                    </div>

                    {/* TOPBAR PROFILE */}

                    <div
                        className="topbar-profile"
                        style={{
                            display: "flex",
                            alignItems: "center",
                            gap: 12,
                        }}
                    >

                        <div
                            className="notification-bell-wrapper"
                            ref={bellWrapperRef}
                        >

                            <button
                                type="button"
                                className="notification-bell-button"
                                aria-label="Notifications"
                                aria-expanded={dropdownOpen}
                                onClick={handleToggleBell}
                            >
                                <Bell size={19} />

                                {unreadCount > 0 && (
                                    <span className="notification-bell-badge">
                                        {unreadCount > 99
                                            ? "99+"
                                            : unreadCount}
                                    </span>
                                )}
                            </button>

                            {/* NOTIFICATION DROPDOWN */}

                            {dropdownOpen && (
                                <div
                                    className="notification-dropdown"
                                    role="dialog"
                                    aria-label="Latest notifications"
                                >

                                    <div className="notification-dropdown-header">
                                        <h3>Notifications</h3>

                                        <span
                                            style={{
                                                fontSize: 12,
                                                color: "#64748b",
                                            }}
                                        >
                                            {unreadCount} unread
                                        </span>
                                    </div>

                                    <div className="notification-dropdown-list">

                                        {loadingDropdown ? (
                                            <div className="notification-dropdown-empty">
                                                Loading latest notifications...
                                            </div>
                                        ) : latestNotifications.length === 0 ? (
                                            <div className="notification-dropdown-empty">
                                                No notifications yet.
                                            </div>
                                        ) : (
                                            latestNotifications.map(
                                                (item) => {
                                                    const Icon =
                                                        getNotificationIcon(
                                                            item.notificationType
                                                        );

                                                    const warning =
                                                        isWarningNotification(
                                                            item
                                                        );

                                                    return (
                                                        <button
                                                            key={item.id}
                                                            type="button"
                                                            className={`notification-dropdown-item ${
                                                                !item.readStatus
                                                                    ? "is-unread"
                                                                    : ""
                                                            } ${
                                                                warning
                                                                    ? "is-warning"
                                                                    : ""
                                                            }`}
                                                            onClick={() =>
                                                                handleNotificationItemClick(
                                                                    item
                                                                )
                                                            }
                                                        >

                                                            <div className="notification-dropdown-item-icon">
                                                                <Icon size={16} />
                                                            </div>

                                                            <div className="notification-dropdown-item-body">

                                                                <p className="notification-dropdown-item-title">
                                                                    {item.title}
                                                                </p>

                                                                <p className="notification-dropdown-item-msg">
                                                                    {item.message}
                                                                </p>

                                                                <span className="notification-dropdown-item-time">
                                                                    {item.createdAt
                                                                        ? new Date(
                                                                            item.createdAt
                                                                        ).toLocaleString(
                                                                            "en-IN",
                                                                            {
                                                                                day: "2-digit",
                                                                                month: "short",
                                                                                hour: "2-digit",
                                                                                minute: "2-digit",
                                                                            }
                                                                        )
                                                                        : ""}
                                                                </span>

                                                            </div>

                                                        </button>
                                                    );
                                                }
                                            )
                                        )}

                                    </div>

                                    <div className="notification-dropdown-footer">

                                        <button
                                            type="button"
                                            className="notification-link-btn"
                                            onClick={() => {
                                                setDropdownOpen(false);
                                                navigate(
                                                    "/notification-preferences"
                                                );
                                            }}
                                        >
                                            Preferences
                                        </button>

                                        <button
                                            type="button"
                                            className="notification-link-btn"
                                            onClick={() => {
                                                setDropdownOpen(false);
                                                navigate("/notifications");
                                            }}
                                        >
                                            View All
                                        </button>

                                    </div>

                                </div>
                            )}

                        </div>

                        {/* PROFILE AVATAR */}

                        <div
                            className="topbar-avatar"
                            role="button"
                            tabIndex={0}
                            title="My Profile"
                            style={{ cursor: "pointer" }}
                            onClick={() => navigate("/profile")}
                            onKeyDown={(e) => {
                                if (
                                    e.key === "Enter" ||
                                    e.key === " "
                                ) {
                                    e.preventDefault();
                                    navigate("/profile");
                                }
                            }}
                        >
                            {userName.charAt(0).toUpperCase()}
                        </div>

                    </div>

                </header>

                {/* USER NAME ONLY */}

                <section className="personalized-welcome">
                    <h2>{userName}</h2>
                </section>

                {/* PAGE CONTENT */}

                <div className="dashboard-content">
                    {children}
                </div>

            </main>

        </div>
    );
}
