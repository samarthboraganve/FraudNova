import { act, screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import Transactions from "../pages/Transactions";
import TransactionDetails from "../pages/TransactionDetails";
import TransactionDashboard from "../pages/TransactionDashboard";
import AdminDashboard from "../pages/AdminDashboard";
import Alerts from "../pages/Alerts";
import { apiError, renderPage, USERS } from "./utils";
import * as fx from "./fixtures";

vi.mock("../api/services", () => ({
  transactionsApi: { list: vi.fn(), get: vi.fn(), stats: vi.fn(), create: vi.fn() },
  fraudApi: { assessment: vi.fn(), explanation: vi.fn(), alerts: vi.fn(), analytics: vi.fn() },
  notificationsApi: { unreadCount: vi.fn() },
}));
import { fraudApi, transactionsApi } from "../api/services";

beforeEach(() => {
  vi.clearAllMocks();
  transactionsApi.list.mockResolvedValue(fx.page([fx.transaction(), fx.transaction({ transactionId: "TXN-aaaaaaaa-1b2d-4e5f-8a9b-0c1d2e3f4a5b", merchantName: "Corner Cafe", amount: 250, status: "APPROVED" })]));
  transactionsApi.stats.mockResolvedValue(fx.stats());
  fraudApi.alerts.mockResolvedValue(fx.page([fx.alert()]));
  fraudApi.analytics.mockResolvedValue(fx.analytics());
  fraudApi.assessment.mockResolvedValue(fx.assessment());
  fraudApi.explanation.mockResolvedValue(fx.explanation());
});
afterEach(() => vi.useRealTimers());

describe("Transactions page", () => {
  it("lists transactions; staff also see the account column", async () => {
    renderPage(<Transactions />, { path: "/transactions", route: "/transactions", user: USERS.analyst });
    expect(await screen.findByText("Gadget Palace")).toBeInTheDocument();
    expect(screen.getByText("Corner Cafe")).toBeInTheDocument();
    expect(screen.getByRole("columnheader", { name: "Account" })).toBeInTheDocument();
    expect(screen.getAllByText("Flagged").length).toBeGreaterThanOrEqual(2);   // filter button + status badge
  });

  it("a plain user does not see the account column and has a New payment button", async () => {
    renderPage(<Transactions />, { path: "/transactions", route: "/transactions", user: USERS.user });
    await screen.findByText("Gadget Palace");
    expect(screen.queryByRole("columnheader", { name: "Account" })).not.toBeInTheDocument();
    expect(screen.getAllByRole("button", { name: /new payment/i }).length).toBeGreaterThan(0);
  });

  it("a fraud analyst cannot create payments", async () => {
    renderPage(<Transactions />, { path: "/transactions", route: "/transactions", user: USERS.analyst });
    await screen.findByText("Gadget Palace");
    expect(screen.queryByRole("button", { name: /new payment/i })).not.toBeInTheDocument();
  });

  it("filters by status and goes back to page 0", async () => {
    renderPage(<Transactions />, { path: "/transactions", route: "/transactions?page=2", user: USERS.analyst });
    await screen.findByText("Gadget Palace");
    await userEvent.click(screen.getByRole("button", { name: "Flagged" }));
    await waitFor(() => expect(transactionsApi.list).toHaveBeenLastCalledWith(expect.objectContaining({ status: "FLAGGED", page: 0 })));
  });

  it("applies the top-bar search term from the URL", async () => {
    renderPage(<Transactions />, { path: "/transactions", route: "/transactions?q=gadget", user: USERS.analyst });
    await waitFor(() => expect(transactionsApi.list).toHaveBeenCalledWith(expect.objectContaining({ q: "gadget" })));
    expect(screen.getByLabelText("Filter by transaction id or merchant")).toHaveValue("gadget");
  });

  it("searches after the user stops typing", async () => {
    renderPage(<Transactions />, { path: "/transactions", route: "/transactions", user: USERS.analyst });
    await screen.findByText("Gadget Palace");
    await userEvent.type(screen.getByLabelText("Filter by transaction id or merchant"), "cafe");
    await waitFor(() => expect(transactionsApi.list).toHaveBeenLastCalledWith(expect.objectContaining({ q: "cafe" })), { timeout: 2000 });
  });

  it("converts the date filters to a whole-day range", async () => {
    renderPage(<Transactions />, { path: "/transactions", route: "/transactions?from=2026-11-01&to=2026-11-30", user: USERS.analyst });
    await waitFor(() => expect(transactionsApi.list).toHaveBeenCalledWith(expect.objectContaining({ from: "2026-11-01T00:00:00Z", to: "2026-11-30T23:59:59Z" })));
  });

  it("opens a transaction when its row is clicked", async () => {
    renderPage(<Transactions />, { path: "/transactions", route: "/transactions", user: USERS.analyst });
    await userEvent.click(await screen.findByText("Corner Cafe"));
    expect(screen.getByTestId("elsewhere")).toHaveTextContent("/transactions/TXN-aaaaaaaa");
  });

  it("pages forward", async () => {
    transactionsApi.list.mockResolvedValue(fx.page([fx.transaction()], { totalElements: 40, totalPages: 3 }));
    renderPage(<Transactions />, { path: "/transactions", route: "/transactions", user: USERS.analyst });
    await screen.findByText("Gadget Palace");
    await userEvent.click(screen.getByLabelText("Next page"));
    await waitFor(() => expect(transactionsApi.list).toHaveBeenLastCalledWith(expect.objectContaining({ page: 1 })));
  });

  it("shows a retryable error when the API fails", async () => {
    transactionsApi.list.mockRejectedValueOnce(apiError(500, "Boom"));
    renderPage(<Transactions />, { path: "/transactions", route: "/transactions", user: USERS.analyst });
    expect(await screen.findByText("Boom")).toBeInTheDocument();
    await userEvent.click(screen.getByRole("button", { name: /try again/i }));
    expect(await screen.findByText("Gadget Palace")).toBeInTheDocument();
  });

  it("shows an empty state when nothing matches", async () => {
    transactionsApi.list.mockResolvedValue(fx.page([]));
    renderPage(<Transactions />, { path: "/transactions", route: "/transactions?q=zzz", user: USERS.analyst });
    expect(await screen.findByText("No transactions match")).toBeInTheDocument();
  });
});

describe("Transaction details", () => {
  const open = (user, route = `/transactions/${fx.TXN_ID}`) => renderPage(<TransactionDetails />, { path: "/transactions/:id", route, user });

  it("staff see the payment, history, assessment, matched rules and SHAP factors", async () => {
    transactionsApi.get.mockResolvedValue(fx.transaction());
    open(USERS.analyst);
    expect(await screen.findByText("Gadget Palace", { exact: false })).toBeInTheDocument();
    expect(await screen.findByText("Rule score 45/100 from HIGH_AMOUNT +25. Final score 72 -> HIGH -> REVIEW.")).toBeInTheDocument();
    expect(await screen.findByText("UNUSUAL_LOCATION")).toBeInTheDocument();
    expect(await screen.findAllByTestId("shap-row")).toHaveLength(3);
    expect(screen.getByText("Transaction received")).toBeInTheDocument();
    expect(screen.getByRole("link", { name: /open investigation/i })).toHaveAttribute("href", `/investigations/${fx.TXN_ID}`);
  });

  it("a plain user never triggers fraud-service calls and sees a plain-language status", async () => {
    transactionsApi.get.mockResolvedValue(fx.transaction());
    open(USERS.user);
    expect(await screen.findByText(/waiting for a fraud analyst/i)).toBeInTheDocument();
    expect(fraudApi.assessment).not.toHaveBeenCalled();
    expect(fraudApi.explanation).not.toHaveBeenCalled();
    expect(screen.queryByText("Fraud assessment")).not.toBeInTheDocument();
  });

  it("keeps checking while the status is UNDER_ANALYSIS, then shows the decision", async () => {
    vi.useFakeTimers({ shouldAdvanceTime: true, toFake: ["setTimeout", "clearTimeout"] });
    transactionsApi.get.mockResolvedValueOnce(fx.transaction({ status: "UNDER_ANALYSIS" })).mockResolvedValue(fx.transaction({ status: "FLAGGED" }));
    open(USERS.analyst);
    expect(await screen.findByText(/analysing/i)).toBeInTheDocument();
    expect(fraudApi.assessment).not.toHaveBeenCalled();
    await act(async () => { vi.advanceTimersByTime(2100); });
    await waitFor(() => expect(transactionsApi.get).toHaveBeenCalledTimes(2));
    await waitFor(() => expect(fraudApi.assessment).toHaveBeenCalledWith(fx.TXN_ID));
    await waitFor(() => expect(screen.queryByText(/analysing/i)).not.toBeInTheDocument());
  });

  it("still shows the assessment when only the SHAP explanation is unavailable", async () => {
    transactionsApi.get.mockResolvedValue(fx.transaction());
    fraudApi.explanation.mockRejectedValue(apiError(503, "The ML service is unavailable"));
    open(USERS.analyst);
    expect(await screen.findByText("UNUSUAL_LOCATION")).toBeInTheDocument();
    expect(await screen.findByText("The ML service is unavailable")).toBeInTheDocument();
  });

  it("shows a not-found style error for an unknown transaction", async () => {
    transactionsApi.get.mockRejectedValue(apiError(404, "Transaction TXN-x not found"));
    open(USERS.user, "/transactions/TXN-x");
    expect(await screen.findByText("Transaction TXN-x not found")).toBeInTheDocument();
  });
});

describe("Transaction dashboard", () => {
  it("a plain user's totals come from their own list; the staff-only stats endpoint is not called", async () => {
    transactionsApi.list.mockResolvedValue(fx.page([fx.transaction({ status: "APPROVED", amount: 100 }), fx.transaction({ transactionId: "TXN-bbbbbbbb-1b2d-4e5f-8a9b-0c1d2e3f4a5b", status: "BLOCKED", amount: 50 })]));
    renderPage(<TransactionDashboard />, { path: "/dashboard", route: "/dashboard", user: USERS.user });
    expect(await screen.findByText("based on your latest 100 transactions")).toBeInTheDocument();
    expect(transactionsApi.stats).not.toHaveBeenCalled();
    expect(screen.getByText("Under Analysis")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: /new payment/i })).toBeInTheDocument();
  });

  it("staff see platform-wide stats and the detection rate", async () => {
    renderPage(<TransactionDashboard />, { path: "/dashboard", route: "/dashboard", user: USERS.analyst });
    expect(await screen.findByText("Fraud Detection Rate")).toBeInTheDocument();
    await waitFor(() => expect(screen.getByText("120")).toBeInTheDocument());
    expect(transactionsApi.stats).toHaveBeenCalled();
    expect(screen.queryByRole("button", { name: /new payment/i })).not.toBeInTheDocument();
  });
});

describe("Admin dashboard", () => {
  it("shows the eight headline numbers and the recent alerts", async () => {
    renderPage(<AdminDashboard />, { path: "/admin", route: "/admin", user: USERS.admin });
    await waitFor(() => expect(screen.getByText("120")).toBeInTheDocument());
    for (const label of ["Total Transactions", "Total Amount", "Approved", "Flagged", "Blocked", "Fraud Detection Rate", "High-Risk Transactions", "Open Alerts"]) {
      expect(screen.getByText(label)).toBeInTheDocument();
    }
    expect(screen.getByText("100")).toBeInTheDocument();
    expect(screen.getByText("15.3%")).toBeInTheDocument();
    expect(await screen.findByText("ALT-5")).toBeInTheDocument();
    expect(screen.getByText("RAPID_TRANSACTIONS")).toBeInTheDocument();
  });

  it("one failing card does not blank the page", async () => {
    fraudApi.analytics.mockRejectedValue(apiError(500, "analytics down"));
    renderPage(<AdminDashboard />, { path: "/admin", route: "/admin", user: USERS.admin });
    await waitFor(() => expect(screen.getByText("120")).toBeInTheDocument());
    expect((await screen.findAllByText("analytics down")).length).toBeGreaterThan(0);
    expect(await screen.findByText("ALT-5")).toBeInTheDocument();
  });

  it("opens the investigation when an alert row is clicked", async () => {
    renderPage(<AdminDashboard />, { path: "/admin", route: "/admin", user: USERS.admin });
    await userEvent.click(await screen.findByText("ALT-5"));
    expect(screen.getByTestId("elsewhere")).toHaveTextContent(`/investigations/${fx.TXN_ID}`);
  });
});

describe("Alerts page", () => {
  it("defaults to open alerts and refilters", async () => {
    renderPage(<Alerts />, { path: "/alerts", route: "/alerts", user: USERS.analyst });
    expect(await screen.findByText("ALT-5", { exact: false })).toBeInTheDocument();
    expect(fraudApi.alerts).toHaveBeenCalledWith(expect.objectContaining({ status: "OPEN", severity: "", page: 0 }));
    await userEvent.click(screen.getByRole("button", { name: "Closed" }));
    await waitFor(() => expect(fraudApi.alerts).toHaveBeenLastCalledWith(expect.objectContaining({ status: "CLOSED" })));
    await userEvent.selectOptions(screen.getByLabelText("Severity"), "CRITICAL");
    await waitFor(() => expect(fraudApi.alerts).toHaveBeenLastCalledWith(expect.objectContaining({ severity: "CRITICAL", status: "CLOSED" })));
  });

  it("opens the investigation for a row", async () => {
    renderPage(<Alerts />, { path: "/alerts", route: "/alerts", user: USERS.analyst });
    await userEvent.click(await screen.findByText("ALT-5", { exact: false }));
    expect(screen.getByTestId("elsewhere")).toHaveTextContent(`/investigations/${fx.TXN_ID}`);
  });

  it("explains an empty queue", async () => {
    fraudApi.alerts.mockResolvedValue(fx.page([]));
    renderPage(<Alerts />, { path: "/alerts", route: "/alerts", user: USERS.analyst });
    expect(await screen.findByText("No alerts")).toBeInTheDocument();
  });
});
