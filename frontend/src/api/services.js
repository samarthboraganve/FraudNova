import { api } from "./client";

const data = (promise) => promise.then((r) => r.data);
const clean = (params) => Object.fromEntries(Object.entries(params || {}).filter(([, v]) => v !== "" && v !== null && v !== undefined));

export const authApi = {
  login: (email, password) => data(api.post("/api/auth/login", { email, password })),
  register: (body) => data(api.post("/api/auth/register", body)),
};

export const usersApi = {
  me: () => data(api.get("/api/users/me")),
  updateMe: (fullName) => data(api.put("/api/users/me", { fullName })),
  changePassword: (currentPassword, newPassword) => api.put("/api/users/me/password", { currentPassword, newPassword }),
  list: (params) => data(api.get("/api/users", { params: clean(params) })),
  updateRoles: (id, roles) => data(api.patch(`/api/users/${id}/roles`, { roles })),
  setStatus: (id, enabled) => data(api.patch(`/api/users/${id}/status`, { enabled })),
};

export const transactionsApi = {
  create: (body) => data(api.post("/api/transactions", body)),
  list: (params) => data(api.get("/api/transactions", { params: clean(params) })),
  get: (id) => data(api.get(`/api/transactions/${encodeURIComponent(id)}`)),
  stats: () => data(api.get("/api/transactions/stats")),
};

export const fraudApi = {
  assessment: (txnId) => data(api.get(`/api/fraud/assessments/${encodeURIComponent(txnId)}`)),
  explanation: (txnId) => data(api.get(`/api/fraud/assessments/${encodeURIComponent(txnId)}/explanation`)),
  assistant: (txnId) => data(api.post(`/api/fraud/assessments/${encodeURIComponent(txnId)}/assistant`)),
  alerts: (params) => data(api.get("/api/fraud/alerts", { params: clean(params) })),
  updateAlertStatus: (id, status) => data(api.patch(`/api/fraud/alerts/${id}/status`, { status })),
  caseByAlert: (alertId) => data(api.get(`/api/fraud/cases/by-alert/${alertId}`)),
  openCase: (alertId) => data(api.post("/api/fraud/cases", { alertId })),
  addNote: (caseId, note) => data(api.post(`/api/fraud/cases/${caseId}/notes`, { note })),
  setVerdict: (caseId, verdict, note) => data(api.patch(`/api/fraud/cases/${caseId}/verdict`, { verdict, note: note || null })),
  rules: () => data(api.get("/api/fraud/rules")),
  updateRule: (id, body) => data(api.put(`/api/fraud/rules/${id}`, body)),
  policy: () => data(api.get("/api/fraud/policy")),
  updatePolicy: (body) => data(api.put("/api/fraud/policy", body)),
  analytics: () => data(api.get("/api/fraud/analytics/summary")),
  model: () => data(api.get("/api/fraud/model")),
};

export const notificationsApi = {
  list: (params) => data(api.get("/api/notifications", { params: clean(params) })),
  unreadCount: () => data(api.get("/api/notifications/unread-count")),
  markRead: (id) => data(api.patch(`/api/notifications/${id}/read`)),
  markAllRead: () => data(api.patch("/api/notifications/read-all")),
};
