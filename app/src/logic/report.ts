// HTML builder for the progress report (RF12). Pure: the screen only hands the result to expo-print.
import { buildChart, REFERENCE_NOTE } from './chart';
import { SEVERITY_LABEL, type Severity } from '../phq9';

export const SCREENING_LEGEND = 'Resultado de tamizaje, no diagnóstico';

export type ReportItem = { id: string; createdAt: string; totalScore: number; severityLevel: Severity };

const esc = (s: string) => s.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');

export function formatDateTime(iso: string): string {
  const d = new Date(iso);
  const p = (n: number) => String(n).padStart(2, '0');
  return `${p(d.getDate())}/${p(d.getMonth() + 1)}/${d.getFullYear()} ${p(d.getHours())}:${p(d.getMinutes())}`;
}

/** Inline SVG of the evolution chart with dashed reference lines at 10, 15 and 20. */
export function buildChartSvg(items: ReportItem[], width = 640, fontSize = 12): string {
  const g = buildChart(items, width, fontSize);
  const { left, right } = g.plot;
  const parts: string[] = [
    `<svg xmlns="http://www.w3.org/2000/svg" width="${g.width}" height="${g.height}" viewBox="0 0 ${g.width} ${g.height}" role="img" aria-label="Evolución del puntaje PHQ-9">`,
    `<line x1="${left}" x2="${right}" y1="${g.y(0)}" y2="${g.y(0)}" stroke="#4B5B60" stroke-width="1"/>`,
    `<text x="${left - 6}" y="${g.y(0) + fontSize / 3}" font-size="${fontSize}" text-anchor="end" fill="#4B5B60">0</text>`,
    `<text x="${left - 6}" y="${g.y(27) + fontSize / 3}" font-size="${fontSize}" text-anchor="end" fill="#4B5B60">27</text>`,
  ];
  for (const r of g.refs) {
    parts.push(
      `<line x1="${left}" x2="${right}" y1="${r.y}" y2="${r.y}" stroke="#4B5B60" stroke-width="1" stroke-dasharray="6 4"/>`,
      `<text x="${right + 6}" y="${r.y + fontSize / 3}" font-size="${fontSize}" fill="#4B5B60">${r.label}</text>`,
    );
  }
  if (g.points.length > 1) parts.push(`<path d="${g.path}" fill="none" stroke="#2A6F6B" stroke-width="2.5" stroke-linejoin="round"/>`);
  for (const p of g.points) parts.push(`<circle cx="${p.x.toFixed(1)}" cy="${p.y.toFixed(1)}" r="5" fill="#fff" stroke="#2A6F6B" stroke-width="3"/>`);
  for (const l of g.xLabels) parts.push(`<text x="${l.x.toFixed(1)}" y="${g.height - fontSize}" font-size="${fontSize}" text-anchor="middle" fill="#4B5B60">${esc(l.text)}</text>`);
  parts.push('</svg>');
  return parts.join('');
}

/** @param items history, newest first. */
export function buildReportHtml(items: ReportItem[], generatedAt: Date = new Date()): string {
  const rows = items
    .map((a) => `<tr><td>${esc(formatDateTime(a.createdAt))}</td><td>${a.totalScore} / 27</td><td>${esc(SEVERITY_LABEL[a.severityLevel] ?? a.severityLevel)}</td></tr>`)
    .join('');
  const chart = items.length >= 2 ? `${buildChartSvg(items)}<p class="note">${esc(REFERENCE_NOTE)}</p>` : '<p class="note">Se necesitan dos o más evaluaciones para mostrar la evolución.</p>';
  return `<!DOCTYPE html><html lang="es"><head><meta charset="utf-8"/><title>Informe de progreso - Alba</title>
<style>body{font-family:Arial,Helvetica,sans-serif;color:#1E2B2F;margin:32px}h1{font-size:22px}table{border-collapse:collapse;width:100%;margin:16px 0}th,td{border:1px solid #4B5B60;padding:6px 10px;text-align:left;font-size:14px}th{background:#E8EFEE}.legend{font-weight:bold;margin:16px 0;padding:10px;border:2px solid #2A6F6B}.note{font-size:12px;color:#4B5B60}</style></head><body>
<h1>Informe de progreso - Alba</h1>
<p class="note">Generado el ${esc(formatDateTime(generatedAt.toISOString()))}</p>
<p class="legend">${SCREENING_LEGEND}</p>
<h2>Historial (más reciente primero)</h2>
<table><thead><tr><th>Fecha</th><th>Puntaje PHQ-9</th><th>Nivel</th></tr></thead><tbody>${rows}</tbody></table>
<h2>Evolución</h2>
${chart}
<p class="note">${SCREENING_LEGEND}. No reemplaza la evaluación de un profesional de salud mental.</p>
</body></html>`;
}
