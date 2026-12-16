import { useEffect, useState } from "react";
import { fraudApi } from "../../api/services";
import { toApiError } from "../../api/client";
import { useAsync } from "../../hooks/useAsync";
import Card from "../ui/Card";
import Field from "../ui/Field";
import { ErrorState, InlineError } from "../ui/States";
import { useToast } from "../ui/Toast";

const CATEGORIES = ["MEDIUM", "HIGH", "CRITICAL"];
const ORDER = { MEDIUM: 1, HIGH: 2, CRITICAL: 3 };

export function validatePolicy(f) {
  const e = {};
  const n = (v) => Number(v);
  if (!(n(f.weightRule) >= 0) || !(n(f.weightMl) >= 0) || n(f.weightRule) + n(f.weightMl) <= 0) e.weights = "Weights must be zero or more and not both zero";
  const [m, h, c] = [n(f.mediumThreshold), n(f.highThreshold), n(f.criticalThreshold)];
  if (![m, h, c].every(Number.isInteger) || !(m > 0 && m < h && h < c && c <= 100)) e.thresholds = "Thresholds must satisfy 0 < medium < high < critical <= 100";
  if (ORDER[f.blockMinCategory] < ORDER[f.reviewMinCategory]) e.mapping = "Block category cannot be lower than the review category";
  const t = n(f.mlTimeoutMs);
  if (!Number.isInteger(t) || t < 100 || t > 30000) e.timeout = "Between 100 and 30000 ms";
  return e;
}

/** Decision policy: how rule score and ML probability are blended, and where the category cut-offs are. ADMIN may edit. */
export default function PolicyPanel({ canEdit }) {
  const toast = useToast();
  const policy = useAsync(() => fraudApi.policy(), []);
  const [form, setForm] = useState(null);
  const [errors, setErrors] = useState({});
  const [serverError, setServerError] = useState("");
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    if (policy.data) setForm(Object.fromEntries(Object.entries(policy.data).map(([k, v]) => [k, typeof v === "boolean" ? v : String(v)])));
  }, [policy.data]);

  const set = (key) => (e) => setForm((f) => ({ ...f, [key]: e.target.type === "checkbox" ? e.target.checked : e.target.value }));

  const save = async (e) => {
    e.preventDefault();
    const next = validatePolicy(form);
    setErrors(next);
    setServerError("");
    if (Object.keys(next).length) return;
    setBusy(true);
    try {
      const saved = await fraudApi.updatePolicy({
        weightRule: Number(form.weightRule), weightMl: Number(form.weightMl), mediumThreshold: Number(form.mediumThreshold),
        highThreshold: Number(form.highThreshold), criticalThreshold: Number(form.criticalThreshold),
        reviewMinCategory: form.reviewMinCategory, blockMinCategory: form.blockMinCategory, mlEnabled: form.mlEnabled, mlTimeoutMs: Number(form.mlTimeoutMs),
      });
      policy.setData(saved);
      toast.success("Decision policy saved. It applies to the next transaction.");
    } catch (err) {
      setServerError(toApiError(err).message);
    } finally {
      setBusy(false);
    }
  };

  return (
    <Card title="Decision policy">
      {policy.error && <ErrorState error={policy.error} onRetry={policy.reload} compact />}
      {form && (
        <form onSubmit={save} noValidate>
          <p className="muted">Final score = (rule weight x rule score + ML weight x ML probability x 100) / total weight. A rule score at or above the critical threshold can never be lowered by the model.</p>
          <InlineError>{serverError}</InlineError>
          <fieldset disabled={!canEdit || busy} className="mt-2">
            <div className="row g-3">
              <div className="col-6 col-md-3"><Field label="Rule weight">{(p) => <input {...p} className="form-control" inputMode="decimal" value={form.weightRule} onChange={set("weightRule")} />}</Field></div>
              <div className="col-6 col-md-3"><Field label="ML weight">{(p) => <input {...p} className="form-control" inputMode="decimal" value={form.weightMl} onChange={set("weightMl")} />}</Field></div>
              <div className="col-4 col-md-2"><Field label="Medium from">{(p) => <input {...p} className="form-control" inputMode="numeric" value={form.mediumThreshold} onChange={set("mediumThreshold")} />}</Field></div>
              <div className="col-4 col-md-2"><Field label="High from">{(p) => <input {...p} className="form-control" inputMode="numeric" value={form.highThreshold} onChange={set("highThreshold")} />}</Field></div>
              <div className="col-4 col-md-2"><Field label="Critical from">{(p) => <input {...p} className="form-control" inputMode="numeric" value={form.criticalThreshold} onChange={set("criticalThreshold")} />}</Field></div>
              <div className="col-6 col-md-3"><Field label="Review from">{(p) => <select {...p} className="form-select" value={form.reviewMinCategory} onChange={set("reviewMinCategory")}>{CATEGORIES.map((c) => <option key={c}>{c}</option>)}</select>}</Field></div>
              <div className="col-6 col-md-3"><Field label="Block from">{(p) => <select {...p} className="form-select" value={form.blockMinCategory} onChange={set("blockMinCategory")}>{CATEGORIES.map((c) => <option key={c}>{c}</option>)}</select>}</Field></div>
              <div className="col-6 col-md-3"><Field label="ML timeout (ms)" error={errors.timeout}>{(p) => <input {...p} className={`form-control${errors.timeout ? " is-invalid" : ""}`} inputMode="numeric" value={form.mlTimeoutMs} onChange={set("mlTimeoutMs")} />}</Field></div>
              <div className="col-6 col-md-3 d-flex align-items-end"><div className="form-check form-switch mb-3"><input className="form-check-input" type="checkbox" role="switch" id="ml-enabled" checked={form.mlEnabled} onChange={set("mlEnabled")} /><label className="form-check-label" htmlFor="ml-enabled">Use ML model</label></div></div>
            </div>
          </fieldset>
          {["weights", "thresholds", "mapping"].map((k) => errors[k] && <div key={k} className="fn-field-error mb-2" role="alert">{errors[k]}</div>)}
          {canEdit ? <button type="submit" className="btn btn-primary" disabled={busy}>{busy ? "Saving..." : "Save policy"}</button> : <p className="muted mb-0">Only administrators can change the policy.</p>}
        </form>
      )}
    </Card>
  );
}
