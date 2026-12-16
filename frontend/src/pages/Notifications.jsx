import { useState } from "react";
import { Link } from "react-router-dom";
import { Bell, CheckCheck, Mail, ShieldAlert } from "lucide-react";
import { notificationsApi } from "../api/services";
import { toApiError } from "../api/client";
import { useAuth } from "../auth/AuthContext";
import { useAsync } from "../hooks/useAsync";
import PageHeader from "../components/ui/PageHeader";
import Card from "../components/ui/Card";
import Pagination from "../components/ui/Pagination";
import Segmented from "../components/ui/Segmented";
import EmptyState from "../components/ui/EmptyState";
import { Badge } from "../components/ui/Badges";
import { ErrorState, Loading } from "../components/ui/States";
import { useToast } from "../components/ui/Toast";
import { UNREAD_EVENT } from "../components/layout/Topbar";
import { TXN_ID_PATTERN, timeAgo } from "../utils/format";

const PAGE_SIZE = 20;

export default function Notifications() {
  const { isStaff } = useAuth();
  const toast = useToast();
  const [tab, setTab] = useState("all");
  const [page, setPage] = useState(0);
  const result = useAsync(() => notificationsApi.list({ unreadOnly: tab === "unread", page, size: PAGE_SIZE }), [tab, page]);
  const data = result.data;
  const items = data?.content || [];
  const unreadHere = items.filter((n) => !n.read).length;

  const refreshBell = () => window.dispatchEvent(new Event(UNREAD_EVENT));

  const markRead = async (n) => {
    try {
      await notificationsApi.markRead(n.id);
      result.setData({ ...data, content: data.content.map((x) => (x.id === n.id ? { ...x, read: true } : x)) });
      refreshBell();
    } catch (e) { toast.error(toApiError(e).message); }
  };
  const markAll = async () => {
    try {
      const r = await notificationsApi.markAllRead();
      toast.success(`${r.markedRead} notification(s) marked as read.`);
      result.reload();
      refreshBell();
    } catch (e) { toast.error(toApiError(e).message); }
  };

  return (
    <>
      <PageHeader title="Notification Center" subtitle="Alerts raised by the fraud engine"
        actions={<button type="button" className="btn btn-outline-secondary" onClick={markAll}><CheckCheck size={16} /> Mark all as read</button>} />
      <Card flush>
        <div className="fn-toolbar" style={{ paddingBottom: 12 }}>
          <Segmented label="Show" value={tab} onChange={(v) => { setTab(v); setPage(0); }} options={[{ value: "all", label: "All" }, { value: "unread", label: "Unread" }]} />
          {unreadHere > 0 && <span className="muted">{unreadHere} unread on this page</span>}
        </div>
        {result.loading && !data && <Loading />}
        {result.error && <ErrorState error={result.error} onRetry={result.reload} />}
        {data && items.length === 0 && <EmptyState icon={Bell} title={tab === "unread" ? "You are all caught up" : "No notifications yet"} hint="Alerts for risky transactions appear here." />}
        {items.map((n) => {
          const txn = isStaff ? n.title.match(TXN_ID_PATTERN)?.[0] : null;
          const Icon = n.channel === "EMAIL_SIMULATED" ? Mail : ShieldAlert;
          return (
            <article key={n.id} className={`fn-notif${n.read ? "" : " unread"}`} aria-label={n.title}>
              <span className={`fn-chip ${n.read ? "neutral" : "danger"}`}><Icon size={18} /></span>
              <div className="fn-notif-body">
                <strong>{n.title}</strong>
                <p>{n.message}</p>
                <div className="d-flex gap-2 align-items-center flex-wrap">
                  <span className="muted" style={{ fontSize: 12.5 }}>{timeAgo(n.createdAt)}</span>
                  {n.channel === "EMAIL_SIMULATED" && <Badge tone="info">Simulated email</Badge>}
                  {txn && <Link to={`/investigations/${txn}`}>Investigate</Link>}
                </div>
              </div>
              {!n.read && <button type="button" className="btn btn-outline-secondary btn-sm" onClick={() => markRead(n)}>Mark read</button>}
            </article>
          );
        })}
        {data && <Pagination page={data.page} size={data.size} totalElements={data.totalElements} totalPages={data.totalPages} onChange={setPage} />}
      </Card>
    </>
  );
}
