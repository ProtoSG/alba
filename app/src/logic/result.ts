// Presentation rules for the model estimate box (kept pure for tests).
export type PredictionLike = { status: 'AVAILABLE' | 'UNAVAILABLE' | 'DISABLED'; probability: number | null };

/** Probability as a whole percent, or null when the estimate must read "Estimación no disponible". */
export function estimatePercent(p: PredictionLike | null | undefined): number | null {
  if (!p || p.status !== 'AVAILABLE' || p.probability === null || p.probability === undefined) return null;
  if (Number.isNaN(p.probability)) return null;
  return Math.round(Math.max(0, Math.min(1, p.probability)) * 100);
}
