const dateTime = new Intl.DateTimeFormat("en-IN", { day: "2-digit", month: "short", year: "numeric", hour: "2-digit", minute: "2-digit" });

export function formatCurrency(amount, currency = "INR") {
  if (amount === null || amount === undefined || Number.isNaN(Number(amount))) return "-";
  try {
    return new Intl.NumberFormat("en-IN", { style: "currency", currency, maximumFractionDigits: 2 }).format(Number(amount));
  } catch {
    return `${currency} ${Number(amount).toFixed(2)}`;
  }
}

/** 1250000 -> "12.5 L", 24000000 -> "2.4 Cr" (Indian grouping), used where space is tight (stat cards). */
export function formatCompactCurrency(amount, currency = "INR") {
  const n = Number(amount);
  if (!Number.isFinite(n)) return "-";
  const symbol = currency === "INR" ? "₹" : `${currency} `;
  const abs = Math.abs(n);
  if (abs >= 1e7) return `${symbol}${(n / 1e7).toFixed(2)} Cr`;
  if (abs >= 1e5) return `${symbol}${(n / 1e5).toFixed(2)} L`;
  if (abs >= 1e3) return `${symbol}${(n / 1e3).toFixed(1)}K`;
  return `${symbol}${n.toFixed(0)}`;
}

export function formatNumber(n) {
  return Number.isFinite(Number(n)) ? new Intl.NumberFormat("en-IN").format(Number(n)) : "-";
}

export function formatPercent(value, digits = 1) {
  return Number.isFinite(Number(value)) ? `${Number(value).toFixed(digits)}%` : "-";
}

export function formatDateTime(iso) {
  if (!iso) return "-";
  const d = new Date(iso);
  return Number.isNaN(d.getTime()) ? "-" : dateTime.format(d);
}

export function timeAgo(iso, now = Date.now()) {
  if (!iso) return "-";
  const seconds = Math.round((now - new Date(iso).getTime()) / 1000);
  if (Number.isNaN(seconds)) return "-";
  if (seconds < 5) return "just now";
  if (seconds < 60) return `${seconds}s ago`;
  const minutes = Math.round(seconds / 60);
  if (minutes < 60) return `${minutes} min ago`;
  const hours = Math.round(minutes / 60);
  if (hours < 24) return `${hours} h ago`;
  const days = Math.round(hours / 24);
  return days < 30 ? `${days} d ago` : formatDateTime(iso);
}

/** TXN-7f3a9c21-… (40 chars) -> TXN-7f3a9c21…  for tables; the full id is shown in details and titles. */
export function shortId(id) {
  if (!id) return "-";
  return id.length > 13 ? `${id.slice(0, 12)}…` : id;
}

export function initials(name) {
  return (name || "?").split(/\s+/).filter(Boolean).slice(0, 2).map((p) => p[0].toUpperCase()).join("") || "?";
}

export function humanize(value) {
  return (value || "").toString().toLowerCase().replace(/_/g, " ").replace(/^\w/, (c) => c.toUpperCase());
}

export const TXN_ID_PATTERN = /TXN-[0-9a-fA-F-]{36}/;
