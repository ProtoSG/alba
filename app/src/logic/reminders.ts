// Pure planning for the local repeating reminder (the server stores the preference, RF08 / RN09).
export const DEFAULT_INTERVAL_DAYS = 14;
export const MIN_INTERVAL_DAYS = 1;
export const MAX_INTERVAL_DAYS = 90;
export const REMINDER_ID = 'alba-reassessment';
const DAY_SECONDS = 24 * 60 * 60;

export type ReminderSettings = { enabled: boolean; intervalDays: number; nextDueAt?: string | null };
export type ReminderPlan = { action: 'cancel' } | { action: 'schedule'; seconds: number };

/** Parses the interval field; returns null when it is not an integer in 1..90. */
export function parseInterval(text: string): number | null {
  if (!/^\d+$/.test(text.trim())) return null;
  const n = Number(text.trim());
  return n >= MIN_INTERVAL_DAYS && n <= MAX_INTERVAL_DAYS ? n : null;
}

export function planReminder(settings: ReminderSettings): ReminderPlan {
  if (!settings.enabled) return { action: 'cancel' };
  const days = Math.min(MAX_INTERVAL_DAYS, Math.max(MIN_INTERVAL_DAYS, Math.round(settings.intervalDays || DEFAULT_INTERVAL_DAYS)));
  return { action: 'schedule', seconds: days * DAY_SECONDS };
}
