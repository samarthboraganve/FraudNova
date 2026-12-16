import { featureLabel, featureValue } from "../../utils/features";

/**
 * SHAP explanation rows. Red bars pushed the fraud probability up, green bars pushed it down;
 * bar length is the factor's share of all evidence (impactPercent).
 */
export default function ShapFactors({ explanation, limit = 8 }) {
  const factors = (explanation?.factors || []).filter((f) => f.impactPercent > 0).slice(0, limit);
  if (factors.length === 0) return <div className="muted">No explanation available.</div>;
  const max = Math.max(...factors.map((f) => f.impactPercent), 1);
  return (
    <div>
      {factors.map((f) => (
        <div className="fn-shap-row" key={f.feature} data-testid="shap-row">
          <div>
            <div className="fw-semibold">{featureLabel(f.feature)}</div>
            <div className="muted" style={{ fontSize: 12 }}>{featureValue(f.feature, f.value)}</div>
          </div>
          <div className="fn-shap-track" title={`${f.direction === "increases" ? "Raises" : "Lowers"} the fraud risk`}>
            <div className={`fn-shap-fill ${f.direction}`} style={{ width: `${(f.impactPercent / max) * 100}%` }} />
          </div>
          <div className="text-end-num fw-semibold" style={{ color: f.direction === "increases" ? "var(--fn-danger)" : "var(--fn-success)" }}>
            {f.direction === "increases" ? "+" : "-"}{f.impactPercent.toFixed(1)}%
          </div>
        </div>
      ))}
      <div className="fn-legend">
        <span><i style={{ background: "var(--fn-danger)" }} />raises fraud risk</span>
        <span><i style={{ background: "var(--fn-success)" }} />lowers fraud risk</span>
      </div>
    </div>
  );
}
