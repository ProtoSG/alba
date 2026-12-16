import { SCREENING_LEGEND, buildChartSvg, buildReportHtml, formatDateTime, type ReportItem } from '../logic/report';

const items: ReportItem[] = [
  { id: 'c', createdAt: '2026-03-20T15:00:00', totalScore: 16, severityLevel: 'MODERATELY_SEVERE' },
  { id: 'b', createdAt: '2026-03-06T15:00:00', totalScore: 11, severityLevel: 'MODERATE' },
  { id: 'a', createdAt: '2026-02-20T15:00:00', totalScore: 4, severityLevel: 'MINIMAL' },
];

describe('buildReportHtml', () => {
  const html = buildReportHtml(items, new Date('2026-03-21T10:00:00'));
  it('contains the screening legend', () => {
    expect(html).toContain('Resultado de tamizaje, no diagnóstico');
    expect(html).toContain(SCREENING_LEGEND);
  });
  it('has one table row per assessment with date, score and level', () => {
    expect((html.match(/<tr><td>/g) ?? []).length).toBe(items.length);
    for (const a of items) {
      expect(html).toContain(formatDateTime(a.createdAt));
      expect(html).toContain(`${a.totalScore} / 27`);
    }
    expect(html).toContain('Moderadamente severa');
    expect(html).toContain('Mínima');
  });
  it('lists the newest first', () => {
    expect(html.indexOf('16 / 27')).toBeLessThan(html.indexOf('4 / 27'));
  });
  it('embeds the evolution chart as inline SVG with dashed reference lines', () => {
    expect(html).toContain('<svg');
    expect((html.match(/stroke-dasharray/g) ?? []).length).toBe(3);
  });
  it('asks for more assessments instead of a chart when there is only one', () => {
    const one = buildReportHtml([items[0]]);
    expect(one).not.toContain('<svg');
    expect(one).toContain('dos o más evaluaciones');
    expect(one).toContain(SCREENING_LEGEND);
  });
});

describe('buildChartSvg', () => {
  it('labels the reference lines 10, 15 and 20', () => {
    const svg = buildChartSvg(items);
    for (const v of ['10', '15', '20']) expect(svg).toContain(`>${v}</text>`);
  });
});
