import "@testing-library/jest-dom/vitest";
import { afterEach, beforeEach } from "vitest";
import { cleanup } from "@testing-library/react";

// Recharts measures its container with ResizeObserver, which jsdom does not have.
globalThis.ResizeObserver = class { observe() {} unobserve() {} disconnect() {} };

beforeEach(() => { sessionStorage.clear(); localStorage.clear(); });
afterEach(() => cleanup());
