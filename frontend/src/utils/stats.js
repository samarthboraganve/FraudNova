/** For plain users: the stats endpoint is staff-only, so their dashboard aggregates their own recent transactions. */
export function computeStats(items) {
  const count = (status) => items.filter((t) => t.status === status).length;
  const approved = count("APPROVED");
  const flagged = count("FLAGGED");
  const blocked = count("BLOCKED");
  const analysed = approved + flagged + blocked;
  return {
    total: items.length,
    totalAmount: items.reduce((sum, t) => sum + Number(t.amount || 0), 0),
    underAnalysis: count("UNDER_ANALYSIS"),
    approved, flagged, blocked,
    fraudDetectionRate: analysed ? Math.round(((flagged + blocked) * 10000) / analysed) / 100 : 0,
  };
}
