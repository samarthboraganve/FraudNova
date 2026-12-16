import { describe, expect, it } from "vitest";
import { formatCompactCurrency, formatCurrency, formatPercent, humanize, initials, shortId, timeAgo, TXN_ID_PATTERN } from "../utils/format";
import { categoryTone, scoreTone, statusTone } from "../utils/risk";
import { computeStats } from "../utils/stats";
import { featureLabel, featureValue } from "../utils/features";

describe("format", () => {
  it("formats rupees with Indian grouping", () => {
    expect(formatCurrency(1250000, "INR")).toContain("12,50,000");
    expect(formatCurrency(null)).toBe("-");
  });
  it("falls back for an unknown currency code", () => {
    expect(formatCurrency(10, "???")).toBe("??? 10.00");
  });
  it("compacts large amounts as lakh and crore", () => {
    expect(formatCompactCurrency(24000000)).toBe("₹2.40 Cr");
    expect(formatCompactCurrency(150000)).toBe("₹1.50 L");
    expect(formatCompactCurrency(2500)).toBe("₹2.5K");
    expect(formatCompactCurrency(120)).toBe("₹120");
    expect(formatCompactCurrency("abc")).toBe("-");
  });
  it("formats percentages", () => {
    expect(formatPercent(15.254)).toBe("15.3%");
    expect(formatPercent(undefined)).toBe("-");
  });
  it("describes elapsed time in words", () => {
    const now = Date.parse("2026-11-25T12:00:00Z");
    expect(timeAgo("2026-11-25T11:59:58Z", now)).toBe("just now");
    expect(timeAgo("2026-11-25T11:59:30Z", now)).toBe("30s ago");
    expect(timeAgo("2026-11-25T11:50:00Z", now)).toBe("10 min ago");
    expect(timeAgo("2026-11-25T09:00:00Z", now)).toBe("3 h ago");
    expect(timeAgo("2026-11-22T12:00:00Z", now)).toBe("3 d ago");
    expect(timeAgo(null)).toBe("-");
  });
  it("shortens long ids but keeps short ones", () => {
    expect(shortId("TXN-7f3a9c21-1b2d-4e5f-8a9b-0c1d2e3f4a5b")).toBe("TXN-7f3a9c21…");
    expect(shortId("TXN-1")).toBe("TXN-1");
    expect(shortId(undefined)).toBe("-");
  });
  it("builds initials and readable labels", () => {
    expect(initials("Ada King Lovelace")).toBe("AK");
    expect(initials("")).toBe("?");
    expect(humanize("UNDER_ANALYSIS")).toBe("Under analysis");
  });
  it("finds a transaction id inside a notification title", () => {
    expect("HIGH risk transaction TXN-7f3a9c21-1b2d-4e5f-8a9b-0c1d2e3f4a5b".match(TXN_ID_PATTERN)[0]).toBe("TXN-7f3a9c21-1b2d-4e5f-8a9b-0c1d2e3f4a5b");
  });
});

describe("risk tones", () => {
  it("maps scores to colours with the default thresholds", () => {
    expect([10, 30, 60, 80, 100].map(scoreTone)).toEqual(["success", "warning", "orange", "danger", "danger"]);
    expect(scoreTone(undefined)).toBe("neutral");
  });
  it("maps categories and statuses", () => {
    expect(categoryTone("CRITICAL")).toBe("danger");
    expect(categoryTone("???")).toBe("neutral");
    expect(statusTone("BLOCKED")).toBe("danger");
    expect(statusTone("APPROVED")).toBe("success");
    expect(statusTone("UNDER_ANALYSIS")).toBe("info");
  });
});

describe("computeStats", () => {
  it("aggregates a plain user's own transactions", () => {
    const s = computeStats([{ status: "APPROVED", amount: 100 }, { status: "APPROVED", amount: 50.5 }, { status: "FLAGGED", amount: 10 },
      { status: "BLOCKED", amount: 5 }, { status: "UNDER_ANALYSIS", amount: 1 }]);
    expect(s).toMatchObject({ total: 5, approved: 2, flagged: 1, blocked: 1, underAnalysis: 1 });
    expect(s.totalAmount).toBeCloseTo(166.5);
    expect(s.fraudDetectionRate).toBe(50);
  });
  it("handles an empty list", () => {
    expect(computeStats([])).toMatchObject({ total: 0, totalAmount: 0, fraudDetectionRate: 0 });
  });
});

describe("feature display", () => {
  it("labels and formats model features", () => {
    expect(featureLabel("txnCount1h")).toBe("Transactions in last hour");
    expect(featureLabel("somethingNew")).toBe("somethingNew");
    expect(featureValue("newDevice", true)).toBe("Yes");
    expect(featureValue("amountToAvgRatio", 12.4)).toBe("12.40x");
    expect(featureValue("hourOfDay", 3)).toBe("03:00");
    expect(featureValue("dayOfWeek", 5)).toBe("Fri");
    expect(featureValue("amount", null)).toBe("-");
  });
});
