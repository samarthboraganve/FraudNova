import EmptyState from "./EmptyState";

/**
 * columns: [{ key, header, render?(row), align?, width? }]. Rows are clickable when onRowClick is given.
 * While loading the first page it shows skeleton rows instead of a spinner, so the layout does not jump.
 */
export default function DataTable({ columns, rows, loading = false, rowKey = "id", onRowClick, emptyTitle = "Nothing to show", emptyHint }) {
  const empty = !loading && (!rows || rows.length === 0);
  return (
    <div className="fn-table-wrap">
      <table className="fn-table">
        <thead>
          <tr>{columns.map((c) => <th key={c.key} style={{ textAlign: c.align || "left", width: c.width }}>{c.header}</th>)}</tr>
        </thead>
        <tbody>
          {loading && Array.from({ length: 5 }).map((_, i) => (
            <tr key={`sk-${i}`} data-testid="skeleton-row">
              {columns.map((c) => <td key={c.key}><div className="fn-skeleton" style={{ width: `${55 + ((i * 13 + c.key.length * 7) % 35)}%` }} /></td>)}
            </tr>
          ))}
          {!loading && (rows || []).map((row, index) => {
            const key = typeof rowKey === "function" ? rowKey(row) : row[rowKey] ?? index;
            const open = onRowClick ? () => onRowClick(row) : undefined;
            return (
              <tr key={key} className={onRowClick ? "clickable" : undefined} onClick={open}
                  onKeyDown={open ? (e) => { if (e.key === "Enter") open(); } : undefined}
                  tabIndex={onRowClick ? 0 : undefined}>
                {columns.map((c) => (
                  <td key={c.key} style={{ textAlign: c.align || "left" }}>{c.render ? c.render(row) : row[c.key] ?? "-"}</td>
                ))}
              </tr>
            );
          })}
        </tbody>
      </table>
      {empty && <EmptyState title={emptyTitle} hint={emptyHint} />}
    </div>
  );
}
