import { useMemo, useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import { Activity, Ban, CheckCircle2, Clock, Flag, Percent, Plus, Wallet } from "lucide-react";
import { transactionsApi } from "../api/services";
import { useAuth } from "../auth/AuthContext";
import { useAsync } from "../hooks/useAsync";
import PageHeader from "../components/ui/PageHeader";
import Card from "../components/ui/Card";
import StatCard from "../components/ui/StatCard";
import DataTable from "../components/ui/DataTable";
import { StatusBadge } from "../components/ui/Badges";
import { ErrorState } from "../components/ui/States";
import DonutChart from "../components/charts/DonutChart";
import NewPaymentModal from "../components/domain/NewPaymentModal";
import { computeStats } from "../utils/stats";
import { formatCompactCurrency, formatCurrency, formatNumber, formatPercent, shortId, timeAgo } from "../utils/format";

export const transactionColumns = (showAccount = false) => [
  { key: "id", header: "Transaction", render: (t) => (<div><div className="fw-semibold mono">{shortId(t.transactionId)}</div><div className="muted" style={{ fontSize: 12 }}>{t.merchantName}</div></div>) },
  ...(showAccount ? [{ key: "account", header: "Account", render: (t) => <span className="mono">{t.accountId}</span> }] : []),
  { key: "amount", header: "Amount", align: "right", render: (t) => <span className="fw-semibold text-end-num">{formatCurrency(t.amount, t.currency)}</span> },
  { key: "where", header: "Location", render: (t) => `${t.city}, ${t.country}` },
  { key: "channel", header: "Channel", render: (t) => t.channel },
  { key: "payment", header: "Payment", render: (t) => <StatusBadge status={t.paymentStatus} /> },
  { key: "status", header: "Status", render: (t) => <StatusBadge status={t.status} /> },
  { key: "time", header: "When", render: (t) => timeAgo(t.createdAt) },
];

export default function TransactionDashboard() {
  const { isStaff, hasRole } = useAuth();
  const navigate = useNavigate();
  const [paying, setPaying] = useState(false);
  const canPay = hasRole("USER", "ADMIN");

  const stats = useAsync(() => (isStaff ? transactionsApi.stats() : Promise.resolve(null)), [isStaff]);
  const recent = useAsync(() => transactionsApi.list({ page: 0, size: isStaff ? 8 : 100 }), [isStaff]);

  const s = useMemo(() => (isStaff ? stats.data : computeStats(recent.data?.content || [])), [isStaff, stats.data, recent.data]);
  const loadingStats = isStaff ? stats.loading : recent.loading;
  const rows = recent.data?.content || [];
  const shown = isStaff ? rows : rows.slice(0, 8);
  const scopeNote = isStaff ? undefined : "based on your latest 100 transactions";

  const donut = s ? [
    { name: "Approved", value: s.approved, color: "#16a34a" }, { name: "Flagged", value: s.flagged, color: "#f5a524" },
    { name: "Blocked", value: s.blocked, color: "#dc2626" }, { name: "Under analysis", value: s.underAnalysis, color: "#0284c7" },
  ] : [];

  return (
    <>
      <PageHeader title="Transaction Dashboard" subtitle={isStaff ? "Payment activity across all accounts" : "Your payment activity and how it was screened"}
        actions={canPay && <button type="button" className="btn btn-primary" onClick={() => setPaying(true)}><Plus size={16} /> New payment</button>} />
      {(stats.error || (!isStaff && recent.error)) && <div className="mb-3"><ErrorState error={stats.error || recent.error} onRetry={() => { stats.reload(); recent.reload(); }} compact /></div>}

      <div className="fn-grid stats mb-3">
        <StatCard label="Total Transactions" icon={Activity} value={formatNumber(s?.total)} loading={loadingStats} hint={scopeNote} />
        <StatCard label="Total Amount" icon={Wallet} tone="info" value={formatCompactCurrency(s?.totalAmount)} loading={loadingStats} hint={s ? formatCurrency(s.totalAmount) : undefined} />
        <StatCard label="Approved" icon={CheckCircle2} tone="success" value={formatNumber(s?.approved)} loading={loadingStats} />
        <StatCard label="Flagged" icon={Flag} tone="warning" value={formatNumber(s?.flagged)} loading={loadingStats} />
        <StatCard label="Blocked" icon={Ban} tone="danger" value={formatNumber(s?.blocked)} loading={loadingStats} />
        {isStaff
          ? <StatCard label="Fraud Detection Rate" icon={Percent} tone="neutral" value={formatPercent(s?.fraudDetectionRate)} loading={loadingStats} />
          : <StatCard label="Under Analysis" icon={Clock} tone="info" value={formatNumber(s?.underAnalysis)} loading={loadingStats} hint="being screened now" />}
      </div>

      <div className="fn-grid split mb-3">
        <Card title="Status breakdown"><DonutChart data={donut} /></Card>
        <Card title="Recent transactions" action={<Link to="/transactions">View all</Link>} flush>
          {recent.error ? <ErrorState error={recent.error} onRetry={recent.reload} compact /> : (
            <DataTable columns={transactionColumns().filter((c) => !["channel", "payment"].includes(c.key))} rows={shown} loading={recent.loading}
              onRowClick={(t) => navigate(`/transactions/${t.transactionId}`)} rowKey="transactionId"
              emptyTitle="No transactions yet" emptyHint={canPay ? "Create a payment to see it scored." : undefined} />
          )}
        </Card>
      </div>

      <NewPaymentModal open={paying} onClose={() => setPaying(false)} onCreated={(t) => { setPaying(false); navigate(`/transactions/${t.transactionId}`); }} />
    </>
  );
}
