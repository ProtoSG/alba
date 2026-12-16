// Pure geometry for the evolution chart (screen and PDF share it). Sizes derive from the font size
// so labels scale with the system font setting.
export const MAX_SCORE = 27;
export const REFERENCE_LINES = [10, 15, 20] as const;
export const REFERENCE_NOTE = 'Líneas punteadas: 10 (síntomas moderados), 15 (moderadamente severos) y 20 (severos).';

export type ChartItem = { id: string; totalScore: number; createdAt: string };
export type ChartGeometry = {
  width: number;
  height: number;
  fontSize: number;
  plot: { left: number; right: number; top: number; bottom: number };
  y: (v: number) => number;
  points: { id: string; x: number; y: number; value: number }[];
  path: string;
  refs: { value: number; y: number; label: string }[];
  xLabels: { x: number; text: string }[];
};

export function shortDate(iso: string): string {
  const d = new Date(iso);
  const p = (n: number) => String(n).padStart(2, '0');
  return `${p(d.getDate())}/${p(d.getMonth() + 1)}`;
}

/** @param items history, newest first. The chart draws the last `maxPoints`, oldest to newest. */
export function buildChart(items: ChartItem[], width: number, fontSize: number, maxPoints = 12): ChartGeometry {
  const data = [...items].reverse().slice(-maxPoints);
  const plotH = 150;
  const top = Math.round(fontSize * 1.2);
  const bottom = Math.round(fontSize * 2.4);
  const left = Math.round(fontSize * 2.4);
  const right = Math.round(fontSize * 2.4);
  const height = top + plotH + bottom;
  const iw = Math.max(0, width - left - right);
  const y = (v: number) => top + plotH - (Math.max(0, Math.min(MAX_SCORE, v)) / MAX_SCORE) * plotH;
  const x = (i: number) => left + (data.length <= 1 ? iw / 2 : (i / (data.length - 1)) * iw);
  const points = data.map((d, i) => ({ id: d.id, x: x(i), y: y(d.totalScore), value: d.totalScore }));
  const path = points.map((p, i) => `${i === 0 ? 'M' : 'L'}${p.x.toFixed(1)} ${p.y.toFixed(1)}`).join(' ');
  const labelW = fontSize * 3.4;
  const step = Math.max(1, Math.ceil((data.length * labelW) / Math.max(iw, 1)));
  const xLabels = data
    .map((d, i) => ({ x: x(i), text: shortDate(d.createdAt), keep: (data.length - 1 - i) % step === 0 }))
    .filter((l) => l.keep)
    .map(({ x: lx, text }) => ({ x: lx, text }));
  const refs = REFERENCE_LINES.map((v) => ({ value: v, y: y(v), label: String(v) }));
  return { width, height, fontSize, plot: { left, right: width - right, top, bottom: top + plotH }, y, points, path, refs, xLabels };
}
