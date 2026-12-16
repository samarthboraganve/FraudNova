import { defineConfig } from "vitest/config";
import react from "@vitejs/plugin-react";

// In development the browser talks to Vite (5173) and Vite forwards /api to the gateway, so there is no CORS to configure.
// In Docker, nginx does the same job (see nginx.conf).
export default defineConfig({
  plugins: [react()],
  server: {
    port: 5173,
    proxy: { "/api": { target: process.env.VITE_PROXY_TARGET || "http://localhost:8080", changeOrigin: true } },
  },
  test: { environment: "jsdom", globals: true, setupFiles: "./src/test/setup.js", css: false },
});
