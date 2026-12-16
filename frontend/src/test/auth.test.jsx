import { act, render, screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { MemoryRouter, Route, Routes } from "react-router-dom";
import { beforeEach, describe, expect, it, vi } from "vitest";
import { AuthProvider, decodeJwt, isExpired, NOTICE_KEY, useAuth } from "../auth/AuthContext";
import ProtectedRoute from "../auth/ProtectedRoute";
import { makeToken, USERS } from "./utils";

vi.mock("../api/services", () => ({ authApi: { login: vi.fn() } }));
import { authApi } from "../api/services";

function Whoami() {
  const { user, isAuthenticated, isStaff, isAdmin, login, logout } = useAuth();
  return (
    <div>
      <span data-testid="who">{isAuthenticated ? user.fullName : "nobody"}</span>
      <span data-testid="flags">{`${isStaff}-${isAdmin}`}</span>
      <button onClick={() => login("a@b.c", "pw")}>login</button>
      <button onClick={() => logout()}>logout</button>
    </div>
  );
}
const renderWho = () => render(<AuthProvider><Whoami /></AuthProvider>);

describe("jwt helpers", () => {
  it("decodes a payload and detects expiry", () => {
    expect(decodeJwt(makeToken(2000000000)).exp).toBe(2000000000);
    expect(decodeJwt("garbage")).toBeNull();
    expect(isExpired(makeToken(Math.floor(Date.now() / 1000) + 60))).toBe(false);
    expect(isExpired(makeToken(Math.floor(Date.now() / 1000) - 60))).toBe(true);
    expect(isExpired(null)).toBe(true);
    expect(isExpired("not-a-jwt")).toBe(true);
  });
});

describe("AuthProvider", () => {
  beforeEach(() => vi.clearAllMocks());

  it("starts signed out", () => {
    renderWho();
    expect(screen.getByTestId("who")).toHaveTextContent("nobody");
  });

  it("restores a valid session from sessionStorage", () => {
    sessionStorage.setItem("fn.token", makeToken());
    sessionStorage.setItem("fn.user", JSON.stringify(USERS.admin));
    renderWho();
    expect(screen.getByTestId("who")).toHaveTextContent("Platform Admin");
    expect(screen.getByTestId("flags")).toHaveTextContent("true-true");
  });

  it("discards an expired stored session", () => {
    sessionStorage.setItem("fn.token", makeToken(Math.floor(Date.now() / 1000) - 10));
    sessionStorage.setItem("fn.user", JSON.stringify(USERS.admin));
    renderWho();
    expect(screen.getByTestId("who")).toHaveTextContent("nobody");
    expect(sessionStorage.getItem("fn.token")).toBeNull();
  });

  it("stores the session on login and clears it on logout", async () => {
    authApi.login.mockResolvedValue({ accessToken: makeToken(), user: USERS.analyst });
    renderWho();
    await userEvent.click(screen.getByText("login"));
    await waitFor(() => expect(screen.getByTestId("who")).toHaveTextContent("Fraud Analyst"));
    expect(screen.getByTestId("flags")).toHaveTextContent("true-false");
    expect(sessionStorage.getItem("fn.token")).toBeTruthy();
    await userEvent.click(screen.getByText("logout"));
    expect(screen.getByTestId("who")).toHaveTextContent("nobody");
    expect(sessionStorage.getItem("fn.token")).toBeNull();
  });

  it("a plain user is neither staff nor admin", () => {
    sessionStorage.setItem("fn.token", makeToken());
    sessionStorage.setItem("fn.user", JSON.stringify(USERS.user));
    renderWho();
    expect(screen.getByTestId("flags")).toHaveTextContent("false-false");
  });

  it("signs out with a notice when the API reports an expired token", async () => {
    sessionStorage.setItem("fn.token", makeToken());
    sessionStorage.setItem("fn.user", JSON.stringify(USERS.admin));
    renderWho();
    expect(screen.getByTestId("who")).toHaveTextContent("Platform Admin");

    const { api } = await import("../api/client");
    const original = api.defaults.adapter;
    api.defaults.adapter = async (config) => { const err = new Error("401"); err.config = config; err.response = { status: 401, data: {} }; throw err; };
    await act(async () => { await api.get("/api/transactions").catch(() => {}); });
    api.defaults.adapter = original;

    expect(screen.getByTestId("who")).toHaveTextContent("nobody");
    expect(sessionStorage.getItem(NOTICE_KEY)).toMatch(/session expired/i);
  });
});

describe("ProtectedRoute", () => {
  const tree = (path) => (
    <MemoryRouter initialEntries={[path]}>
      <AuthProvider>
        <Routes>
          <Route path="/login" element={<div>login page</div>} />
          <Route element={<ProtectedRoute />}><Route path="/home" element={<div>home</div>} /></Route>
          <Route element={<ProtectedRoute roles={["ADMIN"]} />}><Route path="/admin" element={<div>admin area</div>} /></Route>
        </Routes>
      </AuthProvider>
    </MemoryRouter>
  );
  const signInAs = (u) => { sessionStorage.setItem("fn.token", makeToken()); sessionStorage.setItem("fn.user", JSON.stringify(u)); };

  it("sends anonymous visitors to the login page", () => {
    render(tree("/home"));
    expect(screen.getByText("login page")).toBeInTheDocument();
  });
  it("lets a signed-in user through", () => {
    signInAs(USERS.user);
    render(tree("/home"));
    expect(screen.getByText("home")).toBeInTheDocument();
  });
  it("blocks a user without the required role", () => {
    signInAs(USERS.user);
    render(tree("/admin"));
    expect(screen.queryByText("admin area")).not.toBeInTheDocument();
    expect(screen.getByText(/do not have access/i)).toBeInTheDocument();
  });
  it("admits a user with the required role", () => {
    signInAs(USERS.admin);
    render(tree("/admin"));
    expect(screen.getByText("admin area")).toBeInTheDocument();
  });
});
