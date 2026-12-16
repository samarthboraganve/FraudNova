import { useNavigate, Link } from "react-router-dom";
import { Activity, Ban, Bell, CheckCircle2, Flag, Percent, RefreshCw, ShieldAlert, Wallet } from "lucide-react";
import { fraudApi, transactionsApi } from "../api/services";
import { useAsync } from "../hooks/useAsync";
import PageHeader from "../components/ui/PageHeader";
import Card from "../components/ui/Card";
import StatCard from "../components/ui/StatCard";
import DataTable from "../components/ui/DataTable";
import { RiskBar, SeverityIcon, StatusBadge } from "../components/ui/Badges";
import { ErrorState } from "../components/ui/States";
import DonutGauge from "../components/charts/DonutGauge";
import BarList from "../components/charts/BarList";
import TrendChart from "../components/charts/TrendChart";
import { formatCompactCurrency, formatCurrency, formatNumber, formatPercent, shortId, timeAgo } from "../utils/format";
import { scoreTone } from "../utils/risk";

const GAUGE_COLORS = { success: "var(--fn-success)", warning: "#f5a524", orange: "var(--fn-orange)", danger: "var(--fn-danger)", neutral: "var(--fn-neutral)" };

export default function AdminDashboard() {
  const navigate = useNavigate();
  const stats = useAsync(() => transactionsApi.stats(), []);
  const analytics = useAsync(() => fraudApi.analytics(), []);
  const alerts = useAsync(() => fraudApi.alerts({ status: "OPEN", size: 6 }), []);

  const s = stats.data;
  const a = analytics.data;
  const reloadAll = () => { stats.reload(); analytics.reload(); alerts.reload(); };
  const maxHits = Math.max(...(a?.topRules || []).map((r) => r.hits), 1);

  const columns = [
    { key: "sev", header: "Severity", render: (r) => <SeverityIcon severity={r.severity} />, width: 90 },
    { key: "alert", header: "Alert", render: (r) => (<div><div className="fw-semibold mono">{shortId(r.transactionId)}</div><div className="muted" style={{ fontSize: 12 }}>ALT-{r.id}</div></div>) },
    { key: "score", header: "Risk score", render: (r) => <RiskBar score={r.finalScore} /> },
    { key: "decision", header: "Decision", render: (r) => <StatusBadge status={r.decision} /> },
    { key: "status", header: "Status", render: (r) => <StatusBadge status={r.status} /> },
    { key: "time", header: "Raised", render: (r) => timeAgo(r.createdAt) },
  ];

  return (
    <>
      <PageHeader title="Admin Dashboard" subtitle="Real-time monitoring of transaction risk and fraud indications"
        actions={<button type="button" className="btn btn-outline-secondary" onClick={reloadAll}><RefreshCw size={16} /> Refresh</button>} />

      {stats.error && <div className="mb-3"><ErrorState error={stats.error} onRetry={stats.reload} compact /></div>}
      <div className="fn-grid stats mb-3">
        <StatCard label="Total Transactions" icon={Activity} value={formatNumber(s?.total)} loading={stats.loading} hint={s ? `${formatNumber(s.underAnalysis)} under analysis` : undefined} />
        <StatCard label="Total Amount" icon={Wallet} tone="info" value={formatCompactCurrency(s?.totalAmount)} loading={stats.loading} hint={s ? formatCurrency(s.totalAmount) : undefined} />
        <StatCard label="Approved" icon={CheckCircle2} tone="success" value={formatNumber(s?.approved)} loading={stats.loading} />
        <StatCard label="Flagged" icon={Flag} tone="warning" value={formatNumber(s?.flagged)} loading={stats.loading} hint="awaiting review" />
        <StatCard label="Blocked" icon={Ban} tone="danger" value={formatNumber(s?.blocked)} loading={stats.loading} />
        <StatCard label="Fraud Detection Rate" icon={Percent} tone="neutral" value={formatPercent(s?.fraudDetectionRate)} loading={stats.loading} hint="flagged + blocked of analysed" />
        <StatCard label="High-Risk Transactions" icon={ShieldAlert} tone="orange" value={formatNumber(a?.highRiskCount)} loading={analytics.loading} hint="HIGH and CRITICAL" />
        <StatCard label="Open Alerts" icon={Bell} tone="danger" value={formatNumber(a?.openAlerts)} loading={analytics.loading} hint="waiting for an analyst" />
      </div>

      <div className="fn-grid split mb-3">
        <Card title="Risk Health Score" action={<Link to="/analytics">View details</Link>}>
          {analytics.error ? <ErrorState error={analytics.error} onRetry={analytics.reload} compact /> : (
            <div className="d-flex flex-wrap gap-4 align-items-center">
              <div style={{ textAlign: "center" }}>
                <DonutGauge value={a ? Math.round(a.averageFinalScore) : 0} label="avg risk score" color={GAUGE_COLORS[scoreTone(a?.averageFinalScore)]} />
                <div className="muted mt-2">{a ? `${formatNumber(a.totalAssessments)} assessments` : ""}</div>
              </div>
              <div style={{ flex: 1, minWidth: 220 }}>
                <h3 className="fs-6 fw-semibold mb-3">Top contributors (rule hits)</h3>
                <BarList items={(a?.topRules || []).slice(0, 5).map((r) => ({ label: r.ruleCode, value: formatNumber(r.hits), percent: (r.hits / maxHits) * 100 }))} emptyText="No rules have fired yet." />
              </div>
            </div>
          )}
        </Card>
        <Card title="Risk Trend Timeline">
          {analytics.error ? <ErrorState error={analytics.error} onRetry={analytics.reload} compact /> : (
            <TrendChart data={a?.last7Days || []} series={[{ key: "total", label: "Assessed", color: "#2563eb" }, { key: "highRisk", label: "High / critical risk", color: "#dc2626" }]} />
          )}
        </Card>
      </div>

      <Card title="Recent Fraud Alerts" action={<Link to="/alerts">View all alerts</Link>} flush>
        {alerts.error ? <ErrorState error={alerts.error} onRetry={alerts.reload} compact /> : (
          <DataTable columns={columns} rows={alerts.data?.content} loading={alerts.loading} onRowClick={(r) => navigate(`/investigations/${r.transactionId}`)}
            emptyTitle="No open alerts" emptyHint="Transactions scored HIGH or CRITICAL show up here." />
        )}
      </Card>
    </>
  );
}
