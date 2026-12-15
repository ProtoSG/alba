import { RISK_BAND_LABEL, SEVERITY_EXPLAIN, SEVERITY_LABEL, riskBandLabel, severityLabel } from '../phq9';
import { FALLBACK_RESOURCES, resourcesToShow, telUrl } from '../logic/help';
import { estimatePercent } from '../logic/result';
import { validateContactValue } from '../logic/contact';

describe('severity and risk band labels', () => {
  it('labels the five severity levels', () => {
    expect(Object.keys(SEVERITY_LABEL)).toHaveLength(5);
    expect(severityLabel('MODERATELY_SEVERE')).toBe('Moderadamente severa');
    expect(severityLabel('UNKNOWN')).toBe('UNKNOWN');
  });
  it('labels the risk bands', () => {
    expect(RISK_BAND_LABEL).toEqual({ low: 'Bajo', moderate: 'Moderado', high: 'Alto' });
    expect(riskBandLabel('high')).toBe('Alto');
    expect(riskBandLabel(null)).toBe('');
  });
  it('never words the severity as a diagnosis', () => {
    for (const text of Object.values(SEVERITY_EXPLAIN)) {
      expect(text).not.toMatch(/sugiere|indican|diagn[oó]stic|tienes/i);
    }
  });
});

describe('help resources', () => {
  it('falls back to Línea 113 opción 5 and SAMU 106', () => {
    expect(resourcesToShow([])).toBe(FALLBACK_RESOURCES);
    expect(resourcesToShow(undefined).map((r) => r.phone)).toEqual(['113', '106']);
    expect(FALLBACK_RESOURCES[0].name).toBe('Línea 113, opción 5');
  });
  it('prefers the server resources', () => {
    const server = [{ name: 'X', phone: '100', detail: '' }];
    expect(resourcesToShow(server)).toBe(server);
  });
  it('builds tel: urls', () => expect(telUrl('113')).toBe('tel:113'));
});

describe('estimatePercent', () => {
  it('returns a rounded percent only when AVAILABLE', () => {
    expect(estimatePercent({ status: 'AVAILABLE', probability: 0.376 })).toBe(38);
  });
  it('is null (Estimación no disponible) otherwise', () => {
    expect(estimatePercent({ status: 'UNAVAILABLE', probability: null })).toBeNull();
    expect(estimatePercent({ status: 'DISABLED', probability: 0.9 })).toBeNull();
    expect(estimatePercent({ status: 'AVAILABLE', probability: null })).toBeNull();
    expect(estimatePercent(undefined)).toBeNull();
  });
});

describe('validateContactValue', () => {
  it('validates email and phone', () => {
    expect(validateContactValue('EMAIL', 'a@b.pe')).toBeNull();
    expect(validateContactValue('EMAIL', 'a@b')).not.toBeNull();
    expect(validateContactValue('PHONE', '+51 987 654 321')).toBeNull();
    expect(validateContactValue('PHONE', '12')).not.toBeNull();
    expect(validateContactValue('PHONE', '')).not.toBeNull();
  });
});
