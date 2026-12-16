import { AlertTriangle, ShieldAlert } from "lucide-react";
import { categoryTone, scoreTone, statusTone } from "../../utils/risk";
import { humanize } from "../../utils/format";

export function Badge({ tone = "neutral", children }) {
  return <span className={`fn-badge ${tone}`}>{children}</span>;
}

export function RiskBadge({ category }) {
  if (!category) return <Badge>-</Badge>;
  return <Badge tone={categoryTone(category)}>{humanize(category)}</Badge>;
}

/** Works for transaction status, alert status, decision, verdict and payment status. */
export function StatusBadge({ status }) {
  if (!status) return <Badge>-</Badge>;
  return <Badge tone={statusTone(status)}>{humanize(status)}</Badge>;
}

export function RiskBar({ score }) {
  const value = Number.isFinite(Number(score)) ? Math.max(0, Math.min(100, Number(score))) : null;
  const tone = scoreTone(value);
  return (
    <div className="fn-riskbar" title={value === null ? "No score" : `Risk score ${value}/100`}>
      <div className="fn-riskbar-track"><div className={`fn-riskbar-fill ${tone}`} style={{ width: `${value ?? 0}%` }} /></div>
      <span className="fn-riskbar-num">{value ?? "-"}</span>
    </div>
  );
}

export function SeverityIcon({ severity }) {
  const high = severity === "CRITICAL" || severity === "HIGH";
  const Icon = severity === "CRITICAL" ? ShieldAlert : AlertTriangle;
  return (
    <span className={`fn-chip ${high ? (severity === "CRITICAL" ? "danger" : "orange") : "warning"}`} style={{ width: 34, height: 34 }} title={humanize(severity)}>
      <Icon size={17} aria-label={humanize(severity)} />
    </span>
  );
}
