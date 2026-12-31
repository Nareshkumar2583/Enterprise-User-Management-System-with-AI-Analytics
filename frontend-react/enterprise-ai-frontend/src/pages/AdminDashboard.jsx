import { useEffect, useState, useMemo, useCallback } from "react";
import { useNavigate } from "react-router-dom";
import api from "../api/axios";
import AdminRolePieChart from "../components/AdminRolePieChart";
import AdminUserActivityChart from "../components/AdminUserActivityChart";
import "../styles/dashboard.css";
import "../styles/dashboard-ml.css";

const INITIAL_CREATE_FORM = {
  name: "",
  email: "",
  password: "",
  role: "USER",
  department: "Engineering",
};

export default function AdminDashboard() {
  const navigate = useNavigate();

  const [allUsers, setAllUsers] = useState([]);
  const [pagedData, setPagedData] = useState({
    content: [],
    page: 0,
    size: 10,
    totalElements: 0,
    totalPages: 1,
  });
  const [analytics, setAnalytics] = useState(null);
  const [systemHealth, setSystemHealth] = useState(null);
  const [loading, setLoading] = useState(true);

  // Filters & Pagination
  const [searchTerm, setSearchTerm] = useState("");
  const [filterRole, setFilterRole] = useState("ALL");
  const [filterRisk, setFilterRisk] = useState("ALL");
  const [filterSegment, setFilterSegment] = useState("ALL");
  const [filterStatus, setFilterStatus] = useState("ALL");
  const [page, setPage] = useState(0);
  const [pageSize, setPageSize] = useState(10);

  // Selection & Modals
  const [selectedIds, setSelectedIds] = useState([]);
  const [inspectedUser, setInspectedUser] = useState(null);
  const [showCreateModal, setShowCreateModal] = useState(false);
  const [createForm, setCreateForm] = useState(INITIAL_CREATE_FORM);
  const [createError, setCreateError] = useState("");
  const [creating, setCreating] = useState(false);

  // AI Task Allocation (React state instead of innerHTML)
  const [taskInput, setTaskInput] = useState("");
  const [taskLoading, setTaskLoading] = useState(false);
  const [taskMatches, setTaskMatches] = useState([]);
  const [taskError, setTaskError] = useState("");

  // Toast notification
  const [toast, setToast] = useState(null);

  const showToast = useCallback((message, type = "success") => {
    setToast({ message, type });
    setTimeout(() => setToast(null), 3500);
  }, []);

  const fetchOverview = useCallback(async () => {
    try {
      const [usersRes, analyticsRes, healthRes] = await Promise.all([
        api.get("/api/admin/users"),
        api.get("/api/admin/analytics"),
        api.get("/api/admin/system-health").catch(() => ({ data: null })),
      ]);
      setAllUsers(usersRes.data || []);
      setAnalytics(analyticsRes.data);
      setSystemHealth(healthRes.data);
    } catch {
      showToast("Failed to load dashboard overview", "error");
    } finally {
      setLoading(false);
    }
  }, [showToast]);

  const fetchPagedUsers = useCallback(async () => {
    try {
      const res = await api.get("/api/admin/users/paged", {
        params: {
          page,
          size: pageSize,
          search: searchTerm,
          role: filterRole,
          riskLevel: filterRisk,
          segment: filterSegment,
          status: filterStatus,
        },
      });
      setPagedData(res.data);
      setSelectedIds([]);
    } catch {
      showToast("Failed to load paginated users", "error");
    }
  }, [page, pageSize, searchTerm, filterRole, filterRisk, filterSegment, filterStatus, showToast]);

  useEffect(() => {
    fetchOverview();
  }, [fetchOverview]);

  useEffect(() => {
    fetchPagedUsers();
  }, [fetchPagedUsers]);

  // Compute System Security Score
  const systemSecurityScore = useMemo(() => {
    if (!allUsers.length) return 100;
    const totalRisk = allUsers.reduce((acc, u) => acc + (u.riskScore || 0), 0);
    const avgRisk = totalRisk / allUsers.length;
    return Math.max(0, Math.round(100 - avgRisk));
  }, [allUsers]);

  const suspiciousUsersCount = useMemo(
    () => allUsers.filter((u) => u.suspicious).length,
    [allUsers]
  );

  const atRiskBurnout = useMemo(
    () => allUsers.filter((u) => u.burnoutRisk === "HIGH" || u.burnoutRisk === "MEDIUM"),
    [allUsers]
  );

  const refreshAll = async () => {
    await Promise.all([fetchOverview(), fetchPagedUsers()]);
  };

  // Single-row actions
  const handleUserAction = async (userId, actionType) => {
    try {
      if (actionType === "PROMOTE") {
        await api.put(`/api/admin/users/${userId}/promote`);
        showToast("User promoted to ADMIN");
      } else if (actionType === "DEMOTE") {
        await api.put(`/api/admin/users/${userId}/demote`);
        showToast("User demoted to USER");
      } else if (actionType === "BLOCK") {
        await api.put(`/api/admin/users/${userId}/block`);
        showToast("User account suspended");
      } else if (actionType === "UNBLOCK") {
        await api.put(`/api/admin/users/${userId}/unblock`);
        showToast("User account restored");
      } else if (actionType === "DELETE") {
        if (!window.confirm("Are you sure you want to permanently delete this user?")) return;
        await api.delete(`/api/admin/users/${userId}`);
        showToast("User deleted");
      }
      await refreshAll();
      if (inspectedUser?.id === userId) {
        setInspectedUser(null);
      }
    } catch (err) {
      showToast(err.response?.data?.detail || "Action failed", "error");
    }
  };

  // Bulk actions
  const handleBulkAction = async (action) => {
    if (!selectedIds.length) return;
    if (action === "DELETE" && !window.confirm(`Delete ${selectedIds.length} selected user(s)?`)) {
      return;
    }
    try {
      const res = await api.post("/api/admin/users/bulk", {
        userIds: selectedIds,
        action,
      });
      showToast(`Bulk ${action} applied to ${res.data.updatedCount} user(s)`);
      await refreshAll();
    } catch (err) {
      showToast(err.response?.data?.detail || "Bulk action failed", "error");
    }
  };

  // Create user modal submit
  const handleCreateUser = async (e) => {
    e.preventDefault();
    setCreateError("");
    setCreating(true);
    try {
      await api.post("/api/admin/users", createForm);
      showToast(`Created user ${createForm.email}`);
      setShowCreateModal(false);
      setCreateForm(INITIAL_CREATE_FORM);
      await refreshAll();
    } catch (err) {
      const problem = err.response?.data;
      if (problem?.errors) {
        setCreateError(Object.values(problem.errors).join(" • "));
      } else {
        setCreateError(problem?.detail || "Failed to create user");
      }
    } finally {
      setCreating(false);
    }
  };

  // AI Task Allocation
  const handleAllocateTask = async () => {
    if (!taskInput.trim()) return;
    setTaskLoading(true);
    setTaskError("");
    setTaskMatches([]);
    try {
      const res = await api.post("/api/admin/allocate-task", { description: taskInput });
      setTaskMatches(res.data?.topMatches || []);
    } catch {
      setTaskError("Error communicating with AI allocation service.");
    } finally {
      setTaskLoading(false);
    }
  };

  // Selection helpers
  const toggleSelectAll = () => {
    if (selectedIds.length === pagedData.content.length) {
      setSelectedIds([]);
    } else {
      setSelectedIds(pagedData.content.map((u) => u.id));
    }
  };

  const toggleSelectRow = (id) => {
    setSelectedIds((prev) =>
      prev.includes(id) ? prev.filter((item) => item !== id) : [...prev, id]
    );
  };

  // Export CSV
  const exportCSV = () => {
    const headers = [
      "UserID,Name,Email,Role,Department,Status,RiskScore,RiskLevel,ChurnProbability,Segment,Suspicious,EngagementScore,BurnoutRisk",
    ];
    const rows = allUsers.map(
      (u) =>
        `${u.id},"${u.name || ""}",${u.email},${u.role},"${u.department || ""}",${u.blocked ? "BLOCKED" : "ACTIVE"},${u.riskScore},${u.riskLevel},${u.churnProbability},${u.segment},${u.suspicious},${u.engagementScore},${u.burnoutRisk}`
    );
    const csvContent = "data:text/csv;charset=utf-8," + [headers, ...rows].join("\n");
    const encodedUri = encodeURI(csvContent);
    const link = document.createElement("a");
    link.setAttribute("href", encodedUri);
    link.setAttribute("download", "enterprise_ai_user_report.csv");
    document.body.appendChild(link);
    link.click();
    link.remove();
  };

  if (loading || !analytics) return <h2 style={{ padding: "24px" }}>Loading dashboard...</h2>;

  const mlUp = systemHealth?.mlService === "UP";

  return (
    <div className="dashboard">
      {toast && <div className={`toast-banner ${toast.type}`}>{toast.message}</div>}

      {/* Top Toolbar & Live System Health */}
      <div className="dashboard-toolbar">
        <div className="health-strip">
          <span className="health-badge">
            <span className="health-dot up" />
            Spring API: {systemHealth?.backend || "UP"}
          </span>
          <span className="health-badge">
            <span className="health-dot up" />
            MongoDB: {systemHealth?.database || "UP"}
          </span>
          <span className="health-badge">
            <span className={`health-dot ${mlUp ? "up" : "down"}`} />
            ML Service: {mlUp ? "UP" : "Fallback Mode"}
          </span>
        </div>

        <div className="toolbar-actions">
          <button className="btn-primary-modern" onClick={() => setShowCreateModal(true)}>
            + Create User
          </button>
          <button className="btn-secondary-modern" onClick={exportCSV}>
            ⬇️ Export CSV
          </button>
        </div>
      </div>

      {suspiciousUsersCount > 0 && (
        <div className="alert-banner">
          <span style={{ fontSize: "24px" }}>🚨</span>
          <div>
            <div><strong>Anomaly Detection Alert</strong></div>
            <div style={{ fontSize: "14px", fontWeight: "normal" }}>
              {suspiciousUsersCount} user(s) flagged for highly suspicious activity. Review immediately.
            </div>
          </div>
        </div>
      )}

      {/* Main Stats Row */}
      <div className="card-container">
        <div className="card primary">
          <h3>Total Users</h3>
          <p>{analytics.totalUsers}</p>
          <small style={{ color: "#64748b" }}>
            {analytics.activeUsers} active in last 7 days
          </small>
        </div>

        <div className="card success">
          <h3>Admins</h3>
          <p>{analytics.adminCount}</p>
          <small style={{ color: "#64748b" }}>Critical access holders</small>
        </div>

        <div className="card warning">
          <h3>Engagement Rate</h3>
          <p>{analytics.engagementScore ?? 0}%</p>
          <small style={{ color: "#64748b" }}>Organization activity index</small>
        </div>

        <div
          className="card ai"
          style={{
            background:
              systemSecurityScore > 80
                ? "#ecfdf5"
                : systemSecurityScore > 50
                ? "#fefce8"
                : "#fef2f2",
          }}
        >
          <h3 style={{ color: "#334155" }}>System Security Health 🛡️</h3>
          <p
            style={{
              fontSize: "42px",
              margin: "5px 0",
              color:
                systemSecurityScore > 80
                  ? "#059669"
                  : systemSecurityScore > 50
                  ? "#d97706"
                  : "#dc2626",
            }}
          >
            {systemSecurityScore}/100
          </p>
          <small style={{ color: "#64748b", fontWeight: "bold" }}>
            {systemSecurityScore > 80
              ? "System Secure ✅"
              : systemSecurityScore > 50
              ? "Caution advised ⚠️"
              : "Critical threats detected 🚨"}
          </small>
        </div>
      </div>

      {/* Upper Charts Row */}
      <div className="card-container">
        <div className="card" style={{ flex: 1 }}>
          <AdminRolePieChart roleDistribution={analytics.roleDistribution} />
        </div>

        <div className="card" style={{ flex: 1.5 }}>
          <AdminUserActivityChart />
        </div>

        <div
          className="card"
          style={{
            flex: 1,
            maxHeight: "350px",
            overflowY: "auto",
            borderTop: "4px solid #f97316",
          }}
        >
          <h3 style={{ color: "#c2410c" }}>At-Risk Employees (Burnout) 🔥</h3>
          <p style={{ fontSize: "13px", color: "#64748b", marginBottom: "15px" }}>
            AI has flagged these users for high likelihood of burnout.
          </p>

          {atRiskBurnout.length === 0 ? (
            <p style={{ textAlign: "center", color: "#16a34a", marginTop: "20px" }}>
              No users are at risk! 🎉
            </p>
          ) : (
            <div style={{ display: "flex", flexDirection: "column", gap: "10px" }}>
              {atRiskBurnout.slice(0, 4).map((u) => (
                <div
                  key={u.id}
                  style={{
                    display: "flex",
                    justifyContent: "space-between",
                    alignItems: "center",
                    background: "#fff7ed",
                    padding: "10px",
                    borderRadius: "8px",
                    border: "1px solid #ffedd5",
                  }}
                >
                  <div>
                    <strong style={{ fontSize: "14px", display: "block", color: "#9a3412" }}>
                      {u.email}
                    </strong>
                    <span style={{ fontSize: "12px", color: "#c2410c" }}>{u.role}</span>
                  </div>
                  <span
                    style={{
                      background: u.burnoutRisk === "HIGH" ? "#ef4444" : "#f97316",
                      color: "white",
                      padding: "4px 8px",
                      borderRadius: "12px",
                      fontSize: "11px",
                      fontWeight: "bold",
                    }}
                  >
                    {u.burnoutRisk} RISK
                  </span>
                </div>
              ))}
            </div>
          )}
        </div>
      </div>

      {/* AI Task Allocation Panel */}
      <div className="card-container">
        <div
          className="card"
          style={{
            flex: 1,
            borderTop: "4px solid #3b82f6",
            display: "flex",
            flexDirection: "column",
          }}
        >
          <h3 style={{ color: "#1e3a8a", marginBottom: "5px" }}>AI Task Allocation 🎯</h3>
          <p style={{ fontSize: "13px", color: "#64748b", marginBottom: "15px" }}>
            Describe a project. AI will find the best employees for the job.
          </p>

          <div style={{ display: "flex", gap: "10px" }}>
            <input
              type="text"
              placeholder="E.g. Analyze Q3 financial data"
              value={taskInput}
              onChange={(e) => setTaskInput(e.target.value)}
              onKeyDown={(e) => {
                if (e.key === "Enter") handleAllocateTask();
              }}
              style={{
                padding: "10px",
                borderRadius: "6px",
                border: "1px solid #cbd5e1",
                flex: 1,
              }}
            />
            <button
              className="btn-primary-modern"
              onClick={handleAllocateTask}
              disabled={taskLoading}
            >
              {taskLoading ? "Analyzing..." : "Find Best Employees"}
            </button>
          </div>

          {taskError && <div style={{ color: "#dc2626", marginTop: "10px", fontSize: "13px" }}>{taskError}</div>}

          {taskMatches.length > 0 && (
            <div style={{ marginTop: "15px" }}>
              <h4 style={{ margin: "0 0 10px", fontSize: "13px", color: "#334155" }}>
                Top Recommendations:
              </h4>
              {taskMatches.map((m, idx) => (
                <div
                  key={idx}
                  style={{
                    background: "#f8fafc",
                    padding: "8px 10px",
                    borderRadius: "6px",
                    borderLeft: "3px solid #22c55e",
                    marginBottom: "8px",
                  }}
                >
                  <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center" }}>
                    <strong>{m.email}</strong>
                    <span
                      style={{
                        background: "#dcfce7",
                        color: "#16a34a",
                        padding: "2px 6px",
                        borderRadius: "4px",
                        fontSize: "11px",
                        fontWeight: "bold",
                      }}
                    >
                      Score: {m.matchScore}
                    </span>
                  </div>
                  <div style={{ fontSize: "11px", color: "#64748b", marginTop: "4px" }}>{m.reason}</div>
                </div>
              ))}
            </div>
          )}
        </div>
      </div>

      {/* User Management Table Section */}
      <div className="table-container">
        <div
          style={{
            display: "flex",
            flexWrap: "wrap",
            justifyContent: "space-between",
            alignItems: "center",
            gap: "12px",
            marginBottom: "15px",
          }}
        >
          <h3>User Management Directory 📊</h3>

          <div style={{ display: "flex", flexWrap: "wrap", gap: "8px" }}>
            <input
              type="text"
              placeholder="Search name, email, dept..."
              value={searchTerm}
              onChange={(e) => {
                setSearchTerm(e.target.value);
                setPage(0);
              }}
              style={{ padding: "8px 12px", borderRadius: "6px", border: "1px solid #cbd5e1" }}
            />
            <select
              value={filterRole}
              onChange={(e) => {
                setFilterRole(e.target.value);
                setPage(0);
              }}
              style={{ padding: "8px 10px", borderRadius: "6px", border: "1px solid #cbd5e1" }}
            >
              <option value="ALL">All Roles</option>
              <option value="ADMIN">Admins</option>
              <option value="USER">Users</option>
            </select>
            <select
              value={filterStatus}
              onChange={(e) => {
                setFilterStatus(e.target.value);
                setPage(0);
              }}
              style={{ padding: "8px 10px", borderRadius: "6px", border: "1px solid #cbd5e1" }}
            >
              <option value="ALL">All Status</option>
              <option value="ACTIVE">Active</option>
              <option value="BLOCKED">Suspended</option>
            </select>
            <select
              value={filterRisk}
              onChange={(e) => {
                setFilterRisk(e.target.value);
                setPage(0);
              }}
              style={{ padding: "8px 10px", borderRadius: "6px", border: "1px solid #cbd5e1" }}
            >
              <option value="ALL">All Risk Levels</option>
              <option value="HIGH">High Risk</option>
              <option value="MEDIUM">Medium Risk</option>
              <option value="LOW">Low Risk</option>
            </select>
            <select
              value={filterSegment}
              onChange={(e) => {
                setFilterSegment(e.target.value);
                setPage(0);
              }}
              style={{ padding: "8px 10px", borderRadius: "6px", border: "1px solid #cbd5e1" }}
            >
              <option value="ALL">All Segments</option>
              <option value="Power User">Power User</option>
              <option value="Active/Stable">Active/Stable</option>
              <option value="Casual">Casual</option>
              <option value="Dormant">Dormant</option>
            </select>
          </div>
        </div>

        {/* Bulk Action Toolbar */}
        {selectedIds.length > 0 && (
          <div className="bulk-action-bar">
            <span>
              <strong>{selectedIds.length}</strong> user(s) selected
            </span>
            <div className="bulk-buttons">
              <button className="btn-sm promote" onClick={() => handleBulkAction("PROMOTE")}>
                Promote to Admin
              </button>
              <button className="btn-sm demote" onClick={() => handleBulkAction("DEMOTE")}>
                Demote to User
              </button>
              <button className="btn-sm block" onClick={() => handleBulkAction("BLOCK")}>
                Suspend
              </button>
              <button className="btn-sm promote" onClick={() => handleBulkAction("UNBLOCK")}>
                Restore
              </button>
              <button className="btn-sm delete" onClick={() => handleBulkAction("DELETE")}>
                Delete
              </button>
            </div>
          </div>
        )}

        <table className="user-table">
          <thead>
            <tr>
              <th>
                <input
                  type="checkbox"
                  checked={
                    pagedData.content.length > 0 &&
                    selectedIds.length === pagedData.content.length
                  }
                  onChange={toggleSelectAll}
                />
              </th>
              <th>User</th>
              <th>Status</th>
              <th>Segment</th>
              <th>AI Risk</th>
              <th>Churn Risk</th>
              <th>Quick Actions</th>
            </tr>
          </thead>
          <tbody>
            {pagedData.content.map((u) => (
              <tr key={u.id} className={u.suspicious ? "alert-row" : ""}>
                <td>
                  <input
                    type="checkbox"
                    checked={selectedIds.includes(u.id)}
                    onChange={() => toggleSelectRow(u.id)}
                  />
                </td>
                <td>
                  <div>
                    <strong>{u.name || u.email}</strong>
                    <div style={{ fontSize: "12px", color: "#64748b" }}>{u.email}</div>
                    <div
                      style={{
                        fontSize: "11px",
                        color: u.role === "ADMIN" ? "#16a34a" : "#64748b",
                        fontWeight: "bold",
                      }}
                    >
                      {u.role} {u.department ? `• ${u.department}` : ""}
                    </div>
                  </div>
                </td>
                <td>
                  <span className={`status-badge ${u.blocked ? "blocked" : "active"}`}>
                    {u.blocked ? "Suspended" : "Active"}
                  </span>
                </td>
                <td>
                  <span className="segment-tag">{u.segment || "Unknown"}</span>
                </td>
                <td>
                  <span className={`ml-pill pill-${u.riskLevel ? u.riskLevel.toLowerCase() : "low"}`}>
                    {u.riskScore || 0} - {u.riskLevel}
                  </span>
                  {u.suspicious && (
                    <span className="pulsing-alert" style={{ marginLeft: "6px" }}>
                      🚨
                    </span>
                  )}
                </td>
                <td>
                  <div className="churn-wrapper">
                    <div
                      className="churn-fill"
                      style={{
                        width: `${u.churnProbability || 0}%`,
                        background:
                          u.churnProbability > 70
                            ? "#ef4444"
                            : u.churnProbability > 40
                            ? "#facc15"
                            : "#22c55e",
                      }}
                    />
                  </div>
                  <span className="churn-label">{u.churnProbability || 0}%</span>
                </td>
                <td>
                  <div style={{ display: "flex", gap: "6px", flexWrap: "wrap" }}>
                    <button className="btn-sm inspect" onClick={() => setInspectedUser(u)}>
                      Inspect
                    </button>
                    {u.role === "ADMIN" ? (
                      <button
                        className="btn-sm demote"
                        onClick={() => handleUserAction(u.id, "DEMOTE")}
                      >
                        Demote
                      </button>
                    ) : (
                      <button
                        className="btn-sm promote"
                        onClick={() => handleUserAction(u.id, "PROMOTE")}
                      >
                        Promote
                      </button>
                    )}
                    {u.blocked ? (
                      <button
                        className="btn-sm promote"
                        onClick={() => handleUserAction(u.id, "UNBLOCK")}
                      >
                        Restore
                      </button>
                    ) : (
                      <button
                        className="btn-sm block"
                        onClick={() => handleUserAction(u.id, "BLOCK")}
                      >
                        Suspend
                      </button>
                    )}
                    <button
                      className="btn-sm delete"
                      onClick={() => handleUserAction(u.id, "DELETE")}
                    >
                      Delete
                    </button>
                  </div>
                </td>
              </tr>
            ))}
          </tbody>
        </table>

        {pagedData.content.length === 0 && (
          <p style={{ textAlign: "center", padding: "20px", color: "#64748b" }}>
            No users match filters.
          </p>
        )}

        {/* Pagination Bar */}
        <div className="pagination-bar">
          <div>
            Showing page <strong>{pagedData.page + 1}</strong> of{" "}
            <strong>{pagedData.totalPages}</strong> ({pagedData.totalElements} total users)
          </div>
          <div style={{ display: "flex", alignItems: "center", gap: "8px" }}>
            <select
              value={pageSize}
              onChange={(e) => {
                setPageSize(Number(e.target.value));
                setPage(0);
              }}
              style={{ padding: "5px 8px", borderRadius: "6px", border: "1px solid #cbd5e1" }}
            >
              <option value={5}>5 / page</option>
              <option value={10}>10 / page</option>
              <option value={20}>20 / page</option>
            </select>
            <button
              className="btn-secondary-modern"
              disabled={pagedData.page === 0}
              onClick={() => setPage((p) => Math.max(0, p - 1))}
            >
              Prev
            </button>
            <button
              className="btn-secondary-modern"
              disabled={pagedData.page + 1 >= pagedData.totalPages}
              onClick={() => setPage((p) => p + 1)}
            >
              Next
            </button>
          </div>
        </div>
      </div>

      {/* Create User Modal */}
      {showCreateModal && (
        <div className="modal-backdrop" onClick={() => setShowCreateModal(false)}>
          <div className="modal-card" onClick={(e) => e.stopPropagation()}>
            <h3>Create New User</h3>
            {createError && (
              <div style={{ color: "#dc2626", fontSize: "13px", marginBottom: "10px" }}>
                {createError}
              </div>
            )}
            <form onSubmit={handleCreateUser}>
              <div className="form-group">
                <label>Full Name</label>
                <input
                  type="text"
                  required
                  value={createForm.name}
                  onChange={(e) => setCreateForm({ ...createForm, name: e.target.value })}
                  placeholder="Jane Doe"
                />
              </div>
              <div className="form-group">
                <label>Email</label>
                <input
                  type="email"
                  required
                  value={createForm.email}
                  onChange={(e) => setCreateForm({ ...createForm, email: e.target.value })}
                  placeholder="jane@enterprise.com"
                />
              </div>
              <div className="form-group">
                <label>Temporary Password</label>
                <input
                  type="password"
                  required
                  minLength={6}
                  value={createForm.password}
                  onChange={(e) => setCreateForm({ ...createForm, password: e.target.value })}
                  placeholder="Min 6 characters"
                />
              </div>
              <div className="form-group">
                <label>Role</label>
                <select
                  value={createForm.role}
                  onChange={(e) => setCreateForm({ ...createForm, role: e.target.value })}
                >
                  <option value="USER">USER</option>
                  <option value="ADMIN">ADMIN</option>
                </select>
              </div>
              <div className="form-group">
                <label>Department</label>
                <input
                  type="text"
                  value={createForm.department}
                  onChange={(e) => setCreateForm({ ...createForm, department: e.target.value })}
                />
              </div>
              <div style={{ display: "flex", justifyContent: "flex-end", gap: "10px", marginTop: "16px" }}>
                <button
                  type="button"
                  className="btn-secondary-modern"
                  onClick={() => setShowCreateModal(false)}
                >
                  Cancel
                </button>
                <button type="submit" className="btn-primary-modern" disabled={creating}>
                  {creating ? "Creating..." : "Create User"}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Slide-Over User Inspector Drawer */}
      {inspectedUser && (
        <div className="drawer-backdrop" onClick={() => setInspectedUser(null)}>
          <div className="drawer-panel" onClick={(e) => e.stopPropagation()}>
            <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", marginBottom: "16px" }}>
              <h3>User AI Inspector</h3>
              <button className="btn-secondary-modern" onClick={() => setInspectedUser(null)}>
                ✕
              </button>
            </div>
            <p style={{ fontSize: "16px", fontWeight: "bold", color: "#0f172a" }}>
              {inspectedUser.name || "Unnamed User"}
            </p>
            <p style={{ fontSize: "13px", color: "#64748b", marginBottom: "14px" }}>
              {inspectedUser.email} • {inspectedUser.role}
            </p>

            <div style={{ display: "grid", gap: "10px", marginBottom: "18px" }}>
              <div style={{ background: "#f8fafc", padding: "12px", borderRadius: "8px" }}>
                <small style={{ color: "#64748b" }}>AI Risk Assessment</small>
                <div style={{ fontWeight: "bold", marginTop: "4px" }}>
                  Score {inspectedUser.riskScore} ({inspectedUser.riskLevel})
                </div>
                <div style={{ fontSize: "12px", color: "#475569", marginTop: "4px" }}>
                  {inspectedUser.riskReason}
                </div>
              </div>
              <div style={{ background: "#f8fafc", padding: "12px", borderRadius: "8px" }}>
                <small style={{ color: "#64748b" }}>Engagement & Burnout</small>
                <div style={{ fontWeight: "bold", marginTop: "4px" }}>
                  Engagement: {inspectedUser.engagementScore}% • Burnout: {inspectedUser.burnoutRisk}
                </div>
                <div style={{ fontSize: "12px", color: "#475569", marginTop: "4px" }}>
                  Role Recommendation: {inspectedUser.roleRecommendation}
                </div>
              </div>
            </div>

            <div style={{ display: "flex", flexDirection: "column", gap: "8px" }}>
              <button
                className="btn-primary-modern"
                onClick={() => navigate(`/admin/users/${inspectedUser.id}`)}
              >
                Open Full Profile & Timeline →
              </button>
              <button
                className="btn-secondary-modern"
                onClick={() =>
                  handleUserAction(inspectedUser.id, inspectedUser.blocked ? "UNBLOCK" : "BLOCK")
                }
              >
                {inspectedUser.blocked ? "Restore Account" : "Suspend Account"}
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
