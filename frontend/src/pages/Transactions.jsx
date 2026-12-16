import { useEffect, useState } from "react";
import { useNavigate, useSearchParams } from "react-router-dom";
import { Plus, Search } from "lucide-react";
import { transactionsApi } from "../api/services";
import { useAuth } from "../auth/AuthContext";
import { useAsync, useDebounce } from "../hooks/useAsync";
import PageHeader from "../components/ui/PageHeader";
import Card from "../components/ui/Card";
import DataTable from "../components/ui/DataTable";
import Pagination from "../components/ui/Pagination";
import Segmented from "../components/ui/Segmented";
import { ErrorState } from "../components/ui/States";
import NewPaymentModal from "../components/domain/NewPaymentModal";
import { transactionColumns } from "./TransactionDashboard";

const PAGE_SIZE = 15;
const STATUSES = [{ value: "", label: "All" }, { value: "UNDER_ANALYSIS", label: "Under analysis" }, { value: "APPROVED", label: "Approved" },
  { value: "FLAGGED", label: "Flagged" }, { value: "BLOCKED", label: "Blocked" }];

export default function Transactions() {
  const { isStaff, hasRole } = useAuth();
  const navigate = useNavigate();
  const [params, setParams] = useSearchParams();
  const urlQuery = params.get("q") || "";
  const [search, setSearch] = useState(urlQuery);
  const [paying, setPaying] = useState(false);
  const status = params.get("status") || "";
  const from = params.get("from") || "";
  const to = params.get("to") || "";
  const page = Number(params.get("page") || 0);
  const debounced = useDebounce(search, 400);

  useEffect(() => { setSearch(urlQuery); }, [urlQuery]);                       // the top-bar search changes ?q=
  useEffect(() => { if (debounced.trim() !== urlQuery) update({ q: debounced.trim(), page: 0 }); /* eslint-disable-next-line */ }, [debounced]);

  function update(changes) {
    const next = new URLSearchParams(params);
    Object.entries(changes).forEach(([k, v]) => (v === "" || v === 0 || v === null ? next.delete(k) : next.set(k, String(v))));
    setParams(next, { replace: true });
  }

  const result = useAsync(() => transactionsApi.list({
    q: urlQuery, status, page, size: PAGE_SIZE,
    from: from ? `${from}T00:00:00Z` : "", to: to ? `${to}T23:59:59Z` : "",
  }), [urlQuery, status, from, to, page]);
  const data = result.data;

  return (
    <>
      <PageHeader title="All Transactions" subtitle={isStaff ? "Every payment on the platform" : "Your payments"}
        actions={hasRole("USER", "ADMIN") && <button type="button" className="btn btn-primary" onClick={() => setPaying(true)}><Plus size={16} /> New payment</button>} />
      <Card flush>
        <div className="fn-toolbar">
          <div className="fn-search" style={{ maxWidth: 320 }}>
            <Search size={16} aria-hidden="true" />
            <input className="form-control" placeholder="Transaction id or merchant" value={search} onChange={(e) => setSearch(e.target.value)} aria-label="Filter by transaction id or merchant" />
          </div>
          <Segmented label="Status" options={STATUSES} value={status} onChange={(v) => update({ status: v, page: 0 })} />
          <label className="d-flex align-items-center gap-2 muted">From <input type="date" className="form-control" value={from} max={to || undefined} onChange={(e) => update({ from: e.target.value, page: 0 })} aria-label="From date" /></label>
          <label className="d-flex align-items-center gap-2 muted">To <input type="date" className="form-control" value={to} min={from || undefined} onChange={(e) => update({ to: e.target.value, page: 0 })} aria-label="To date" /></label>
          {(urlQuery || status || from || to) && <button type="button" className="fn-link-btn" onClick={() => { setSearch(""); setParams({}, { replace: true }); }}>Clear filters</button>}
        </div>
        {result.error ? <ErrorState error={result.error} onRetry={result.reload} /> : (
          <>
            <DataTable columns={transactionColumns(isStaff)} rows={data?.content} loading={result.loading} rowKey="transactionId"
              onRowClick={(t) => navigate(`/transactions/${t.transactionId}`)} emptyTitle="No transactions match" emptyHint="Try removing a filter." />
            {data && <Pagination page={data.page} size={data.size} totalElements={data.totalElements} totalPages={data.totalPages} onChange={(p) => update({ page: p })} />}
          </>
        )}
      </Card>
      <NewPaymentModal open={paying} onClose={() => setPaying(false)} onCreated={(t) => { setPaying(false); navigate(`/transactions/${t.transactionId}`); }} />
    </>
  );
}
