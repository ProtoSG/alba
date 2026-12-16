import { colors, severity } from '../ui/tokens';

const lum = (hex: string) => {
  const c = [1, 3, 5].map((i) => parseInt(hex.slice(i, i + 2), 16) / 255).map((v) => (v <= 0.03928 ? v / 12.92 : ((v + 0.055) / 1.055) ** 2.4));
  return 0.2126 * c[0] + 0.7152 * c[1] + 0.0722 * c[2];
};
const ratio = (a: string, b: string) => (Math.max(lum(a), lum(b)) + 0.05) / (Math.min(lum(a), lum(b)) + 0.05);

describe('accessibility contrast (S12)', () => {
  const textPairs: [string, string, string][] = [
    ['ink/canvas', colors.ink, colors.canvas],
    ['inkSoft/canvas', colors.inkSoft, colors.canvas],
    ['inkSoft/surface', colors.inkSoft, colors.surface],
    ['inkSoft/surfaceAlt', colors.inkSoft, colors.surfaceAlt],
    ['inkFaint/canvas', colors.inkFaint, colors.canvas],
    ['inkFaint/surface', colors.inkFaint, colors.surface],
    ['primary/canvas', colors.primary, colors.canvas],
    ['primary/primaryTint', colors.primary, colors.primaryTint],
    ['onPrimary/primary', colors.onPrimary, colors.primary],
    ['onPrimary/careSolid', colors.onPrimary, colors.careSolid],
    ['info/infoTint', colors.info, colors.infoTint],
    ['careInk/careTint', colors.careInk, colors.careTint],
    ['errorInk/errorTint', colors.errorInk, colors.errorTint],
    ['errorInk/canvas', colors.errorInk, colors.canvas],
    ...(Object.entries(severity).map(([k, v]) => [`severity ${k}`, v.ink, v.tint]) as [string, string, string][]),
  ];
  it.each(textPairs)('text %s is at least 4.5:1', (_n, fg, bg) => expect(ratio(fg, bg)).toBeGreaterThanOrEqual(4.5));

  it.each([
    ['surface', colors.surface],
    ['canvas', colors.canvas],
    ['surfaceAlt', colors.surfaceAlt],
    ['primaryTint', colors.primaryTint],
  ])('control border is at least 3:1 on %s', (_n, bg) => expect(ratio(colors.control, bg)).toBeGreaterThanOrEqual(3));
});
