// Shapes mirror the Java DTOs (TransactionResponse, AssessmentResponse, AlertResponse, CaseResponse, ...).
export const TXN_ID = "TXN-7f3a9c21-1b2d-4e5f-8a9b-0c1d2e3f4a5b";

export const transaction = (over = {}) => ({
  transactionId: TXN_ID, accountId: "ACC-ADA00001", maskedInstrument: "**** 4821", amount: 90000, currency: "INR",
  merchantName: "Gadget Palace", merchantCategory: "ELECTRONICS", country: "IN", city: "Bengaluru", deviceId: "web-1a2b3c4d",
  channel: "WEB", paymentStatus: "SUCCESS", status: "FLAGGED", occurredAt: "2026-11-25T10:00:00Z",
  createdAt: "2026-11-25T10:00:01Z", updatedAt: "2026-11-25T10:00:05Z",
  statusHistory: [
    { oldStatus: null, newStatus: "UNDER_ANALYSIS", reason: "Transaction received", changedAt: "2026-11-25T10:00:01Z" },
    { oldStatus: "UNDER_ANALYSIS", newStatus: "FLAGGED", reason: "Rule score 45/100 from HIGH_AMOUNT", changedAt: "2026-11-25T10:00:05Z" },
  ],
  ...over,
});

export const page = (content, over = {}) => ({ content, page: 0, size: 15, totalElements: content.length, totalPages: 1, ...over });

export const assessment = (over = {}) => ({
  transactionId: TXN_ID, accountId: "ACC-ADA00001", ruleScore: 45, mlProbability: 0.91, mlModelVersion: "v1.0.0", mlAvailable: true,
  finalScore: 72, riskCategory: "HIGH", decision: "REVIEW", explanation: "Rule score 45/100 from HIGH_AMOUNT +25. Final score 72 -> HIGH -> REVIEW.",
  detectedAt: "2026-11-25T10:00:04Z",
  ruleMatches: [{ ruleCode: "HIGH_AMOUNT", points: 25, detail: "Amount 90000.00 is at or above the limit of 50000" },
    { ruleCode: "UNUSUAL_LOCATION", points: 20, detail: "Country RU not seen in the last 30 days" }],
  alertId: 5, alertStatus: "OPEN", ...over,
});

export const explanation = () => ({
  baseValue: -3.2, baseProbability: 0.039, logOdds: 2.4, probability: 0.917, unit: "log-odds", modelVersion: "v1.0.0",
  factors: [
    { feature: "txnCount1h", value: 7, contribution: 3.1, direction: "increases", impactPercent: 52.4 },
    { feature: "newDevice", value: true, contribution: 1.4, direction: "increases", impactPercent: 23.6 },
    { feature: "merchantCategory", value: "GROCERY", contribution: -0.5, direction: "decreases", impactPercent: 8.4 },
    { feature: "hourOfDay", value: 14, contribution: 0, direction: "increases", impactPercent: 0 },
  ],
});

export const alert = (over = {}) => ({
  id: 5, transactionId: TXN_ID, accountId: "ACC-ADA00001", severity: "HIGH", status: "OPEN", finalScore: 72,
  riskCategory: "HIGH", decision: "REVIEW", createdAt: "2026-11-25T10:00:05Z", ...over,
});

export const caseObj = (over = {}) => ({
  id: 9, alertId: 5, transactionId: TXN_ID, severity: "HIGH", finalScore: 72, riskCategory: "HIGH", assignedAnalystId: 2,
  verdict: "UNDECIDED", openedAt: "2026-11-25T10:05:00Z", closedAt: null,
  notes: [{ id: 1, authorId: 2, note: "Called the customer.", createdAt: "2026-11-25T10:06:00Z" }], ...over,
});

export const assistantResult = (over = {}) => ({
  provider: "template", redactionLevel: "STANDARD", model: null,
  narrative: "Transaction TXN-7f3a scored 72/100 (HIGH) and the decision is REVIEW.",
  keyFindings: ["Rule HIGH_AMOUNT fired (+25 points).", "The model says 7 transaction(s) in the last hour raised the fraud risk (52.4% of the evidence)."],
  suggestedSteps: ["Confirm the purchase with the customer.", "Write your findings in the case notes before setting the verdict."],
  disclaimer: "AI-generated guidance to support, not replace, the analyst's judgement.", generatedAt: "2026-11-25T10:07:00Z", providerNote: null, ...over,
});

export const stats = () => ({ total: 120, totalAmount: 2400000, underAnalysis: 2, approved: 100, flagged: 12, blocked: 6, fraudDetectionRate: 15.25 });

export const analytics = () => ({
  totalAssessments: 118, byCategory: { LOW: 100, MEDIUM: 10, HIGH: 6, CRITICAL: 2 }, byDecision: { ALLOW: 100, REVIEW: 12, BLOCK: 6 },
  openAlerts: 4, highRiskCount: 8, averageFinalScore: 14.62,
  last7Days: [{ date: "2026-11-24", total: 40, highRisk: 3 }, { date: "2026-11-25", total: 78, highRisk: 5 }],
  topRules: [{ ruleCode: "HIGH_AMOUNT", hits: 11 }, { ruleCode: "RAPID_TRANSACTIONS", hits: 5 }],
});

export const modelInfo = () => ({ modelVersion: "v1.0.0", algorithm: "hist_gradient_boosting", trainedAt: "2026-11-22T06:00:00Z",
  metrics: { precision: 0.949, recall: 0.951, f1: 0.95, rocAuc: 0.995 }, dataset: { source: "synthetic" } });

export const rule = (over = {}) => ({ id: 1, code: "HIGH_AMOUNT", name: "Unusually high amount", description: "Amount exceeds a limit.", weight: 25,
  parameters: { amountThreshold: 50000, avgMultiplier: 5 }, enabled: true, updatedAt: "2026-11-20T10:00:00Z", ...over });

export const policy = () => ({ weightRule: 0.6, weightMl: 0.4, mediumThreshold: 30, highThreshold: 60, criticalThreshold: 80,
  reviewMinCategory: "MEDIUM", blockMinCategory: "CRITICAL", mlEnabled: true, mlTimeoutMs: 2000 });

export const userRow = (over = {}) => ({ id: 3, email: "ada@example.com", fullName: "Ada Lovelace", accountRef: "ACC-ADA00001", roles: ["USER"],
  enabled: true, lastLoginAt: "2026-11-24T10:00:00Z", createdAt: "2026-11-01T09:00:00Z", ...over });

export const notification = (over = {}) => ({ id: 1, type: "FRAUD_ALERT", title: `HIGH risk transaction ${TXN_ID}`,
  message: "Transaction scored 72 (HIGH) and was set to REVIEW.", channel: "IN_APP", createdAt: "2026-11-25T10:00:06Z", read: false, ...over });
