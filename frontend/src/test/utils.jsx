import { render } from "@testing-library/react";
import { MemoryRouter, Route, Routes, useLocation } from "react-router-dom";
import { AuthProvider } from "../auth/AuthContext";
import { ToastProvider } from "../components/ui/Toast";

export function makeToken(exp = Math.floor(Date.now() / 1000) + 3600) {
  const b64 = (o) => btoa(JSON.stringify(o)).replace(/=+$/, "").replace(/\+/g, "-").replace(/\//g, "_");
  return `${b64({ alg: "HS256" })}.${b64({ sub: "1", exp })}.signature`;
}

const base = { enabled: true, lastLoginAt: "2026-11-24T10:00:00Z", createdAt: "2026-11-01T09:00:00Z" };
export const USERS = {
  admin: { ...base, id: 1, email: "admin@fraudnova.local", fullName: "Platform Admin", accountRef: "ACC-ADMIN001", roles: ["ADMIN"] },
  analyst: { ...base, id: 2, email: "analyst@fraudnova.local", fullName: "Fraud Analyst", accountRef: "ACC-ANALYST1", roles: ["FRAUD_ANALYST"] },
  user: { ...base, id: 3, email: "ada@example.com", fullName: "Ada Lovelace", accountRef: "ACC-ADA00001", roles: ["USER"] },
};

export function signIn(user) {
  sessionStorage.setItem("fn.token", makeToken());
  sessionStorage.setItem("fn.user", JSON.stringify(user));
}

function Probe() {
  const location = useLocation();
  return <div data-testid="elsewhere">{location.pathname + location.search}<span data-testid="state">{JSON.stringify(location.state)}</span></div>;
}

/** Renders `ui` at `route` inside the real providers. Navigation to any other path shows <Probe /> so tests can assert it. */
export function renderPage(ui, { route = "/", path = "/", user } = {}) {
  if (user) signIn(user);
  return render(
    <MemoryRouter initialEntries={[route]}>
      <ToastProvider>
        <AuthProvider>
          <Routes>
            <Route path={path} element={ui} />
            <Route path="*" element={<Probe />} />
          </Routes>
        </AuthProvider>
      </ToastProvider>
    </MemoryRouter>
  );
}

export const apiError = (status, message, fieldErrors) => ({ response: { status, data: { message, fieldErrors } } });
