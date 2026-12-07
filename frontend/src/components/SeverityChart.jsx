import { Bar, BarChart, Cell, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts';
import { SEVERITIES, SEVERITY_STYLES } from '../utils/issueUtils';

/** Compact bar chart of the number of findings per severity. */
function SeverityChart({ severityCounts }) {
  const data = SEVERITIES.map((severity) => ({
    severity,
    count: severityCounts[severity.toLowerCase()] || 0,
  }));

  return (
    <div className="h-36 w-full" role="img" aria-label={data.map((d) => `${d.severity}: ${d.count}`).join(', ')}>
      <ResponsiveContainer width="100%" height="100%">
        <BarChart data={data} margin={{ top: 8, right: 8, bottom: 0, left: -24 }} barCategoryGap="28%">
          <XAxis dataKey="severity" interval={0} tick={{ fontSize: 11, fill: '#64748B' }} axisLine={{ stroke: '#E2E8F0' }} tickLine={false} />
          <YAxis allowDecimals={false} tick={{ fontSize: 11, fill: '#64748B' }} axisLine={false} tickLine={false} />
          <Tooltip cursor={{ fill: '#F1F5F9' }} formatter={(value) => [value, 'Findings']} />
          <Bar dataKey="count" radius={[3, 3, 0, 0]} isAnimationActive={false}>
            {data.map((entry) => (
              <Cell key={entry.severity} fill={SEVERITY_STYLES[entry.severity].color} />
            ))}
          </Bar>
        </BarChart>
      </ResponsiveContainer>
    </div>
  );
}

export default SeverityChart;
