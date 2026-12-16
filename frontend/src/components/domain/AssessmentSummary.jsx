import DonutGauge from "../charts/DonutGauge";
import { RiskBadge, StatusBadge } from "../ui/Badges";
import { scoreTone } from "../../utils/risk";
import { formatPercent } from "../../utils/format";

const COLORS = { success: "var(--fn-success)", warning: "#f5a524", orange: "var(--fn-orange)", danger: "var(--fn-danger)", neutral: "var(--fn-neutral)" };

/** Final score ring plus the numbers behind it. */
export default function AssessmentSummary({ assessment }) {
  const ml = assessment.mlProbability;
  return (
    <div className="d-flex flex-wrap gap-4 align-items-center">
      <DonutGauge value={assessment.finalScore} label="risk score" color={COLORS[scoreTone(assessment.finalScore)]} />
      <dl className="fn-kv" style={{ flex: 1, minWidth: 240 }}>
        <dt>Category</dt><dd><RiskBadge category={assessment.riskCategory} /></dd>
        <dt>Decision</dt><dd><StatusBadge status={assessment.decision} /></dd>
        <dt>Rule score</dt><dd>{assessment.ruleScore} / 100</dd>
        <dt>ML probability</dt>
        <dd>{ml === null || ml === undefined ? <span className="muted">Not available (rules only)</span> : `${formatPercent(Number(ml) * 100, 1)} (model ${assessment.mlModelVersion})`}</dd>
      </dl>
    </div>
  );
}
