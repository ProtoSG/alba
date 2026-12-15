// First-run gate: Acceso -> Consentimiento -> Perfil -> Inicio. Pure so it can be unit-tested.
export type ConsentStatus = {
  accepted: boolean;
  version: string | null;
  acceptedAt: string | null;
  revokedAt: string | null;
  currentVersion: string;
  upToDate: boolean;
};

export type GateStep = 'loading' | 'consent' | 'profile' | 'main';

/**
 * @param consent consent status, or null while it has not been fetched
 * @param hasProfile true/false once known, null while unknown (only fetched after consent is up to date)
 */
export function decideGate(consent: ConsentStatus | null, hasProfile: boolean | null): GateStep {
  if (consent === null) return 'loading';
  if (!consent.upToDate) return 'consent';
  if (hasProfile === null) return 'loading';
  return hasProfile ? 'main' : 'profile';
}
