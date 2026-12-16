import axios from "axios";

const TOKEN_KEY = "fn.token";

// sessionStorage: the token disappears when the tab closes. (An httpOnly cookie would resist XSS better, but needs backend changes.)
export const tokenStore = {
  get: () => sessionStorage.getItem(TOKEN_KEY),
  set: (token) => sessionStorage.setItem(TOKEN_KEY, token),
  clear: () => sessionStorage.removeItem(TOKEN_KEY),
};

let unauthorizedHandler = null;
export function setUnauthorizedHandler(handler) {
  unauthorizedHandler = handler;
}

export const api = axios.create({ baseURL: import.meta.env.VITE_API_BASE || "", timeout: 30000 });

api.interceptors.request.use((config) => {
  const token = tokenStore.get();
  if (token) config.headers.Authorization = `Bearer ${token}`;
  return config;
});

api.interceptors.response.use(
  (response) => response,
  (error) => {
    const status = error.response?.status;
    const url = error.config?.url || "";
    // 401 on login/register means "wrong credentials", not "session expired"
    if (status === 401 && !url.startsWith("/api/auth/") && unauthorizedHandler) unauthorizedHandler();
    return Promise.reject(error);
  }
);

const FALLBACK = {
  400: "The request was not valid.", 401: "You are not signed in.", 403: "You do not have permission to do that.",
  404: "Not found.", 409: "That conflicts with existing data.", 422: "Some values are not valid.",
  500: "Something went wrong on the server.", 503: "That service is unavailable right now.",
};

/** Turns any Axios error into { status, message, fieldErrors } so screens never touch raw errors. */
export function toApiError(error) {
  if (error?.response) {
    const { status, data } = error.response;
    return {
      status,
      message: (data && data.message) || FALLBACK[status] || `Request failed (${status}).`,
      fieldErrors: (data && data.fieldErrors) || {},
    };
  }
  if (error?.code === "ECONNABORTED") return { status: 0, message: "The server took too long to answer.", fieldErrors: {} };
  if (error?.request) return { status: 0, message: "Cannot reach the server. Check that the gateway is running.", fieldErrors: {} };
  return { status: 0, message: error?.message || "Unexpected error.", fieldErrors: {} };
}
