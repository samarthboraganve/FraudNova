export default function RuleMatches({ matches }) {
  if (!matches || matches.length === 0) return <div className="muted">No rules matched this transaction.</div>;
  return (
    <div>
      {matches.map((m) => (
        <div className="fn-rule" key={m.ruleCode}>
          <div className="fn-rule-points">+{m.points}</div>
          <div>
            <div className="fw-semibold mono">{m.ruleCode}</div>
            <div className="muted">{m.detail}</div>
          </div>
        </div>
      ))}
    </div>
  );
}
