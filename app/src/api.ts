import { API_URL } from './config';
import { ApiError, NETWORK_MESSAGE, isSessionExpired, toApiError } from './logic/errors';
import type { ConsentStatus } from './logic/gate';
import type { ProfilePayload, Sex, LivesWith } from './logic/profileForm';
import type { Severity } from './phq9';

export { ApiError } from './logic/errors';

// Types follow contract C2 (camelCase).
export type AuthResponse = { token: string; expiresAt: string; userId: string };
export type ConsentDocument = { version: string; purpose: string; dataProcessed: string; voluntary: string; howToRevoke: string; body: string };
export type { ConsentStatus };

export type Profile = {
  sex: Sex;
  age: number;
  semester: number;
  healthSciences: boolean;
  livesWith: LivesWith;
  works: boolean;
  incomeReduction: boolean;
  perceivedSes: number;
  sleepHours: number;
  sleepQuality: number;
  pss4Score: number;
  socialSupportScore: number;
};

export type RiskBand = 'low' | 'moderate' | 'high';
export type HelpResource = { name: string; phone: string; detail: string };
export type Prediction = {
  status: 'AVAILABLE' | 'UNAVAILABLE' | 'DISABLED';
  probability: number | null;
  positive: boolean | null;
  threshold: number | null;
  modelVersion: string | null;
};

export type Assessment = {
  id: string;
  createdAt: string;
  answers: number[];
  totalScore: number;
  severityLevel: Severity;
  highRisk: boolean;
  item9Positive: boolean;
  riskBand: RiskBand;
  screeningNotice: string;
  helpResources: HelpResource[];
  prediction: Prediction;
};

export type ContentSummary = { id: string; title: string; summary: string; technique: string; riskLevels: RiskBand[]; disclaimer: string };
export type ContentDetail = ContentSummary & { body: string };

export type ReminderSettings = { enabled: boolean; intervalDays: number; nextDueAt: string | null };
export type WellbeingContactBody = {
  channel: 'EMAIL' | 'PHONE';
  contactValue: string;
  message?: string;
  shareLatestResult: boolean;
  assessmentId?: string;
};
export type WellbeingContactResult = { id: string; createdAt: string; status: string };

let token: string | null = null;
let onSessionExpired: (() => void) | null = null;
export const setToken = (t: string | null) => {
  token = t;
};
/** Registered by the auth provider: called when an authenticated call gets a 401. */
export const setSessionExpiredHandler = (fn: (() => void) | null) => {
  onSessionExpired = fn;
};

async function request<T>(path: string, init: RequestInit = {}, opts: { auth?: boolean } = {}): Promise<T> {
  const authenticated = opts.auth !== false && token !== null;
  let res: Response;
  try {
    res = await fetch(`${API_URL}${path}`, {
      ...init,
      headers: {
        'Content-Type': 'application/json',
        ...(authenticated ? { Authorization: `Bearer ${token}` } : {}),
      },
    });
  } catch {
    throw new ApiError(0, 'RED', NETWORK_MESSAGE);
  }
  if (!res.ok) {
    let body: unknown = null;
    try {
      body = await res.json();
    } catch {}
    const err = toApiError(res.status, body as { code?: unknown; message?: unknown } | null, authenticated);
    if (isSessionExpired(err) && authenticated) onSessionExpired?.();
    throw err;
  }
  if (res.status === 204) return undefined as T;
  return res.json() as Promise<T>;
}

const json = (body: unknown) => JSON.stringify(body);

export const api = {
  register: (email: string, password: string) => request<AuthResponse>('/api/auth/register', { method: 'POST', body: json({ email, password }) }, { auth: false }),
  login: (email: string, password: string) => request<AuthResponse>('/api/auth/login', { method: 'POST', body: json({ email, password }) }, { auth: false }),

  consentDocument: () => request<ConsentDocument>('/api/consent/document'),
  consentStatus: () => request<ConsentStatus>('/api/consent'),
  acceptConsent: (version: string) => request<ConsentStatus>('/api/consent', { method: 'POST', body: json({ version }) }),
  revokeConsent: () => request<void>('/api/consent', { method: 'DELETE' }),

  /** Returns null when the student has no profile yet (404 PERFIL_NO_REGISTRADO). */
  getProfile: async (): Promise<Profile | null> => {
    try {
      return await request<Profile>('/api/profile');
    } catch (e) {
      if (e instanceof ApiError && e.status === 404) return null;
      throw e;
    }
  },
  saveProfile: (body: ProfilePayload) => request<Profile>('/api/profile', { method: 'PUT', body: json(body) }),

  createAssessment: (answers: number[]) => request<Assessment>('/api/assessments', { method: 'POST', body: json({ answers }) }),
  history: () => request<Assessment[]>('/api/assessments'),
  assessment: (id: string) => request<Assessment>(`/api/assessments/${id}`),

  contentList: (risk?: RiskBand) => request<ContentSummary[]>(`/api/content${risk ? `?risk=${risk}` : ''}`),
  contentDetail: (id: string) => request<ContentDetail>(`/api/content/${id}`),

  sendWellbeingContact: (body: WellbeingContactBody) => request<WellbeingContactResult>('/api/wellbeing-contacts', { method: 'POST', body: json(body) }),

  getReminders: () => request<ReminderSettings>('/api/reminders'),
  saveReminders: (body: { enabled: boolean; intervalDays: number }) => request<ReminderSettings>('/api/reminders', { method: 'PUT', body: json(body) }),
};
