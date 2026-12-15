import { decideGate, type ConsentStatus } from '../logic/gate';

const consent = (over: Partial<ConsentStatus> = {}): ConsentStatus => ({
  accepted: true,
  version: '1.0',
  acceptedAt: '2026-01-01T00:00:00Z',
  revokedAt: null,
  currentVersion: '1.0',
  upToDate: true,
  ...over,
});

describe('decideGate', () => {
  it('waits while consent is unknown', () => expect(decideGate(null, null)).toBe('loading'));
  it('asks for consent when it is not up to date (never accepted, revoked or new version)', () => {
    expect(decideGate(consent({ accepted: false, upToDate: false }), null)).toBe('consent');
    expect(decideGate(consent({ revokedAt: '2026-02-01T00:00:00Z', upToDate: false }), true)).toBe('consent');
    expect(decideGate(consent({ currentVersion: '2.0', upToDate: false }), true)).toBe('consent');
  });
  it('waits for the profile check once consent is current', () => expect(decideGate(consent(), null)).toBe('loading'));
  it('asks for the profile when the server returned 404', () => expect(decideGate(consent(), false)).toBe('profile'));
  it('opens the main tabs when consent and profile are in place', () => expect(decideGate(consent(), true)).toBe('main'));
});
