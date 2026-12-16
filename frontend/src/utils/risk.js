// Visual tones only. The authoritative category and decision always come from the backend policy.
export const CATEGORY_TONE = { LOW: "success", MEDIUM: "warning", HIGH: "orange", CRITICAL: "danger" };
export const STATUS_TONE = {
  UNDER_ANALYSIS: "info", APPROVED: "success", FLAGGED: "warning", BLOCKED: "danger",
  OPEN: "warning", INVESTIGATING: "info", CLOSED: "neutral",
  ALLOW: "success", REVIEW: "warning", BLOCK: "danger",
  FRAUD: "danger", LEGITIMATE: "success", UNDECIDED: "neutral",
  SUCCESS: "success", FAILED: "danger",
};

export function scoreTone(score) {
  const s = Number(score);
  if (!Number.isFinite(s)) return "neutral";
  if (s >= 80) return "danger";
  if (s >= 60) return "orange";
  if (s >= 30) return "warning";
  return "success";
}

export function categoryTone(category) {
  return CATEGORY_TONE[category] || "neutral";
}

export function statusTone(status) {
  return STATUS_TONE[status] || "neutral";
}

export const ROLE_LABELS = { ADMIN: "Admin", FRAUD_ANALYST: "Fraud analyst", USER: "User" };
