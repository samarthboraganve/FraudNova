import { useState } from "react";
import { Link, useParams } from "react-router-dom";
import { ArrowLeft, Bot, Gavel, Lock, Sparkles } from "lucide-react";
import { fraudApi, transactionsApi } from "../api/services";
import { toApiError } from "../api/client";
import { useAuth } from "../auth/AuthContext";
import { useAsync } from "../hooks/useAsync";
import PageHeader from "../components/ui/PageHeader";
import Card from "../components/ui/Card";
import { Badge, StatusBadge } from "../components/ui/Badges";
import { ConfirmDialog } from "../components/ui/Modal";
import { ErrorState, InlineError, Loading } from "../components/ui/States";
import { useToast } from "../components/ui/Toast";
import AssessmentSummary from "../components/domain/AssessmentSummary";
import RuleMatches from "../components/domain/RuleMatches";
import ShapFactors from "../components/domain/ShapFactors";
import { formatCurrency, formatDateTime } from "../utils/format";

export default function Investigation() {
  const { transactionId } = useParams();
  const { user } = useAuth();
  const toast = useToast();

  const txn = useAsync(() => transactionsApi.get(transactionId), [transactionId]);
  const assessment = useAsync(() => fraudApi.assessment(transactionId), [transactionId]);
  const a = assessment.data;
  const alertId = a?.alertId;
  const explanation = useAsync(() => fraudApi.explanation(transactionId), [transactionId, a?.finalScore], { immediate: !!a });
  const caseQuery = useAsync(() => fraudApi.caseByAlert(alertId), [alertId], { immediate: !!alertId });
  const c = caseQuery.data;
  const noCaseYet = caseQuery.error?.status === 404;

  const [assistant, setAssistant] = useState({ loading: false, data: null, error: null });
  const [confirmOpen, setConfirmOpen] = useState(false);
  const [verdict, setVerdict] = useState(null);
  const [verdictNote, setVerdictNote] = useState("");
  const [noteText, setNoteText] = useState("");
  const [busy, setBusy] = useState(false);

  const run = async (action, success) => {
    setBusy(true);
    try {
      const result = await action();
      if (success) toast.success(success);
      return result;
    } catch (e) {
      toast.error(toApiError(e).message);
      return undefined;
    } finally {
      setBusy(false);
    }
  };

  const generate = async () => {
    setAssistant({ loading: true, data: null, error: null });
    try {
      setAssistant({ loading: false, data: await fraudApi.assistant(transactionId), error: null });
    } catch (e) {
      setAssistant({ loading: false, data: null, error: toApiError(e) });
    }
  };

  const openCase = async () => {
    const created = await run(() => fraudApi.openCase(alertId), "Case opened and assigned to you.");
    if (created) { caseQuery.setData(created); setConfirmOpen(false); assessment.reload(); }
  };
  const addNote = async (e) => {
    e.preventDefault();
    if (!noteText.trim()) return;
    const updated = await run(() => fraudApi.addNote(c.id, noteText.trim()), "Note added.");
    if (updated) { caseQuery.setData(updated); setNoteText(""); }
  };
  const submitVerdict = async () => {
    const updated = await run(() => fraudApi.setVerdict(c.id, verdict, verdictNote.trim()), `Verdict recorded: ${verdict === "FRAUD" ? "the transaction will be blocked" : "the transaction will be approved"}.`);
    if (updated) { caseQuery.setData(updated); setVerdict(null); setVerdictNote(""); assessment.reload(); setTimeout(txn.reload, 1500); }
  };

  const back = <Link to="/alerts" className="d-inline-flex align-items-center gap-2 mb-3"><ArrowLeft size={16} /> Fraud alerts</Link>;
  if (assessment.loading && !a) return <>{back}<Loading label="Loading investigation..." /></>;
  if (assessment.error) return <>{back}<ErrorState error={assessment.error} onRetry={assessment.reload} /></>;
  const t = txn.data;
  const closed = !!c?.closedAt;

  return (
    <>
      {back}
      <PageHeader title="Fraud investigation" subtitle={<span className="mono">{transactionId}</span>}
        actions={<>{t && <StatusBadge status={t.status} />}{a.alertStatus && <StatusBadge status={a.alertStatus} />}</>} />

      <div className="fn-grid split-reverse">
        <div className="fn-stack">
          <Card title="Risk assessment">
            <AssessmentSummary assessment={a} />
            <p className="mt-3 mb-0 muted">{a.explanation}</p>
          </Card>
          <Card title="Rules that matched"><RuleMatches matches={a.ruleMatches} /></Card>
          <Card title="Why the model scored it this way (SHAP)">
            {explanation.loading && <Loading label="Explaining..." />}
            {explanation.error && <ErrorState error={explanation.error} onRetry={explanation.reload} compact />}
            {explanation.data && <ShapFactors explanation={explanation.data} />}
          </Card>
        </div>

        <div className="fn-stack">
          {t && (
            <Card title="Transaction">
              <dl className="fn-kv">
                <dt>Amount</dt><dd>{formatCurrency(t.amount, t.currency)}</dd>
                <dt>Merchant</dt><dd>{t.merchantName} <span className="muted">({t.merchantCategory})</span></dd>
                <dt>Location</dt><dd>{t.city}, {t.country}</dd>
                <dt>Account</dt><dd className="mono">{t.accountId}</dd>
                <dt>Occurred</dt><dd>{formatDateTime(t.occurredAt)}</dd>
              </dl>
              <Link to={`/transactions/${transactionId}`} className="d-inline-block mt-3">Full transaction details</Link>
            </Card>
          )}

          <section className="fn-card fn-ai" aria-label="AI investigation assistant">
            <div className="fn-card-header"><h2><Bot size={18} style={{ verticalAlign: "-3px" }} /> AI investigation assistant</h2></div>
            <div className="fn-card-body">
              <div className="fn-alert info mb-3">
                <Lock size={17} style={{ flexShrink: 0, marginTop: 2 }} />
                <div>Advisory only: you decide. The assistant sees scores, rule codes and anonymous features, never names, emails, case notes or card data.
                  By default it runs locally and nothing leaves the platform.</div>
              </div>
              {!assistant.data && (
                <button type="button" className="btn btn-primary" onClick={generate} disabled={assistant.loading}>
                  <Sparkles size={16} /> {assistant.loading ? "Thinking..." : "Generate explanation"}
                </button>
              )}
              {assistant.error && <div className="mt-3"><ErrorState error={assistant.error} onRetry={generate} compact /></div>}
              {assistant.data && (
                <div data-testid="assistant-result">
                  <p>{assistant.data.narrative}</p>
                  <h3 className="fs-6 fw-semibold mt-3">Key findings</h3>
                  <ul>{assistant.data.keyFindings.map((f, i) => <li key={i}>{f}</li>)}</ul>
                  <h3 className="fs-6 fw-semibold mt-3">Suggested next steps</h3>
                  <ul>{assistant.data.suggestedSteps.map((s, i) => <li key={i}>{s}</li>)}</ul>
                  {assistant.data.providerNote && <div className="fn-alert warning mt-3">{assistant.data.providerNote}</div>}
                  <div className="d-flex flex-wrap gap-2 mt-3 align-items-center">
                    <Badge tone="info">Provider: {assistant.data.provider}</Badge>
                    <Badge tone="neutral">Redaction: {assistant.data.redactionLevel}</Badge>
                    {assistant.data.model && <Badge tone="neutral">Model: {assistant.data.model}</Badge>}
                    <button type="button" className="fn-link-btn ms-auto" onClick={generate}>Regenerate</button>
                  </div>
                  <p className="muted mt-3 mb-0" style={{ fontSize: 12.5 }}>{assistant.data.disclaimer}</p>
                </div>
              )}
            </div>
          </section>

          <Card title="Case">
            {!alertId && <p className="muted mb-0">This transaction did not raise an alert, so there is no case to open.</p>}
            {alertId && caseQuery.loading && <Loading label="Loading case..." />}
            {alertId && caseQuery.error && !noCaseYet && <ErrorState error={caseQuery.error} onRetry={caseQuery.reload} compact />}
            {alertId && noCaseYet && (
              <>
                <p>No case yet. Opening one assigns the investigation to you and marks the alert as investigating.</p>
                <button type="button" className="btn btn-primary" onClick={() => setConfirmOpen(true)}>Open investigation case</button>
              </>
            )}
            {c && (
              <>
                <dl className="fn-kv mb-3">
                  <dt>Case</dt><dd>#{c.id}</dd>
                  <dt>Assigned analyst</dt><dd>{c.assignedAnalystId === user.id ? "You" : `User ${c.assignedAnalystId}`}</dd>
                  <dt>Opened</dt><dd>{formatDateTime(c.openedAt)}</dd>
                  <dt>Verdict</dt><dd><StatusBadge status={c.verdict} /> {c.closedAt && <span className="muted ms-2">closed {formatDateTime(c.closedAt)}</span>}</dd>
                </dl>
                <h3 className="fs-6 fw-semibold">Notes</h3>
                {c.notes.length === 0 && <p className="muted">No notes yet.</p>}
                {c.notes.map((n) => (<div className="fn-note" key={n.id}><small>User {n.authorId} · {formatDateTime(n.createdAt)}</small>{n.note}</div>))}
                {!closed && (
                  <form onSubmit={addNote} className="mt-3">
                    <label className="form-label" htmlFor="case-note">Add a note</label>
                    <textarea id="case-note" className="form-control" rows={3} maxLength={2000} value={noteText} onChange={(e) => setNoteText(e.target.value)}
                              placeholder="What did you check and what did you find?" />
                    <div className="d-flex justify-content-end mt-2"><button className="btn btn-outline-secondary" type="submit" disabled={busy || !noteText.trim()}>Add note</button></div>
                  </form>
                )}
                {!closed && (
                  <div className="d-flex gap-2 flex-wrap mt-3 pt-3" style={{ borderTop: "1px solid var(--fn-border)" }}>
                    <button type="button" className="btn btn-light-danger" onClick={() => setVerdict("FRAUD")}><Gavel size={16} /> Mark as fraud</button>
                    <button type="button" className="btn btn-light-success" onClick={() => setVerdict("LEGITIMATE")}><Gavel size={16} /> Mark as legitimate</button>
                  </div>
                )}
                {closed && <div className="fn-alert success mt-3">This case is closed. The verdict was sent to the transaction service.</div>}
              </>
            )}
          </Card>
        </div>
      </div>

      <ConfirmDialog open={confirmOpen} title="Open investigation case" message="Open a case for this alert and assign it to yourself?" confirmLabel="Open case"
        busy={busy} onConfirm={openCase} onCancel={() => setConfirmOpen(false)} />
      <ConfirmDialog open={!!verdict} danger={verdict === "FRAUD"} busy={busy} confirmLabel={verdict === "FRAUD" ? "Block transaction" : "Approve transaction"}
        title={verdict === "FRAUD" ? "Confirm: this is fraud" : "Confirm: this is legitimate"}
        message={verdict === "FRAUD" ? "The transaction will be BLOCKED and the case closed. This cannot be undone." : "The transaction will be APPROVED and the case closed. This cannot be undone."}
        onConfirm={submitVerdict} onCancel={() => { setVerdict(null); setVerdictNote(""); }}>
        <label className="form-label mt-2" htmlFor="verdict-note">Final note (optional)</label>
        <textarea id="verdict-note" className="form-control" rows={3} maxLength={2000} value={verdictNote} onChange={(e) => setVerdictNote(e.target.value)} />
      </ConfirmDialog>
    </>
  );
}
