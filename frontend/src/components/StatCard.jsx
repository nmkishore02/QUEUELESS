export default function StatCard({ label, value, tone = 'neutral', testId }) {
  return (
    <div className={`stat-card stat-${tone}`}>
      <span className="stat-label">{label}</span>
      <span className="stat-value" data-testid={testId}>{value}</span>
    </div>
  );
}
