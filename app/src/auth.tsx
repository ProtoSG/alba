import React, { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import * as SecureStore from 'expo-secure-store';
import { api, setSessionExpiredHandler, setToken, type AuthResponse } from './api';
import { SESSION_EXPIRED_MESSAGE, isTokenExpired } from './logic/errors';

type AuthCtx = {
  user: AuthResponse | null;
  ready: boolean;
  /** One-off message shown on the Acceso screen (session expired, consent declined). */
  notice: string;
  clearNotice: () => void;
  login: (email: string, password: string) => Promise<void>;
  register: (email: string, password: string) => Promise<void>;
  logout: (notice?: string) => Promise<void>;
};

const Ctx = createContext<AuthCtx>(null as unknown as AuthCtx);
export const useAuth = () => useContext(Ctx);
const KEY = 'session';

export function AuthProvider({ children }: { children: React.ReactNode }) {
  const [user, setUser] = useState<AuthResponse | null>(null);
  const [ready, setReady] = useState(false);
  const [notice, setNotice] = useState('');

  const logout = useCallback(async (message = '') => {
    setToken(null);
    setUser(null);
    setNotice(message);
    try {
      await SecureStore.deleteItemAsync(KEY);
    } catch {}
  }, []);

  useEffect(() => {
    setSessionExpiredHandler(() => {
      void logout(SESSION_EXPIRED_MESSAGE);
    });
    return () => setSessionExpiredHandler(null);
  }, [logout]);

  useEffect(() => {
    SecureStore.getItemAsync(KEY)
      .then((raw) => {
        if (!raw) return;
        const u = JSON.parse(raw) as AuthResponse;
        if (isTokenExpired(u.expiresAt)) {
          setNotice(SESSION_EXPIRED_MESSAGE);
          return;
        }
        setToken(u.token);
        setUser(u);
      })
      .catch(() => {})
      .finally(() => setReady(true));
  }, []);

  const persist = useCallback(async (u: AuthResponse) => {
    setToken(u.token);
    setNotice('');
    setUser(u);
    try {
      await SecureStore.setItemAsync(KEY, JSON.stringify(u));
    } catch {}
  }, []);

  const value = useMemo<AuthCtx>(
    () => ({
      user,
      ready,
      notice,
      clearNotice: () => setNotice(''),
      login: async (e, p) => persist(await api.login(e, p)),
      register: async (e, p) => persist(await api.register(e, p)),
      logout,
    }),
    [user, ready, notice, persist, logout],
  );
  return <Ctx.Provider value={value}>{children}</Ctx.Provider>;
}
