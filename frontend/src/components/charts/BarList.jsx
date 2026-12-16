/** items: [{ label, value (text), percent (0-100), tone? }]. The "top contributors" list from the reference design. */
export default function BarList({ items, emptyText = "Nothing to show yet." }) {
  if (!items || items.length === 0) return <div className="muted py-3">{emptyText}</div>;
  return (
    <div className="fn-barlist">
      {items.map((item) => (
        <div className="fn-barlist-row" key={item.label}>
          <div className="top"><span>{item.label}</span><span>{item.value}</span></div>
          <div className="fn-barlist-track" role="progressbar" aria-valuenow={Math.round(item.percent)} aria-valuemin={0} aria-valuemax={100} aria-label={item.label}>
            <div className={`fn-barlist-fill ${item.tone || ""}`} style={{ width: `${Math.max(2, Math.min(100, item.percent))}%` }} />
          </div>
        </div>
      ))}
    </div>
  );
}
