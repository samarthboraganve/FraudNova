import { RefreshCw } from "lucide-react";
import { fraudApi } from "../api/services";
import { useAuth } from "../auth/AuthContext";
import { useAsync } from "../hooks/useAsync";
import PageHeader from "../components/ui/PageHeader";
import Card from "../components/ui/Card";
import StatCard from "../components/ui/StatCard";
import { ErrorState } from "../components/ui/States";
import DonutChart from "../components/charts/DonutChart";
import BarList from "../components/charts/BarList";
import TrendChart from "../components/charts/TrendChart";
import RulesPanel from "../components/domain/RulesPanel";
import PolicyPanel from "../components/domain/PolicyPanel";
import { formatDateTime, formatNumber } from "../utils/format";

const CATEGORY_COLORS = { LOW: "#16a34a", MEDIUM: "#f5a524", HIGH: "#ea580c", CRITICAL: "#dc2626" };
const DECISION_TONE = { ALLOW: "success", REVIEW: "warning", BLOCK: "danger" };

export default function RiskAnalytics() {
  const { isAdmin } = useAuth();
  const analytics = useAsync(() => fraudApi.analytics(), []);
  const model = useAsync(() => fraudApi.model(), []);
  const a = analytics.data;
  const m = model.data;
  const totalDecisions = a ? Object.values(a.byDecision).reduce((s, v) => s + v, 0) || 1 : 1;
  const maxHits = Math.max(...(a?.topRules || []).map((r) => r.hits), 1);
  const pct = (v) => (v === undefined || v === null ? "-" : `${(v * 100).toFixed(1)}%`);

  return (
    <>
      <PageHeader title="Risk Analytics" subtitle="Detection metrics, rule performance and model health"
        actions={<button type="button" className="btn btn-outline-secondary" onClick={() => { analytics.reload(); model.reload(); }}><RefreshCw size={16} /> Refresh</button>} />
      {analytics.error && <ErrorState error={analytics.error} onRetry={analytics.reload} />}

      {a && (
        <>
          <div className="fn-grid stats mb-3">
            <StatCard label="Assessments" value={formatNumber(a.totalAssessments)} />
            <StatCard label="High-risk" tone="orange" value={formatNumber(a.highRiskCount)} />
            <StatCard label="Open alerts" tone="danger" value={formatNumber(a.openAlerts)} />
            <StatCard label="Average risk score" tone="info" value={a.averageFinalScore.toFixed(1)} hint="out of 100" />
          </div>
          <div className="fn-grid split mb-3">
            <Card title="Risk category distribution">
              <DonutChart data={Object.entries(a.byCategory).map(([name, value]) => ({ name, value, color: CATEGORY_COLORS[name] }))} />
            </Card>
            <Card title="Assessments, last 7 days">
              <TrendChart data={a.last7Days} series={[{ key: "total", label: "Assessed", color: "#2563eb" }, { key: "highRisk", label: "High / critical", color: "#dc2626" }]} />
            </Card>
          </div>
          <div className="fn-grid two mb-3">
            <Card title="Decisions">
              <BarList items={Object.entries(a.byDecision).map(([name, value]) => ({ label: name, value: `${formatNumber(value)} (${Math.round((value / totalDecisions) * 100)}%)`, percent: (value / totalDecisions) * 100, tone: DECISION_TONE[name] === "danger" ? "danger" : DECISION_TONE[name] === "success" ? "success" : "warning" }))} />
            </Card>
            <Card title="Most frequent rules">
              <BarList items={a.topRules.map((r) => ({ label: r.ruleCode, value: formatNumber(r.hits), percent: (r.hits / maxHits) * 100 }))} emptyText="No rules have fired yet." />
            </Card>
          </div>
        </>
      )}

      <div className="fn-grid two mb-3">
        <Card title="ML model health">
          {model.error && <ErrorState error={model.error} onRetry={model.reload} compact />}
          {m && (
            <>
              <div className="fn-metric-grid mb-3">
                <div className="fn-metric"><strong style={{ color: "var(--fn-success)" }}>{pct(m.metrics?.precision)}</strong><span>Precision</span></div>
                <div className="fn-metric"><strong style={{ color: "var(--fn-info)" }}>{pct(m.metrics?.recall)}</strong><span>Recall</span></div>
                <div className="fn-metric"><strong style={{ color: "var(--fn-accent)" }}>{pct(m.metrics?.f1)}</strong><span>F1 score</span></div>
                <div className="fn-metric"><strong style={{ color: "var(--fn-warning)" }}>{m.metrics?.rocAuc?.toFixed(3) ?? "-"}</strong><span>ROC-AUC</span></div>
              </div>
              <dl className="fn-kv">
                <dt>Version</dt><dd>{m.modelVersion}</dd><dt>Algorithm</dt><dd>{m.algorithm}</dd>
                <dt>Trained</dt><dd>{formatDateTime(m.trainedAt)}</dd><dt>Data</dt><dd className="muted">{m.dataset?.source}</dd>
              </dl>
              <p className="muted mt-3 mb-0" style={{ fontSize: 12.5 }}>Measured on simulated data; real-world performance would be lower.</p>
            </>
          )}
        </Card>
        <RulesPanel canEdit={isAdmin} />
      </div>
      <PolicyPanel canEdit={isAdmin} />
    </>
  );
}
