import { useState } from "react";
import { Pencil } from "lucide-react";
import { fraudApi } from "../../api/services";
import { toApiError } from "../../api/client";
import { useAsync } from "../../hooks/useAsync";
import Card from "../ui/Card";
import DataTable from "../ui/DataTable";
import Modal from "../ui/Modal";
import Field from "../ui/Field";
import { Badge } from "../ui/Badges";
import { ErrorState, InlineError } from "../ui/States";
import { useToast } from "../ui/Toast";

/** Fraud rules: everyone on staff can read; only ADMIN sees the edit button. */
export default function RulesPanel({ canEdit }) {
  const toast = useToast();
  const rules = useAsync(() => fraudApi.rules(), []);
  const [editing, setEditing] = useState(null);

  const columns = [
    { key: "code", header: "Rule", render: (r) => (<div><div className="fw-semibold mono">{r.code}</div><div className="muted" style={{ fontSize: 12 }}>{r.name}</div></div>) },
    { key: "weight", header: "Weight", render: (r) => <span className="fw-semibold">+{r.weight}</span> },
    { key: "params", header: "Thresholds", render: (r) => <span className="muted mono">{Object.entries(r.parameters || {}).map(([k, v]) => `${k}=${v}`).join(", ")}</span> },
    { key: "enabled", header: "State", render: (r) => <Badge tone={r.enabled ? "success" : "neutral"}>{r.enabled ? "Enabled" : "Disabled"}</Badge> },
    ...(canEdit ? [{ key: "edit", header: "", align: "right", render: (r) => <button type="button" className="btn btn-outline-secondary btn-sm" onClick={() => setEditing(r)} aria-label={`Edit ${r.code}`}><Pencil size={14} /> Edit</button> }] : []),
  ];

  return (
    <Card title="Fraud rules" flush>
      {rules.error ? <ErrorState error={rules.error} onRetry={rules.reload} compact /> : <DataTable columns={columns} rows={rules.data} loading={rules.loading} />}
      {editing && <RuleEditor rule={editing} onClose={() => setEditing(null)} onSaved={() => { setEditing(null); toast.success("Rule updated. It applies to the next transaction."); rules.reload(); }} />}
    </Card>
  );
}

function RuleEditor({ rule, onClose, onSaved }) {
  const [weight, setWeight] = useState(String(rule.weight));
  const [enabled, setEnabled] = useState(rule.enabled);
  const [params, setParams] = useState(() => Object.fromEntries(Object.entries(rule.parameters || {}).map(([k, v]) => [k, String(v)])));
  const [errors, setErrors] = useState({});
  const [serverError, setServerError] = useState("");
  const [busy, setBusy] = useState(false);

  const save = async () => {
    const next = {};
    const w = Number(weight);
    if (!Number.isInteger(w) || w < 0 || w > 100) next.weight = "Whole number from 0 to 100";
    Object.entries(params).forEach(([k, v]) => { if (v === "" || !Number.isFinite(Number(v)) || Number(v) < 0) next[k] = "Non-negative number"; });
    setErrors(next);
    setServerError("");
    if (Object.keys(next).length) return;
    setBusy(true);
    try {
      await fraudApi.updateRule(rule.id, { weight: w, enabled, parameters: Object.fromEntries(Object.entries(params).map(([k, v]) => [k, Number(v)])) });
      onSaved();
    } catch (e) {
      setServerError(toApiError(e).message);
    } finally {
      setBusy(false);
    }
  };

  return (
    <Modal open title={`Edit ${rule.code}`} onClose={busy ? undefined : onClose}
      footer={<><button type="button" className="btn btn-outline-secondary" onClick={onClose} disabled={busy}>Cancel</button><button type="button" className="btn btn-primary" onClick={save} disabled={busy}>{busy ? "Saving..." : "Save rule"}</button></>}>
      <p className="muted">{rule.description}</p>
      <InlineError>{serverError}</InlineError>
      <div className="row g-3 mt-0">
        <div className="col-6">
          <Field label="Weight (points)" error={errors.weight}>{(p) => <input {...p} inputMode="numeric" className={`form-control${errors.weight ? " is-invalid" : ""}`} value={weight} onChange={(e) => setWeight(e.target.value)} />}</Field>
        </div>
        <div className="col-6 d-flex align-items-end"><div className="form-check form-switch mb-3"><input className="form-check-input" type="checkbox" role="switch" id="rule-enabled" checked={enabled} onChange={(e) => setEnabled(e.target.checked)} /><label className="form-check-label" htmlFor="rule-enabled">Enabled</label></div></div>
        {Object.keys(params).map((key) => (
          <div className="col-6" key={key}>
            <Field label={key} error={errors[key]}>{(p) => <input {...p} inputMode="decimal" className={`form-control${errors[key] ? " is-invalid" : ""}`} value={params[key]} onChange={(e) => setParams((s) => ({ ...s, [key]: e.target.value }))} />}</Field>
          </div>
        ))}
      </div>
    </Modal>
  );
}
