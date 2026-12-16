import { render, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import { beforeEach, describe, expect, it, vi } from "vitest";
import Investigation from "../pages/Investigation";
import UserManagement from "../pages/UserManagement";
import Notifications from "../pages/Notifications";
import RiskAnalytics from "../pages/RiskAnalytics";
import NewPaymentModal, { toPayload, validatePayment } from "../components/domain/NewPaymentModal";
import { validatePolicy } from "../components/domain/PolicyPanel";
import AppLayout from "../components/layout/AppLayout";
import { homePathFor, visibleNav } from "../components/layout/navigation";
import { AuthProvider } from "../auth/AuthContext";
import { ToastProvider } from "../components/ui/Toast";
import { apiError, renderPage, signIn, USERS } from "./utils";
import * as fx from "./fixtures";

vi.mock("../api/services", () => ({
  transactionsApi: { get: vi.fn(), create: vi.fn() },
  fraudApi: { assessment: vi.fn(), explanation: vi.fn(), assistant: vi.fn(), caseByAlert: vi.fn(), openCase: vi.fn(), addNote: vi.fn(),
    setVerdict: vi.fn(), analytics: vi.fn(), model: vi.fn(), rules: vi.fn(), policy: vi.fn(), updateRule: vi.fn(), updatePolicy: vi.fn() },
  usersApi: { list: vi.fn(), updateRoles: vi.fn(), setStatus: vi.fn() },
  notificationsApi: { list: vi.fn(), unreadCount: vi.fn(), markRead: vi.fn(), markAllRead: vi.fn() },
}));
import { fraudApi, notificationsApi, transactionsApi, usersApi } from "../api/services";

beforeEach(() => {
  vi.clearAllMocks();
  transactionsApi.get.mockResolvedValue(fx.transaction());
  fraudApi.assessment.mockResolvedValue(fx.assessment());
  fraudApi.explanation.mockResolvedValue(fx.explanation());
  fraudApi.caseByAlert.mockRejectedValue(apiError(404, "No case has been opened for alert 5"));
  fraudApi.analytics.mockResolvedValue(fx.analytics());
  fraudApi.model.mockResolvedValue(fx.modelInfo());
  fraudApi.rules.mockResolvedValue([fx.rule()]);
  fraudApi.policy.mockResolvedValue(fx.policy());
  notificationsApi.unreadCount.mockResolvedValue({ unread: 3 });
});

const openInvestigation = (user = USERS.analyst) =>
  renderPage(<Investigation />, { path: "/investigations/:transactionId", route: `/investigations/${fx.TXN_ID}`, user });

describe("Investigation page", () => {
  it("shows the risk assessment, matched rules, SHAP factors and the transaction", async () => {
    openInvestigation();
    expect(await screen.findByText("UNUSUAL_LOCATION")).toBeInTheDocument();
    expect(await screen.findAllByTestId("shap-row")).toHaveLength(3);
    expect(await screen.findByText("Gadget Palace", { exact: false })).toBeInTheDocument();
    expect(screen.getByRole("img", { name: "risk score: 72 of 100" })).toBeInTheDocument();
  });

  it("always tells the analyst what the assistant can and cannot see", async () => {
    openInvestigation();
    expect(await screen.findByText(/Advisory only: you decide/)).toBeInTheDocument();
    expect(screen.getByText(/never names, emails, case notes or card data/)).toBeInTheDocument();
    expect(screen.getByText(/By default it runs locally/)).toBeInTheDocument();
  });

  it("generates and displays the assistant's explanation", async () => {
    fraudApi.assistant.mockResolvedValue(fx.assistantResult());
    openInvestigation();
    await userEvent.click(await screen.findByRole("button", { name: /generate explanation/i }));
    const result = await screen.findByTestId("assistant-result");
    expect(fraudApi.assistant).toHaveBeenCalledWith(fx.TXN_ID);
    expect(within(result).getByText(/scored 72\/100/)).toBeInTheDocument();
    expect(within(result).getByText(/Rule HIGH_AMOUNT fired/)).toBeInTheDocument();
    expect(within(result).getByText("Confirm the purchase with the customer.")).toBeInTheDocument();
    expect(within(result).getByText("Provider: template")).toBeInTheDocument();
    expect(within(result).getByText("Redaction: STANDARD")).toBeInTheDocument();
    expect(within(result).getByText(/support, not replace, the analyst/)).toBeInTheDocument();
  });

  it("is transparent when an external provider was used", async () => {
    fraudApi.assistant.mockResolvedValue(fx.assistantResult({ provider: "anthropic", redactionLevel: "STRICT", model: "claude-haiku-5-5" }));
    openInvestigation();
    await userEvent.click(await screen.findByRole("button", { name: /generate explanation/i }));
    const result = await screen.findByTestId("assistant-result");
    expect(within(result).getByText("Provider: anthropic")).toBeInTheDocument();
    expect(within(result).getByText("Redaction: STRICT")).toBeInTheDocument();
    expect(within(result).getByText("Model: claude-haiku-5-5")).toBeInTheDocument();
  });

  it("shows the fallback note when the external provider failed", async () => {
    fraudApi.assistant.mockResolvedValue(fx.assistantResult({ providerNote: "The external AI provider failed; the local template was used instead." }));
    openInvestigation();
    await userEvent.click(await screen.findByRole("button", { name: /generate explanation/i }));
    expect(await screen.findByText(/external AI provider failed/)).toBeInTheDocument();
  });

  it("explains when the assistant is unavailable and allows a retry", async () => {
    fraudApi.assistant.mockRejectedValueOnce(apiError(503, "The AI assistant is unavailable right now")).mockResolvedValueOnce(fx.assistantResult());
    openInvestigation();
    await userEvent.click(await screen.findByRole("button", { name: /generate explanation/i }));
    expect(await screen.findByText("The AI assistant is unavailable right now")).toBeInTheDocument();
    await userEvent.click(screen.getByRole("button", { name: /try again/i }));
    expect(await screen.findByTestId("assistant-result")).toBeInTheDocument();
  });

  it("opens a case after confirmation", async () => {
    fraudApi.openCase.mockResolvedValue(fx.caseObj());
    openInvestigation();
    await userEvent.click(await screen.findByRole("button", { name: "Open investigation case" }));
    expect(fraudApi.openCase).not.toHaveBeenCalled();                        // nothing happens until confirmed
    await userEvent.click(within(screen.getByRole("dialog")).getByRole("button", { name: "Open case" }));
    await waitFor(() => expect(fraudApi.openCase).toHaveBeenCalledWith(5));
    expect(await screen.findByText("Called the customer.")).toBeInTheDocument();
    expect(screen.getByText("You")).toBeInTheDocument();                      // analyst id 2 is the signed-in analyst
  });

  it("adds a note to the open case", async () => {
    fraudApi.caseByAlert.mockResolvedValue(fx.caseObj());
    fraudApi.addNote.mockResolvedValue(fx.caseObj({ notes: [...fx.caseObj().notes, { id: 2, authorId: 2, note: "Customer confirmed fraud.", createdAt: "2026-11-25T10:09:00Z" }] }));
    openInvestigation();
    await userEvent.type(await screen.findByLabelText("Add a note"), "Customer confirmed fraud.");
    await userEvent.click(screen.getByRole("button", { name: "Add note" }));
    await waitFor(() => expect(fraudApi.addNote).toHaveBeenCalledWith(9, "Customer confirmed fraud."));
    expect(await screen.findAllByText("Customer confirmed fraud.")).not.toHaveLength(0);
  });

  it("asks for confirmation before blocking, then records the verdict with the note", async () => {
    fraudApi.caseByAlert.mockResolvedValue(fx.caseObj());
    fraudApi.setVerdict.mockResolvedValue(fx.caseObj({ verdict: "FRAUD", closedAt: "2026-11-25T10:10:00Z" }));
    openInvestigation();
    await userEvent.click(await screen.findByRole("button", { name: /mark as fraud/i }));
    const dialog = screen.getByRole("dialog");
    expect(within(dialog).getByText(/will be BLOCKED/)).toBeInTheDocument();
    expect(fraudApi.setVerdict).not.toHaveBeenCalled();
    await userEvent.type(within(dialog).getByLabelText(/final note/i), "Confirmed with cardholder");
    await userEvent.click(within(dialog).getByRole("button", { name: "Block transaction" }));
    await waitFor(() => expect(fraudApi.setVerdict).toHaveBeenCalledWith(9, "FRAUD", "Confirmed with cardholder"));
    expect(await screen.findByText(/This case is closed/)).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: /mark as fraud/i })).not.toBeInTheDocument();
  });

  it("can cancel out of a verdict without sending anything", async () => {
    fraudApi.caseByAlert.mockResolvedValue(fx.caseObj());
    openInvestigation();
    await userEvent.click(await screen.findByRole("button", { name: /mark as legitimate/i }));
    await userEvent.click(within(screen.getByRole("dialog")).getByRole("button", { name: "Cancel" }));
    expect(screen.queryByRole("dialog")).not.toBeInTheDocument();
    expect(fraudApi.setVerdict).not.toHaveBeenCalled();
  });

  it("a closed case is read-only", async () => {
    fraudApi.caseByAlert.mockResolvedValue(fx.caseObj({ verdict: "LEGITIMATE", closedAt: "2026-11-25T10:10:00Z" }));
    openInvestigation();
    expect(await screen.findByText(/This case is closed/)).toBeInTheDocument();
    expect(screen.queryByLabelText("Add a note")).not.toBeInTheDocument();
    expect(screen.queryByRole("button", { name: /mark as/i })).not.toBeInTheDocument();
  });

  it("a transaction that raised no alert cannot get a case", async () => {
    fraudApi.assessment.mockResolvedValue(fx.assessment({ alertId: null, alertStatus: null, finalScore: 5, riskCategory: "LOW", decision: "ALLOW" }));
    openInvestigation();
    expect(await screen.findByText(/did not raise an alert/)).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Open investigation case" })).not.toBeInTheDocument();
    expect(fraudApi.caseByAlert).not.toHaveBeenCalled();
  });

  it("shows an error when there is no assessment", async () => {
    fraudApi.assessment.mockRejectedValue(apiError(404, "No fraud assessment for TXN-x"));
    openInvestigation();
    expect(await screen.findByText("No fraud assessment for TXN-x")).toBeInTheDocument();
  });

  it("surfaces server errors from a failed verdict as a toast and keeps the case open", async () => {
    fraudApi.caseByAlert.mockResolvedValue(fx.caseObj());
    fraudApi.setVerdict.mockRejectedValue(apiError(400, "Case 9 is already closed"));
    openInvestigation();
    await userEvent.click(await screen.findByRole("button", { name: /mark as fraud/i }));
    await userEvent.click(within(screen.getByRole("dialog")).getByRole("button", { name: "Block transaction" }));
    expect(await screen.findByText("Case 9 is already closed")).toBeInTheDocument();
    expect(screen.queryByText(/This case is closed/)).not.toBeInTheDocument();
  });
});

describe("User management", () => {
  const users = () => fx.page([fx.userRow({ id: 1, fullName: "Platform Admin", email: "admin@fraudnova.local", roles: ["ADMIN"] }),
    fx.userRow({ id: 3, fullName: "Ada Lovelace" }), fx.userRow({ id: 4, fullName: "Grace Hopper", email: "grace@example.com", enabled: false })]);
  const open = () => renderPage(<UserManagement />, { path: "/users", route: "/users", user: USERS.admin });
  beforeEach(() => usersApi.list.mockResolvedValue(users()));

  it("lists users with roles and status, and marks the signed-in admin", async () => {
    open();
    expect(await screen.findByText("Ada Lovelace")).toBeInTheDocument();
    expect(screen.getByText("(you)")).toBeInTheDocument();
    expect(screen.getByText("Disabled")).toBeInTheDocument();
  });

  it("an admin cannot disable themselves", async () => {
    open();
    await screen.findByText("Ada Lovelace");
    expect(screen.getByRole("button", { name: "Disable Platform Admin" })).toBeDisabled();
    expect(screen.getByRole("button", { name: "Disable Ada Lovelace" })).toBeEnabled();
  });

  it("changes roles for another user", async () => {
    usersApi.updateRoles.mockResolvedValue(fx.userRow({ roles: ["USER", "FRAUD_ANALYST"] }));
    open();
    await userEvent.click(await screen.findByRole("button", { name: "Edit roles of Ada Lovelace" }));
    const dialog = screen.getByRole("dialog");
    await userEvent.click(within(dialog).getByLabelText(/Fraud analyst/));
    await userEvent.click(within(dialog).getByRole("button", { name: "Save roles" }));
    await waitFor(() => expect(usersApi.updateRoles).toHaveBeenCalledWith(3, expect.arrayContaining(["USER", "FRAUD_ANALYST"])));
    expect(await screen.findByText("Roles updated for Ada Lovelace.")).toBeInTheDocument();
  });

  it("will not save a user with no role", async () => {
    open();
    await userEvent.click(await screen.findByRole("button", { name: "Edit roles of Ada Lovelace" }));
    const dialog = screen.getByRole("dialog");
    await userEvent.click(within(dialog).getByLabelText(/^User/));
    expect(within(dialog).getByRole("button", { name: "Save roles" })).toBeDisabled();
    expect(within(dialog).getByText("Choose at least one role.")).toBeInTheDocument();
  });

  it("an admin cannot drop their own Admin role", async () => {
    open();
    await userEvent.click(await screen.findByRole("button", { name: "Edit roles of Platform Admin" }));
    const dialog = screen.getByRole("dialog");
    await userEvent.click(within(dialog).getByLabelText(/^User/));
    await userEvent.click(within(dialog).getByLabelText(/^Admin/));
    expect(within(dialog).getByText("You cannot remove your own Admin role.")).toBeInTheDocument();
    expect(within(dialog).getByRole("button", { name: "Save roles" })).toBeDisabled();
  });

  it("asks before disabling a user", async () => {
    usersApi.setStatus.mockResolvedValue(fx.userRow({ enabled: false }));
    open();
    await userEvent.click(await screen.findByRole("button", { name: "Disable Ada Lovelace" }));
    expect(usersApi.setStatus).not.toHaveBeenCalled();
    await userEvent.click(within(screen.getByRole("dialog")).getByRole("button", { name: "Disable user" }));
    await waitFor(() => expect(usersApi.setStatus).toHaveBeenCalledWith(3, false));
  });

  it("re-enables a disabled user", async () => {
    usersApi.setStatus.mockResolvedValue(fx.userRow({ id: 4, enabled: true }));
    open();
    await userEvent.click(await screen.findByRole("button", { name: "Enable Grace Hopper" }));
    await userEvent.click(within(screen.getByRole("dialog")).getByRole("button", { name: "Enable user" }));
    await waitFor(() => expect(usersApi.setStatus).toHaveBeenCalledWith(4, true));
  });

  it("searches by name or email", async () => {
    open();
    await screen.findByText("Ada Lovelace");
    await userEvent.type(screen.getByLabelText("Search users"), "grace");
    await waitFor(() => expect(usersApi.list).toHaveBeenLastCalledWith(expect.objectContaining({ q: "grace", page: 0 })), { timeout: 2000 });
  });
});

describe("Notification center", () => {
  const open = (user) => renderPage(<Notifications />, { path: "/notifications", route: "/notifications", user });
  beforeEach(() => notificationsApi.list.mockResolvedValue(fx.page([fx.notification(), fx.notification({ id: 2, read: true, channel: "EMAIL_SIMULATED" })])));

  it("shows unread and read notifications, with a link to investigate for staff", async () => {
    open(USERS.analyst);
    expect(await screen.findAllByText(new RegExp(`HIGH risk transaction ${fx.TXN_ID}`))).toHaveLength(2);
    expect(screen.getByText("Simulated email")).toBeInTheDocument();
    expect(screen.getAllByRole("link", { name: "Investigate" })[0]).toHaveAttribute("href", `/investigations/${fx.TXN_ID}`);
    expect(screen.getByText("1 unread on this page")).toBeInTheDocument();
  });

  it("does not offer the investigation link to non-staff", async () => {
    notificationsApi.list.mockResolvedValue(fx.page([fx.notification()]));
    open(USERS.user);
    await screen.findByText(/HIGH risk transaction/);
    expect(screen.queryByRole("link", { name: "Investigate" })).not.toBeInTheDocument();
  });

  it("marks one as read without reloading the list", async () => {
    notificationsApi.markRead.mockResolvedValue({});
    open(USERS.analyst);
    await userEvent.click(await screen.findByRole("button", { name: "Mark read" }));
    await waitFor(() => expect(notificationsApi.markRead).toHaveBeenCalledWith(1));
    await waitFor(() => expect(screen.queryByRole("button", { name: "Mark read" })).not.toBeInTheDocument());
    expect(notificationsApi.list).toHaveBeenCalledTimes(1);
  });

  it("marks everything as read", async () => {
    notificationsApi.markAllRead.mockResolvedValue({ markedRead: 4 });
    open(USERS.analyst);
    await screen.findAllByText(/HIGH risk transaction/);
    await userEvent.click(screen.getByRole("button", { name: /mark all as read/i }));
    expect(await screen.findByText("4 notification(s) marked as read.")).toBeInTheDocument();
  });

  it("asks the API for unread only on the Unread tab", async () => {
    open(USERS.analyst);
    await screen.findAllByText(/HIGH risk transaction/);
    await userEvent.click(screen.getByRole("button", { name: "Unread" }));
    await waitFor(() => expect(notificationsApi.list).toHaveBeenLastCalledWith(expect.objectContaining({ unreadOnly: true })));
  });

  it("celebrates an empty inbox", async () => {
    notificationsApi.list.mockResolvedValue(fx.page([]));
    open(USERS.user);
    expect(await screen.findByText("No notifications yet")).toBeInTheDocument();
  });
});

describe("Risk analytics", () => {
  it("shows distribution, rule hits, model health and (read-only) rules for an analyst", async () => {
    renderPage(<RiskAnalytics />, { path: "/analytics", route: "/analytics", user: USERS.analyst });
    expect(await screen.findByText("94.9%")).toBeInTheDocument();       // precision
    expect(screen.getByText("0.995")).toBeInTheDocument();             // ROC-AUC
    expect(await screen.findByText("hist_gradient_boosting")).toBeInTheDocument();
    expect(await screen.findByText("Unusually high amount")).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: "Edit HIGH_AMOUNT" })).not.toBeInTheDocument();
    expect(screen.getByText("Only administrators can change the policy.")).toBeInTheDocument();
    expect(screen.getByText(/Measured on simulated data/)).toBeInTheDocument();
  });

  it("an offline ML service only affects the model card", async () => {
    fraudApi.model.mockRejectedValue(apiError(503, "The ML service is unavailable"));
    renderPage(<RiskAnalytics />, { path: "/analytics", route: "/analytics", user: USERS.analyst });
    expect(await screen.findByText("The ML service is unavailable")).toBeInTheDocument();
    expect(await screen.findByText("Unusually high amount")).toBeInTheDocument();
  });

  it("an admin can edit a rule and save it", async () => {
    fraudApi.updateRule.mockResolvedValue(fx.rule({ weight: 30 }));
    renderPage(<RiskAnalytics />, { path: "/analytics", route: "/analytics", user: USERS.admin });
    await userEvent.click(await screen.findByRole("button", { name: "Edit HIGH_AMOUNT" }));
    const dialog = screen.getByRole("dialog");
    const weight = within(dialog).getByLabelText("Weight (points)");
    await userEvent.clear(weight);
    await userEvent.type(weight, "30");
    await userEvent.click(within(dialog).getByRole("button", { name: "Save rule" }));
    await waitFor(() => expect(fraudApi.updateRule).toHaveBeenCalledWith(1, { weight: 30, enabled: true, parameters: { amountThreshold: 50000, avgMultiplier: 5 } }));
  });

  it("rejects an out-of-range rule weight without calling the server", async () => {
    renderPage(<RiskAnalytics />, { path: "/analytics", route: "/analytics", user: USERS.admin });
    await userEvent.click(await screen.findByRole("button", { name: "Edit HIGH_AMOUNT" }));
    const dialog = screen.getByRole("dialog");
    const weight = within(dialog).getByLabelText("Weight (points)");
    await userEvent.clear(weight);
    await userEvent.type(weight, "250");
    await userEvent.click(within(dialog).getByRole("button", { name: "Save rule" }));
    expect(within(dialog).getByText("Whole number from 0 to 100")).toBeInTheDocument();
    expect(fraudApi.updateRule).not.toHaveBeenCalled();
  });

  it("an admin saves a valid policy and sees an invalid one rejected", async () => {
    fraudApi.updatePolicy.mockResolvedValue(fx.policy());
    renderPage(<RiskAnalytics />, { path: "/analytics", route: "/analytics", user: USERS.admin });
    const high = await screen.findByLabelText("High from");
    await userEvent.clear(high);
    await userEvent.type(high, "20");                                   // below medium (30): invalid
    await userEvent.click(screen.getByRole("button", { name: "Save policy" }));
    expect(await screen.findByText(/0 < medium < high < critical/)).toBeInTheDocument();
    expect(fraudApi.updatePolicy).not.toHaveBeenCalled();
    await userEvent.clear(high);
    await userEvent.type(high, "65");
    await userEvent.click(screen.getByRole("button", { name: "Save policy" }));
    await waitFor(() => expect(fraudApi.updatePolicy).toHaveBeenCalledWith(expect.objectContaining({ highThreshold: 65, criticalThreshold: 80, mlEnabled: true })));
  });
});

describe("policy validation", () => {
  const ok = { weightRule: "0.6", weightMl: "0.4", mediumThreshold: "30", highThreshold: "60", criticalThreshold: "80", reviewMinCategory: "MEDIUM", blockMinCategory: "CRITICAL", mlTimeoutMs: "2000" };
  it("accepts the defaults and rejects broken settings", () => {
    expect(validatePolicy(ok)).toEqual({});
    expect(validatePolicy({ ...ok, weightRule: "0", weightMl: "0" }).weights).toBeTruthy();
    expect(validatePolicy({ ...ok, criticalThreshold: "101" }).thresholds).toBeTruthy();
    expect(validatePolicy({ ...ok, mediumThreshold: "60" }).thresholds).toBeTruthy();
    expect(validatePolicy({ ...ok, reviewMinCategory: "CRITICAL", blockMinCategory: "HIGH" }).mapping).toBeTruthy();
    expect(validatePolicy({ ...ok, mlTimeoutMs: "50" }).timeout).toBeTruthy();
  });
});

describe("New payment form", () => {
  const filled = { amount: "2499.50", merchantName: " Big Bazaar ", merchantCategory: "GROCERY", country: "IN", city: " Bengaluru ", channel: "WEB", instrumentLast4: "4821", deviceId: "web-1", paymentStatus: "SUCCESS" };
  it("validates amounts, names and card digits", () => {
    expect(validatePayment(filled)).toEqual({});
    expect(validatePayment({ ...filled, amount: "" }).amount).toBeTruthy();
    expect(validatePayment({ ...filled, amount: "-5" }).amount).toBeTruthy();
    expect(validatePayment({ ...filled, amount: "10.999" }).amount).toMatch(/2 decimal/);
    expect(validatePayment({ ...filled, merchantName: " " }).merchantName).toBeTruthy();
    expect(validatePayment({ ...filled, instrumentLast4: "48x1" }).instrumentLast4).toBeTruthy();
    expect(validatePayment({ ...filled, city: "" }).city).toBeTruthy();
  });
  it("builds the exact payload the API expects", () => {
    expect(toPayload(filled)).toEqual({ amount: 2499.5, merchantName: "Big Bazaar", merchantCategory: "GROCERY", country: "IN", city: "Bengaluru",
      channel: "WEB", instrumentLast4: "4821", deviceId: "web-1", paymentStatus: "SUCCESS" });
    expect(toPayload({ ...filled, deviceId: "  " }).deviceId).toBeNull();
  });

  const renderModal = (props = {}) => render(<ToastProvider><NewPaymentModal open onClose={() => {}} {...props} /></ToastProvider>);

  it("submits a valid payment and reports it", async () => {
    transactionsApi.create.mockResolvedValue(fx.transaction({ status: "UNDER_ANALYSIS" }));
    const onCreated = vi.fn();
    renderModal({ onCreated });
    await userEvent.type(screen.getByLabelText("Amount (INR)"), "2499.50");
    await userEvent.type(screen.getByLabelText("Merchant"), "Big Bazaar");
    await userEvent.click(screen.getByRole("button", { name: "Submit payment" }));
    await waitFor(() => expect(transactionsApi.create).toHaveBeenCalledWith(expect.objectContaining({ amount: 2499.5, merchantName: "Big Bazaar", country: "IN", paymentStatus: "SUCCESS" })));
    expect(onCreated).toHaveBeenCalledWith(expect.objectContaining({ transactionId: fx.TXN_ID }));
  });

  it("blocks an invalid submission and shows what is wrong", async () => {
    renderModal();
    await userEvent.click(screen.getByRole("button", { name: "Submit payment" }));
    expect(screen.getByText("Enter an amount greater than 0")).toBeInTheDocument();
    expect(screen.getByText("Enter the merchant name")).toBeInTheDocument();
    expect(transactionsApi.create).not.toHaveBeenCalled();
  });

  it("shows field errors returned by the server", async () => {
    transactionsApi.create.mockRejectedValue(apiError(400, "Validation failed", { merchantName: "Merchant name must be at most 120 characters" }));
    renderModal();
    await userEvent.type(screen.getByLabelText("Amount (INR)"), "10");
    await userEvent.type(screen.getByLabelText("Merchant"), "X");
    await userEvent.click(screen.getByRole("button", { name: "Submit payment" }));
    expect(await screen.findByText("Merchant name must be at most 120 characters")).toBeInTheDocument();
  });

  it("offers simulation options for testing the rules", async () => {
    renderModal();
    await userEvent.click(screen.getByText("Simulation options"));
    expect(screen.getByLabelText("Payment outcome")).toBeInTheDocument();
    expect(screen.getByLabelText("Device id")).toHaveValue(localStorage.getItem("fn.device"));
  });
});

describe("navigation and layout", () => {
  it("shows each role only the pages it may use", () => {
    const labels = (u) => visibleNav(u).map((i) => i.label);
    expect(labels(USERS.user)).toEqual(["Transaction Dashboard", "All Transactions", "Notification Center", "Profile & Settings"]);
    expect(labels(USERS.analyst)).toContain("Fraud Alerts");
    expect(labels(USERS.analyst)).not.toContain("User Management");
    expect(labels(USERS.admin)).toContain("User Management");
    expect(labels(USERS.admin)).toHaveLength(8);
  });
  it("sends staff and users to different home pages", () => {
    expect(homePathFor(USERS.admin)).toBe("/admin");
    expect(homePathFor(USERS.analyst)).toBe("/admin");
    expect(homePathFor(USERS.user)).toBe("/dashboard");
    expect(homePathFor(null)).toBe("/dashboard");
  });

  const shell = (user) => {
    signIn(user);
    return render(
      <MemoryRouter initialEntries={["/dashboard"]}>
        <ToastProvider><AuthProvider>
          <Routes><Route element={<AppLayout />}><Route path="/dashboard" element={<div>page body</div>} /><Route path="/transactions" element={<div>tx page</div>} /></Route></Routes>
        </AuthProvider></ToastProvider>
      </MemoryRouter>
    );
  };

  it("renders the sidebar for the signed-in role, the page, and the unread badge", async () => {
    shell(USERS.analyst);
    expect(screen.getByText("page body")).toBeInTheDocument();
    expect(screen.getByRole("link", { name: /Fraud Alerts/ })).toBeInTheDocument();
    expect(screen.queryByRole("link", { name: /User Management/ })).not.toBeInTheDocument();
    expect(await screen.findByLabelText("Notifications, 3 unread")).toBeInTheDocument();
  });

  it("collapses the sidebar and remembers the choice", async () => {
    shell(USERS.admin);
    const nav = screen.getByRole("complementary", { name: "Main navigation" });
    expect(nav).not.toHaveClass("collapsed");
    await userEvent.click(screen.getByRole("button", { name: "Hide panel" }));
    expect(nav).toHaveClass("collapsed");
    expect(localStorage.getItem("fn.sidebar")).toBe("collapsed");
  });

  it("the top-bar search goes to the filtered transactions list", async () => {
    shell(USERS.user);
    await userEvent.type(screen.getByLabelText("Search transactions"), "cafe{enter}");
    expect(await screen.findByText("tx page")).toBeInTheDocument();
  });

  it("signing out from the user menu clears the session", async () => {
    shell(USERS.user);
    await userEvent.click(screen.getByRole("button", { name: /Ada Lovelace/ }));
    await userEvent.click(screen.getByRole("menuitem", { name: /sign out/i }));
    expect(sessionStorage.getItem("fn.token")).toBeNull();
  });
});
