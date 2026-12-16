import { useState } from "react";
import { useNavigate } from "react-router-dom";
import { fraudApi } from "../api/services";
import { useAsync } from "../hooks/useAsync";
import PageHeader from "../components/ui/PageHeader";
import Card from "../components/ui/Card";
import DataTable from "../components/ui/DataTable";
import Pagination from "../components/ui/Pagination";
import Segmented from "../components/ui/Segmented";
import { ErrorState } from "../components/ui/States";
import { RiskBadge, RiskBar, SeverityIcon, StatusBadge } from "../components/ui/Badges";
import { shortId, timeAgo } from "../utils/format";

const PAGE_SIZE = 15;
const STATUSES = [{ value: "", label: "All" }, { value: "OPEN", label: "Open" }, { value: "INVESTIGATING", label: "Investigating" }, { value: "CLOSED", label: "Closed" }];

export default function Alerts() {
  const navigate = useNavigate();
  const [status, setStatus] = useState("OPEN");
  const [severity, setSeverity] = useState("");
  const [page, setPage] = useState(0);
  const result = useAsync(() => fraudApi.alerts({ status, severity, page, size: PAGE_SIZE }), [status, severity, page]);
  const data = result.data;

  const columns = [
    { key: "sev", header: "Severity", width: 90, render: (r) => <SeverityIcon severity={r.severity} /> },
    { key: "alert", header: "Alert", render: (r) => (<div><div className="fw-semibold mono">{shortId(r.transactionId)}</div><div className="muted" style={{ fontSize: 12 }}>ALT-{r.id} · {r.accountId}</div></div>) },
    { key: "score", header: "Risk score", render: (r) => <RiskBar score={r.finalScore} /> },
    { key: "cat", header: "Category", render: (r) => <RiskBadge category={r.riskCategory} /> },
    { key: "decision", header: "Decision", render: (r) => <StatusBadge status={r.decision} /> },
    { key: "status", header: "Status", render: (r) => <StatusBadge status={r.status} /> },
    { key: "time", header: "Raised", render: (r) => timeAgo(r.createdAt) },
  ];

  return (
    <>
      <PageHeader title="Fraud Alerts" subtitle="Transactions the engine scored HIGH or CRITICAL. Open one to investigate." />
      <Card flush>
        <div className="fn-toolbar">
          <Segmented label="Alert status" options={STATUSES} value={status} onChange={(v) => { setStatus(v); setPage(0); }} />
          <select className="form-select" style={{ width: 170 }} value={severity} onChange={(e) => { setSeverity(e.target.value); setPage(0); }} aria-label="Severity">
            <option value="">All severities</option><option value="CRITICAL">Critical</option><option value="HIGH">High</option><option value="MEDIUM">Medium</option>
          </select>
        </div>
        {result.error ? <ErrorState error={result.error} onRetry={result.reload} /> : (
          <>
            <DataTable columns={columns} rows={data?.content} loading={result.loading} onRowClick={(r) => navigate(`/investigations/${r.transactionId}`)}
              emptyTitle="No alerts" emptyHint="Nothing matches these filters." />
            {data && <Pagination page={data.page} size={data.size} totalElements={data.totalElements} totalPages={data.totalPages} onChange={setPage} />}
          </>
        )}
      </Card>
    </>
  );
}
