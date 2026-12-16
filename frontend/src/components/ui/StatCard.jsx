export default function StatCard({ label, value, icon: Icon, tone = "accent", hint, loading = false }) {
  return (
    <div className="fn-card fn-stat" data-testid="stat-card">
      <div className="fn-stat-top">
        <span className="fn-stat-label">{label}</span>
        {Icon && <span className={`fn-chip ${tone}`}><Icon size={19} aria-hidden="true" /></span>}
      </div>
      {loading ? <div className="fn-skeleton" style={{ width: "60%", height: 30, marginTop: 4 }} /> : <div className="fn-stat-value">{value}</div>}
      {hint && <div className="fn-stat-hint">{hint}</div>}
    </div>
  );
}
