import { useState } from "react";
import { Power, Search, UserCog } from "lucide-react";
import { usersApi } from "../api/services";
import { toApiError } from "../api/client";
import { useAuth } from "../auth/AuthContext";
import { useAsync, useDebounce } from "../hooks/useAsync";
import PageHeader from "../components/ui/PageHeader";
import Card from "../components/ui/Card";
import DataTable from "../components/ui/DataTable";
import Pagination from "../components/ui/Pagination";
import Modal, { ConfirmDialog } from "../components/ui/Modal";
import { Badge } from "../components/ui/Badges";
import { ErrorState, InlineError } from "../components/ui/States";
import { useToast } from "../components/ui/Toast";
import { ROLE_LABELS } from "../utils/risk";
import { formatDateTime, timeAgo } from "../utils/format";

const ALL_ROLES = ["USER", "FRAUD_ANALYST", "ADMIN"];
const PAGE_SIZE = 15;

export default function UserManagement() {
  const { user: me } = useAuth();
  const toast = useToast();
  const [search, setSearch] = useState("");
  const [page, setPage] = useState(0);
  const q = useDebounce(search, 400);
  const result = useAsync(() => usersApi.list({ q: q.trim(), page, size: PAGE_SIZE }), [q, page]);
  const [editing, setEditing] = useState(null);
  const [toggling, setToggling] = useState(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");

  const toggle = async () => {
    setBusy(true);
    try {
      await usersApi.setStatus(toggling.id, !toggling.enabled);
      toast.success(`${toggling.fullName} ${toggling.enabled ? "disabled" : "enabled"}.`);
      setToggling(null);
      result.reload();
    } catch (e) {
      toast.error(toApiError(e).message);
    } finally {
      setBusy(false);
    }
  };

  const saveRoles = async (roles) => {
    setBusy(true);
    setError("");
    try {
      await usersApi.updateRoles(editing.id, roles);
      toast.success(`Roles updated for ${editing.fullName}.`);
      setEditing(null);
      result.reload();
    } catch (e) {
      setError(toApiError(e).message);
    } finally {
      setBusy(false);
    }
  };

  const columns = [
    { key: "user", header: "User", render: (u) => (<div><div className="fw-semibold">{u.fullName}{u.id === me.id && <span className="muted"> (you)</span>}</div><div className="muted" style={{ fontSize: 12 }}>{u.email}</div></div>) },
    { key: "roles", header: "Roles", render: (u) => <div className="d-flex gap-1 flex-wrap">{u.roles.map((r) => <Badge key={r} tone={r === "ADMIN" ? "danger" : r === "FRAUD_ANALYST" ? "info" : "neutral"}>{ROLE_LABELS[r] || r}</Badge>)}</div> },
    { key: "enabled", header: "Status", render: (u) => <Badge tone={u.enabled ? "success" : "neutral"}>{u.enabled ? "Active" : "Disabled"}</Badge> },
    { key: "login", header: "Last sign-in", render: (u) => (u.lastLoginAt ? timeAgo(u.lastLoginAt) : "Never") },
    { key: "created", header: "Joined", render: (u) => formatDateTime(u.createdAt) },
    { key: "actions", header: "", align: "right", render: (u) => (
      <div className="d-flex gap-2 justify-content-end">
        <button type="button" className="btn btn-outline-secondary btn-sm" onClick={() => { setError(""); setEditing(u); }} aria-label={`Edit roles of ${u.fullName}`}><UserCog size={14} /> Roles</button>
        <button type="button" className={`btn btn-sm ${u.enabled ? "btn-light-danger" : "btn-light-success"}`} disabled={u.id === me.id} title={u.id === me.id ? "You cannot disable your own account" : undefined}
                onClick={() => setToggling(u)} aria-label={`${u.enabled ? "Disable" : "Enable"} ${u.fullName}`}><Power size={14} /> {u.enabled ? "Disable" : "Enable"}</button>
      </div>) },
  ];

  const data = result.data;
  return (
    <>
      <PageHeader title="User Management" subtitle="Roles and access for everyone on the platform" />
      <Card flush>
        <div className="fn-toolbar">
          <div className="fn-search" style={{ maxWidth: 340 }}>
            <Search size={16} aria-hidden="true" />
            <input className="form-control" placeholder="Search by name or email" value={search} onChange={(e) => { setSearch(e.target.value); setPage(0); }} aria-label="Search users" />
          </div>
        </div>
        {result.error ? <ErrorState error={result.error} onRetry={result.reload} /> : (
          <>
            <DataTable columns={columns} rows={data?.content} loading={result.loading} emptyTitle="No users found" />
            {data && <Pagination page={data.page} size={data.size} totalElements={data.totalElements} totalPages={data.totalPages} onChange={setPage} />}
          </>
        )}
      </Card>
      {editing && <RolesModal user={editing} busy={busy} error={error} onClose={() => setEditing(null)} onSave={saveRoles} isSelf={editing.id === me.id} />}
      <ConfirmDialog open={!!toggling} danger={toggling?.enabled} busy={busy} confirmLabel={toggling?.enabled ? "Disable user" : "Enable user"}
        title={toggling?.enabled ? "Disable this user?" : "Enable this user?"}
        message={toggling?.enabled ? `${toggling?.fullName} will no longer be able to sign in. Existing sessions end when their token expires.` : `${toggling?.fullName} will be able to sign in again.`}
        onConfirm={toggle} onCancel={() => setToggling(null)} />
    </>
  );
}

function RolesModal({ user, busy, error, onClose, onSave, isSelf }) {
  const [roles, setRoles] = useState(() => new Set(user.roles));
  const flip = (r) => setRoles((s) => { const n = new Set(s); n.has(r) ? n.delete(r) : n.add(r); return n; });
  const invalid = roles.size === 0 || (isSelf && !roles.has("ADMIN"));
  return (
    <Modal open title={`Roles for ${user.fullName}`} onClose={busy ? undefined : onClose}
      footer={<><button type="button" className="btn btn-outline-secondary" onClick={onClose} disabled={busy}>Cancel</button><button type="button" className="btn btn-primary" disabled={busy || invalid} onClick={() => onSave([...roles])}>{busy ? "Saving..." : "Save roles"}</button></>}>
      <InlineError>{error}</InlineError>
      <fieldset className="mt-2">
        <legend className="visually-hidden">Roles</legend>
        {ALL_ROLES.map((r) => (
          <div className="form-check mb-2" key={r}>
            <input className="form-check-input" type="checkbox" id={`role-${r}`} checked={roles.has(r)} onChange={() => flip(r)} />
            <label className="form-check-label" htmlFor={`role-${r}`}>{ROLE_LABELS[r]} <span className="muted">({r})</span></label>
          </div>
        ))}
      </fieldset>
      {roles.size === 0 && <div className="fn-field-error">Choose at least one role.</div>}
      {isSelf && !roles.has("ADMIN") && <div className="fn-field-error">You cannot remove your own Admin role.</div>}
    </Modal>
  );
}
