import { createContext, useCallback, useContext, useEffect, useMemo, useState } from "react";
import { authApi } from "../api/services";
import { setUnauthorizedHandler, tokenStore } from "../api/client";

const USER_KEY = "fn.user";
export const NOTICE_KEY = "fn.notice";
const AuthContext = createContext(null);

export function decodeJwt(token) {
  try {
    const part = token.split(".")[1].replace(/-/g, "+").replace(/_/g, "/");
    return JSON.parse(atob(part.padEnd(Math.ceil(part.length / 4) * 4, "=")));
  } catch {
    return null;
  }
}

export function isExpired(token, now = Date.now()) {
  const payload = token ? decodeJwt(token) : null;
  return !payload?.exp || payload.exp * 1000 <= now;
}

function loadSession() {
  const token = tokenStore.get();
  let user = null;
  try {
    user = JSON.parse(sessionStorage.getItem(USER_KEY));
  } catch {
    user = null;
  }
  if (!token || !user || isExpired(token)) {
    tokenStore.clear();
    sessionStorage.removeItem(USER_KEY);
    return null;
  }
  return { token, user };
}

export function AuthProvider({ children }) {
  const [session, setSession] = useState(loadSession);

  const logout = useCallback((reason) => {
    tokenStore.clear();
    sessionStorage.removeItem(USER_KEY);
    if (reason === "expired") sessionStorage.setItem(NOTICE_KEY, "Your session expired. Please sign in again.");
    setSession(null);
  }, []);

  // any 401 from the API (token expired or revoked) signs the user out
  useEffect(() => {
    setUnauthorizedHandler(() => logout("expired"));
    return () => setUnauthorizedHandler(null);
  }, [logout]);

  useEffect(() => {
    if (!session) return undefined;
    const timer = setInterval(() => { if (isExpired(session.token)) logout("expired"); }, 30000);
    return () => clearInterval(timer);
  }, [session, logout]);

  const login = useCallback(async (email, password) => {
    const result = await authApi.login(email, password);
    tokenStore.set(result.accessToken);
    sessionStorage.setItem(USER_KEY, JSON.stringify(result.user));
    sessionStorage.removeItem(NOTICE_KEY);
    setSession({ token: result.accessToken, user: result.user });
    return result.user;
  }, []);

  const updateUser = useCallback((user) => {
    sessionStorage.setItem(USER_KEY, JSON.stringify(user));
    setSession((s) => (s ? { ...s, user } : s));
  }, []);

  const value = useMemo(() => {
    const user = session?.user || null;
    const roles = user?.roles || [];
    return {
      user, roles, isAuthenticated: !!session,
      hasRole: (...wanted) => wanted.some((r) => roles.includes(r)),
      isAdmin: roles.includes("ADMIN"),
      isStaff: roles.includes("ADMIN") || roles.includes("FRAUD_ANALYST"),
      login, logout, updateUser,
    };
  }, [session, login, logout, updateUser]);

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error("useAuth must be used inside <AuthProvider>");
  return ctx;
}
