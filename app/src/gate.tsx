import React, { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import { api, type Profile } from './api';
import { decideGate, type ConsentStatus, type GateStep } from './logic/gate';
import { syncReminders } from './notifications';

type GateCtx = {
  step: GateStep;
  error: string;
  profile: Profile | null;
  consent: ConsentStatus | null;
  refresh: () => Promise<void>;
};
const Ctx = createContext<GateCtx>(null as unknown as GateCtx);
export const useGate = () => useContext(Ctx);

// Loads consent status then profile after login and exposes the first-run gate decision.
export function GateProvider({ children }: { children: React.ReactNode }) {
  const [consent, setConsent] = useState<ConsentStatus | null>(null);
  const [hasProfile, setHasProfile] = useState<boolean | null>(null);
  const [profile, setProfile] = useState<Profile | null>(null);
  const [error, setError] = useState('');

  const refresh = useCallback(async () => {
    setError('');
    try {
      const c = await api.consentStatus();
      setConsent(c);
      if (!c.upToDate) {
        setHasProfile(null);
        return;
      }
      const p = await api.getProfile();
      setProfile(p);
      setHasProfile(p !== null);
    } catch (e) {
      setError((e as Error).message);
    }
  }, []);

  useEffect(() => {
    void refresh();
  }, [refresh]);

  const step = decideGate(consent, hasProfile);
  useEffect(() => {
    if (step === 'main') void syncReminders();
  }, [step]);

  const value = useMemo(() => ({ step, error, profile, consent, refresh }), [step, error, profile, consent, refresh]);
  return <Ctx.Provider value={value}>{children}</Ctx.Provider>;
}
