import { formatNumber } from "./format";

export const FEATURE_LABELS = {
  amount: "Amount",
  amountToAvgRatio: "Amount vs account average",
  hourOfDay: "Hour of day (UTC)",
  dayOfWeek: "Day of week",
  txnCount10m: "Transactions in last 10 min",
  txnCount1h: "Transactions in last hour",
  txnCount24h: "Transactions in last 24 h",
  failedAttempts1h: "Failed attempts (1 h)",
  newDevice: "New device",
  countryMismatch: "Unusual country",
  merchantCategory: "Merchant category",
};

const DAYS = ["Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"];

export function featureLabel(feature) {
  return FEATURE_LABELS[feature] || feature;
}

export function featureValue(feature, value) {
  if (value === null || value === undefined) return "-";
  if (typeof value === "boolean") return value ? "Yes" : "No";
  if (feature === "amountToAvgRatio") return `${Number(value).toFixed(2)}x`;
  if (feature === "amount") return formatNumber(value);
  if (feature === "hourOfDay") return `${String(value).padStart(2, "0")}:00`;
  if (feature === "dayOfWeek") return DAYS[Number(value) - 1] || String(value);
  return String(value);
}
