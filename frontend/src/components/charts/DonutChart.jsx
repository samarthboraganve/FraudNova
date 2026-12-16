import { Cell, Pie, PieChart, ResponsiveContainer, Tooltip } from "recharts";

/** data: [{ name, value, color }] */
export default function DonutChart({ data, height = 220 }) {
  const total = data.reduce((sum, d) => sum + d.value, 0);
  if (!total) return <div className="muted text-center py-5">No data yet.</div>;
  return (
    <>
      <ResponsiveContainer width="100%" height={height}>
        <PieChart>
          <Pie data={data} dataKey="value" nameKey="name" innerRadius="62%" outerRadius="90%" paddingAngle={2} stroke="none">
            {data.map((d) => <Cell key={d.name} fill={d.color} />)}
          </Pie>
          <Tooltip contentStyle={{ borderRadius: 12, border: "1px solid #e4e8f1" }} />
        </PieChart>
      </ResponsiveContainer>
      <div className="fn-legend">
        {data.map((d) => <span key={d.name}><i style={{ background: d.color }} />{d.name} ({d.value})</span>)}
      </div>
    </>
  );
}
