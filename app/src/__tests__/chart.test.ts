import { MAX_SCORE, REFERENCE_LINES, buildChart, shortDate } from '../logic/chart';

const mk = (n: number) => Array.from({ length: n }, (_, i) => ({ id: `id${n - i}`, totalScore: (i * 3) % 28, createdAt: new Date(2026, 0, 30 - i, 12).toISOString() }));

describe('buildChart', () => {
  const g = buildChart(mk(5), 360, 12);
  it('places reference lines at 10, 15 and 20 in ascending height', () => {
    expect(REFERENCE_LINES).toEqual([10, 15, 20]);
    expect(g.refs.map((r) => r.value)).toEqual([10, 15, 20]);
    expect(g.refs[0].y).toBeGreaterThan(g.refs[1].y);
    expect(g.refs[1].y).toBeGreaterThan(g.refs[2].y);
    expect(g.refs[0].y).toBeCloseTo(g.y(10));
  });
  it('maps 0 to the bottom and 27 to the top of the plot', () => {
    expect(g.y(0)).toBeCloseTo(g.plot.bottom);
    expect(g.y(MAX_SCORE)).toBeCloseTo(g.plot.top);
    expect(g.y(100)).toBeCloseTo(g.plot.top);
  });
  it('draws oldest to newest, left to right, newest labelled', () => {
    const xs = g.points.map((p) => p.x);
    expect([...xs].sort((a, b) => a - b)).toEqual(xs);
    expect(g.points[g.points.length - 1].id).toBe('id5');
    expect(g.xLabels.some((l) => l.x === xs[xs.length - 1])).toBe(true);
    expect(g.path.startsWith('M')).toBe(true);
  });
  it('centres a single point', () => {
    const one = buildChart(mk(1), 300, 12);
    expect(one.points).toHaveLength(1);
    expect(one.points[0].x).toBeCloseTo(150);
  });
  it('keeps at most 12 points', () => expect(buildChart(mk(20), 400, 12).points).toHaveLength(12));
  it('scales margins and height with the font size', () => {
    const big = buildChart(mk(5), 360, 24);
    expect(big.plot.left).toBeGreaterThan(g.plot.left);
    expect(big.height).toBeGreaterThan(g.height);
  });
  it('thins x labels when they would not fit', () => {
    const dense = buildChart(mk(12), 300, 24);
    expect(dense.xLabels.length).toBeLessThan(12);
  });
  it('formats short dates as DD/MM', () => expect(shortDate(new Date(2026, 2, 5, 12).toISOString())).toBe('05/03'));
});
