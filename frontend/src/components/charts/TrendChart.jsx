import { Area, AreaChart, CartesianGrid, ResponsiveContainer, Tooltip, XAxis, YAxis } from "recharts";

/** series: [{ key, label, color }]. data rows look like { date: "2026-11-20", total: 12, highRisk: 3 }. */
export default function TrendChart({ data, xKey = "date", series, height = 260 }) {
  if (!data || data.length === 0) return <div className="muted text-center py-5">No data for this period yet.</div>;
  return (
    <>
      <ResponsiveContainer width="100%" height={height}>
        <AreaChart data={data} margin={{ top: 8, right: 8, left: -18, bottom: 0 }}>
          <defs>
            {series.map((s) => (
              <linearGradient key={s.key} id={`g-${s.key}`} x1="0" y1="0" x2="0" y2="1">
                <stop offset="5%" stopColor={s.color} stopOpacity={0.25} />
                <stop offset="95%" stopColor={s.color} stopOpacity={0} />
              </linearGradient>
            ))}
          </defs>
          <CartesianGrid stroke="#e8ecf4" vertical={false} />
          <XAxis dataKey={xKey} tick={{ fill: "#6b7694", fontSize: 12 }} axisLine={false} tickLine={false} tickFormatter={(v) => String(v).slice(5)} />
          <YAxis allowDecimals={false} tick={{ fill: "#6b7694", fontSize: 12 }} axisLine={false} tickLine={false} />
          <Tooltip contentStyle={{ borderRadius: 12, border: "1px solid #e4e8f1", boxShadow: "0 8px 24px rgba(15,27,58,.12)" }} />
          {series.map((s) => (
            <Area key={s.key} type="monotone" dataKey={s.key} name={s.label} stroke={s.color} strokeWidth={2.5} fill={`url(#g-${s.key})`} />
          ))}
        </AreaChart>
      </ResponsiveContainer>
      <div className="fn-legend">
        {series.map((s) => <span key={s.key}><i style={{ background: s.color }} />{s.label}</span>)}
      </div>
    </>
  );
}
