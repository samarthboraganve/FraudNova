import { AxiosError } from "axios";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { api, setUnauthorizedHandler, toApiError, tokenStore } from "../api/client";

const original = api.defaults.adapter;
afterEach(() => { api.defaults.adapter = original; setUnauthorizedHandler(null); });

function respondWith(status, data = {}) {
  api.defaults.adapter = async (config) => {
    const response = { status, data, config, headers: {}, statusText: "" };
    if (status >= 400) throw new AxiosError("fail", "ERR_BAD_REQUEST", config, {}, response);
    return response;
  };
}

describe("api client", () => {
  beforeEach(() => tokenStore.clear());

  it("sends the stored token as a Bearer header", async () => {
    tokenStore.set("abc.def.ghi");
    let seen;
    api.defaults.adapter = async (config) => { seen = config.headers.Authorization; return { status: 200, data: {}, config, headers: {} }; };
    await api.get("/api/users/me");
    expect(seen).toBe("Bearer abc.def.ghi");
  });

  it("sends no Authorization header when signed out", async () => {
    let seen = "unset";
    api.defaults.adapter = async (config) => { seen = config.headers.Authorization; return { status: 200, data: {}, config, headers: {} }; };
    await api.get("/api/x");
    expect(seen).toBeUndefined();
  });

  it("calls the unauthorized handler on a 401 from a protected endpoint", async () => {
    const handler = vi.fn();
    setUnauthorizedHandler(handler);
    respondWith(401);
    await expect(api.get("/api/transactions")).rejects.toBeTruthy();
    expect(handler).toHaveBeenCalledTimes(1);
  });

  it("does NOT treat a 401 from login as an expired session", async () => {
    const handler = vi.fn();
    setUnauthorizedHandler(handler);
    respondWith(401);
    await expect(api.post("/api/auth/login", {})).rejects.toBeTruthy();
    expect(handler).not.toHaveBeenCalled();
  });

  it("does not sign the user out on 403 or 503", async () => {
    const handler = vi.fn();
    setUnauthorizedHandler(handler);
    for (const status of [403, 503]) { respondWith(status); await expect(api.get("/api/fraud/model")).rejects.toBeTruthy(); }
    expect(handler).not.toHaveBeenCalled();
  });
});

describe("toApiError", () => {
  it("uses the server's message and field errors", () => {
    const e = toApiError({ response: { status: 400, data: { message: "Validation failed", fieldErrors: { amount: "bad" } } } });
    expect(e).toEqual({ status: 400, message: "Validation failed", fieldErrors: { amount: "bad" } });
  });
  it("falls back to a friendly message by status", () => {
    expect(toApiError({ response: { status: 503, data: {} } }).message).toMatch(/unavailable/i);
    expect(toApiError({ response: { status: 418, data: null } }).message).toBe("Request failed (418).");
  });
  it("explains network failures and timeouts", () => {
    expect(toApiError({ request: {} }).message).toMatch(/cannot reach the server/i);
    expect(toApiError({ code: "ECONNABORTED" }).message).toMatch(/too long/i);
    expect(toApiError(new Error("boom")).message).toBe("boom");
  });
});
