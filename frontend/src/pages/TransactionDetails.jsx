import { useEffect, useRef } from "react";
import { Link, useParams } from "react-router-dom";
import { ArrowLeft, Search as SearchIcon } from "lucide-react";
import { fraudApi, transactionsApi } from "../api/services";
import { useAuth } from "../auth/AuthContext";
import { useAsync } from "../hooks/useAsync";
import PageHeader from "../components/ui/PageHeader";
import Card from "../components/ui/Card";
import { StatusBadge } from "../components/ui/Badges";
import { ErrorState, Loading } from "../components/ui/States";
import AssessmentSummary from "../components/domain/AssessmentSummary";
import RuleMatches from "../components/domain/RuleMatches";
import ShapFactors from "../components/domain/ShapFactors";
import { formatCurrency, formatDateTime } from "../utils/format";

const STATUS_HELP = {
  UNDER_ANALYSIS: "Your payment was received and is being screened. This usually takes a few seconds.",
  APPROVED: "The payment passed fraud screening.",
  FLAGGED: "The payment looked unusual and is waiting for a fraud analyst to review it.",
  BLOCKED: "The payment was stopped by fraud screening. An analyst may release it after review.",
};
const MAX_POLLS = 20;

export default function TransactionDetails() {
  const { id } = useParams();
  const { isStaff } = useAuth();
  const txn = useAsync(() => transactionsApi.get(id), [id]);
  const t = txn.data;
  const pending = t?.status === "UNDER_ANALYSIS";
  const polls = useRef(0);

  // the fraud decision arrives asynchronously through Kafka, so keep checking every 2 seconds while the status is pending
  useEffect(() => {
    if (!pending || polls.current >= MAX_POLLS) return undefined;
    const timer = setTimeout(() => { polls.current += 1; txn.reload(); }, 2000);
    return () => clearTimeout(timer);
  }, [pending, txn.data]); // eslint-disable-line react-hooks/exhaustive-deps

  const decided = !!t && !pending;
  const assessment = useAsync(() => fraudApi.assessment(id), [id, t?.status], { immediate: isStaff && decided });
  const explanation = useAsync(() => fraudApi.explanation(id), [id, assessment.data?.finalScore], { immediate: isStaff && !!assessment.data });
  const a = assessment.data;

  if (txn.loading && !t) return <Loading label="Loading transaction..." />;
  if (txn.error) return <><BackLink /><ErrorState error={txn.error} onRetry={txn.reload} /></>;

  return (
    <>
      <BackLink />
      <PageHeader title="Transaction details"
        subtitle={<span className="mono">{t.transactionId}</span>}
        actions={<><StatusBadge status={t.status} />{pending && polls.current < MAX_POLLS && <span className="muted d-flex align-items-center gap-2"><span className="fn-spinner" style={{ width: 16, height: 16, borderWidth: 2 }} /> Analysing...</span>}</>} />

      <div className="fn-grid split-reverse">
        <div className="fn-stack">
          <Card title="Payment">
            <dl className="fn-kv">
              <dt>Amount</dt><dd className="fs-5">{formatCurrency(t.amount, t.currency)}</dd>
              <dt>Merchant</dt><dd>{t.merchantName} <span className="muted">({t.merchantCategory})</span></dd>
              <dt>Location</dt><dd>{t.city}, {t.country}</dd>
              <dt>Channel</dt><dd>{t.channel}</dd>
              <dt>Payment outcome</dt><dd><StatusBadge status={t.paymentStatus} /></dd>
              <dt>Instrument</dt><dd className="mono">{t.maskedInstrument}</dd>
              <dt>Device</dt><dd className="mono">{t.deviceId || "-"}</dd>
              {isStaff && <><dt>Account</dt><dd className="mono">{t.accountId}</dd></>}
              <dt>Occurred</dt><dd>{formatDateTime(t.occurredAt)}</dd>
              <dt>Recorded</dt><dd>{formatDateTime(t.createdAt)}</dd>
            </dl>
          </Card>
          <Card title="Status history">
            <ol className="fn-timeline">
              {(t.statusHistory || []).map((h, i) => (
                <li key={`${h.newStatus}-${i}`}>
                  <div className="d-flex gap-2 align-items-center flex-wrap"><StatusBadge status={h.newStatus} /><span className="muted">{formatDateTime(h.changedAt)}</span></div>
                  {h.reason && <div className="muted mt-1" style={{ maxWidth: 560 }}>{h.reason}</div>}
                </li>
              ))}
            </ol>
          </Card>
        </div>

        <div className="fn-stack">
          {!isStaff && <Card title="What this status means"><p className="mb-0">{STATUS_HELP[t.status]}</p></Card>}
          {isStaff && (
            <>
              <Card title="Fraud assessment" action={a?.alertId && <Link className="btn btn-primary btn-sm" to={`/investigations/${t.transactionId}`}><SearchIcon size={14} /> Open investigation</Link>}>
                {pending && <p className="muted mb-0">Waiting for the fraud engine...</p>}
                {decided && assessment.loading && <Loading label="Loading assessment..." />}
                {decided && assessment.error && <ErrorState error={assessment.error} onRetry={assessment.reload} compact />}
                {a && (<><AssessmentSummary assessment={a} /><p className="mt-3 mb-0 muted">{a.explanation}</p></>)}
              </Card>
              {a && <Card title="Rules that matched"><RuleMatches matches={a.ruleMatches} /></Card>}
              {a && (
                <Card title="Why the model scored it this way (SHAP)">
                  {explanation.loading && <Loading label="Explaining..." />}
                  {explanation.error && <ErrorState error={explanation.error} onRetry={explanation.reload} compact />}
                  {explanation.data && <ShapFactors explanation={explanation.data} />}
                </Card>
              )}
            </>
          )}
        </div>
      </div>
    </>
  );
}

function BackLink() {
  return <Link to="/transactions" className="d-inline-flex align-items-center gap-2 mb-3"><ArrowLeft size={16} /> All transactions</Link>;
}
