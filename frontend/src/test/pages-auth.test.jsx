import { screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { beforeEach, describe, expect, it, vi } from "vitest";
import Login from "../pages/Login";
import Register, { validateRegistration } from "../pages/Register";
import Profile, { validatePasswordChange } from "../pages/Profile";
import { apiError, renderPage, USERS } from "./utils";

vi.mock("../api/services", () => ({
  authApi: { login: vi.fn(), register: vi.fn() },
  usersApi: { updateMe: vi.fn(), changePassword: vi.fn() },
  notificationsApi: { unreadCount: vi.fn().mockResolvedValue({ unread: 0 }) },
}));
import { authApi, usersApi } from "../api/services";
import { makeToken } from "./utils";

beforeEach(() => vi.clearAllMocks());

describe("Login page", () => {
  const type = async (email, password) => {
    if (email) await userEvent.type(screen.getByLabelText("Email"), email);
    if (password) await userEvent.type(screen.getByLabelText("Password"), password);
    await userEvent.click(screen.getByRole("button", { name: "Sign in" }));
  };

  it("validates before calling the server", async () => {
    renderPage(<Login />, { path: "/login", route: "/login" });
    await type("", "");
    expect(screen.getByText("Enter your email")).toBeInTheDocument();
    expect(screen.getByText("Enter your password")).toBeInTheDocument();
    await userEvent.type(screen.getByLabelText("Email"), "not-an-email");
    await userEvent.click(screen.getByRole("button", { name: "Sign in" }));
    expect(screen.getByText("Enter a valid email address")).toBeInTheDocument();
    expect(authApi.login).not.toHaveBeenCalled();
  });

  it("signs a plain user in and sends them to their dashboard", async () => {
    authApi.login.mockResolvedValue({ accessToken: makeToken(), user: USERS.user });
    renderPage(<Login />, { path: "/login", route: "/login" });
    await type("ada@example.com", "Secret123");
    await waitFor(() => expect(screen.getByTestId("elsewhere")).toHaveTextContent("/dashboard"));
    expect(authApi.login).toHaveBeenCalledWith("ada@example.com", "Secret123");
  });

  it("sends staff to the admin dashboard", async () => {
    authApi.login.mockResolvedValue({ accessToken: makeToken(), user: USERS.analyst });
    renderPage(<Login />, { path: "/login", route: "/login" });
    await type("analyst@fraudnova.local", "Secret123");
    await waitFor(() => expect(screen.getByTestId("elsewhere")).toHaveTextContent("/admin"));
  });

  it("returns to the page the user originally asked for", async () => {
    authApi.login.mockResolvedValue({ accessToken: makeToken(), user: USERS.admin });
    renderPage(<Login />, { path: "/login", route: { pathname: "/login", state: { from: "/alerts?x=1" } } });
    await type("admin@fraudnova.local", "Secret123");
    await waitFor(() => expect(screen.getByTestId("elsewhere")).toHaveTextContent("/alerts?x=1"));
  });

  it("shows a clear message for wrong credentials and keeps the user on the page", async () => {
    authApi.login.mockRejectedValue(apiError(401, "Invalid email or password"));
    renderPage(<Login />, { path: "/login", route: "/login" });
    await type("ada@example.com", "Wrong1234");
    expect(await screen.findByText("Invalid email or password.")).toBeInTheDocument();
    expect(screen.queryByTestId("elsewhere")).not.toBeInTheDocument();
  });

  it("explains when the server cannot be reached", async () => {
    authApi.login.mockRejectedValue({ request: {} });
    renderPage(<Login />, { path: "/login", route: "/login" });
    await type("ada@example.com", "Secret123");
    expect(await screen.findByText(/cannot reach the server/i)).toBeInTheDocument();
  });

  it("can show and hide the password", async () => {
    renderPage(<Login />, { path: "/login", route: "/login" });
    const input = screen.getByLabelText("Password");
    expect(input).toHaveAttribute("type", "password");
    await userEvent.click(screen.getByLabelText("Show password"));
    expect(input).toHaveAttribute("type", "text");
  });

  it("shows the session-expired notice once", () => {
    sessionStorage.setItem("fn.notice", "Your session expired. Please sign in again.");
    renderPage(<Login />, { path: "/login", route: "/login" });
    expect(screen.getByText(/session expired/i)).toBeInTheDocument();
    expect(sessionStorage.getItem("fn.notice")).toBeNull();
  });
});

describe("Register page", () => {
  it("validates passwords like the server does", () => {
    const ok = { fullName: "Ada", email: "ada@example.com", password: "Secret123", confirm: "Secret123" };
    expect(validateRegistration(ok)).toEqual({});
    expect(validateRegistration({ ...ok, password: "short", confirm: "short" }).password).toMatch(/8 to 72/);
    expect(validateRegistration({ ...ok, password: "onlyletters", confirm: "onlyletters" }).password).toMatch(/letter and one digit/);
    expect(validateRegistration({ ...ok, password: "12345678", confirm: "12345678" }).password).toMatch(/letter and one digit/);
    expect(validateRegistration({ ...ok, confirm: "Different1" }).confirm).toMatch(/do not match/);
    expect(validateRegistration({ ...ok, fullName: " " }).fullName).toBeTruthy();
    expect(validateRegistration({ ...ok, password: "a1".repeat(40), confirm: "a1".repeat(40) }).password).toMatch(/8 to 72/);
  });

  async function fill(over = {}) {
    const v = { name: "Ada Lovelace", email: "ada@example.com", pw: "Secret123", confirm: "Secret123", ...over };
    await userEvent.type(screen.getByLabelText("Full name"), v.name);
    await userEvent.type(screen.getByLabelText("Email"), v.email);
    await userEvent.type(screen.getByLabelText("Password"), v.pw);
    await userEvent.type(screen.getByLabelText("Confirm password"), v.confirm);
    await userEvent.click(screen.getByRole("button", { name: "Create account" }));
  }

  it("creates the account and moves on to sign-in with the email prefilled", async () => {
    authApi.register.mockResolvedValue({ id: 9 });
    renderPage(<Register />, { path: "/register", route: "/register" });
    await fill();
    await waitFor(() => expect(screen.getByTestId("elsewhere")).toHaveTextContent("/login"));
    expect(screen.getByTestId("state")).toHaveTextContent("ada@example.com");
    expect(authApi.register).toHaveBeenCalledWith({ fullName: "Ada Lovelace", email: "ada@example.com", password: "Secret123" });
  });

  it("shows an already-registered email next to the email field", async () => {
    authApi.register.mockRejectedValue(apiError(409, "An account with this email already exists"));
    renderPage(<Register />, { path: "/register", route: "/register" });
    await fill();
    expect(await screen.findByText("An account with this email already exists")).toBeInTheDocument();
  });

  it("does not call the server when the form is invalid", async () => {
    renderPage(<Register />, { path: "/register", route: "/register" });
    await fill({ confirm: "Mismatch1" });
    expect(screen.getByText("Passwords do not match")).toBeInTheDocument();
    expect(authApi.register).not.toHaveBeenCalled();
  });
});

describe("Profile page", () => {
  it("validates a password change", () => {
    expect(validatePasswordChange({ current: "Old12345", next: "New12345", confirm: "New12345" })).toEqual({});
    expect(validatePasswordChange({ current: "", next: "New12345", confirm: "New12345" }).current).toBeTruthy();
    expect(validatePasswordChange({ current: "Old12345", next: "Old12345", confirm: "Old12345" }).next).toMatch(/different/);
    expect(validatePasswordChange({ current: "Old12345", next: "short1", confirm: "short1" }).next).toBeTruthy();
    expect(validatePasswordChange({ current: "Old12345", next: "New12345", confirm: "Other" }).confirm).toBeTruthy();
  });

  it("shows account details and role badges", () => {
    renderPage(<Profile />, { path: "/profile", route: "/profile", user: USERS.analyst });
    expect(screen.getByText("analyst@fraudnova.local")).toBeInTheDocument();
    expect(screen.getByText("ACC-ANALYST1")).toBeInTheDocument();
    expect(screen.getByText("Fraud analyst")).toBeInTheDocument();
  });

  it("saves a new name only when it changed", async () => {
    usersApi.updateMe.mockResolvedValue({ ...USERS.user, fullName: "Ada King" });
    renderPage(<Profile />, { path: "/profile", route: "/profile", user: USERS.user });
    const save = screen.getByRole("button", { name: "Save changes" });
    expect(save).toBeDisabled();
    const input = screen.getByLabelText("Full name");
    await userEvent.clear(input);
    await userEvent.type(input, "Ada King");
    await userEvent.click(save);
    await waitFor(() => expect(usersApi.updateMe).toHaveBeenCalledWith("Ada King"));
    expect(await screen.findByText("Profile updated.")).toBeInTheDocument();
  });

  async function changePassword(current, next, confirm = next) {
    await userEvent.type(screen.getByLabelText("Current password"), current);
    await userEvent.type(screen.getByLabelText("New password"), next);
    await userEvent.type(screen.getByLabelText("Confirm new password"), confirm);
    await userEvent.click(screen.getByRole("button", { name: "Change password" }));
  }

  it("changes the password and clears the form", async () => {
    usersApi.changePassword.mockResolvedValue({});
    renderPage(<Profile />, { path: "/profile", route: "/profile", user: USERS.user });
    await changePassword("Old12345", "New12345");
    await waitFor(() => expect(usersApi.changePassword).toHaveBeenCalledWith("Old12345", "New12345"));
    expect(await screen.findByText("Password changed.")).toBeInTheDocument();
    expect(screen.getByLabelText("Current password")).toHaveValue("");
  });

  it("puts a wrong-current-password error on the right field (and does not sign the user out)", async () => {
    usersApi.changePassword.mockRejectedValue(apiError(400, "Current password is incorrect"));
    renderPage(<Profile />, { path: "/profile", route: "/profile", user: USERS.user });
    await changePassword("Wrong1234", "New12345");
    expect(await screen.findByText("Current password is incorrect")).toBeInTheDocument();
    expect(screen.queryByTestId("elsewhere")).not.toBeInTheDocument();
  });

  it("does not call the server for an invalid new password", async () => {
    renderPage(<Profile />, { path: "/profile", route: "/profile", user: USERS.user });
    await changePassword("Old12345", "short");
    expect(usersApi.changePassword).not.toHaveBeenCalled();
  });

  it("remembers the table density preference", async () => {
    renderPage(<Profile />, { path: "/profile", route: "/profile", user: USERS.user });
    await userEvent.click(screen.getByRole("button", { name: "Compact" }));
    expect(localStorage.getItem("fn.density")).toBe("compact");
    expect(document.body.dataset.density).toBe("compact");
  });
});
