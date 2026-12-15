import { DEFAULT_INTERVAL_DAYS, parseInterval, planReminder } from '../logic/reminders';

describe('planReminder', () => {
  it('defaults to 14 days', () => expect(DEFAULT_INTERVAL_DAYS).toBe(14));
  it('cancels when disabled', () => expect(planReminder({ enabled: false, intervalDays: 14 })).toEqual({ action: 'cancel' }));
  it('schedules a repeating trigger in seconds', () => {
    expect(planReminder({ enabled: true, intervalDays: 14 })).toEqual({ action: 'schedule', seconds: 14 * 86400 });
    expect(planReminder({ enabled: true, intervalDays: 1 })).toEqual({ action: 'schedule', seconds: 86400 });
  });
  it('clamps out-of-range intervals to 1..90', () => {
    expect(planReminder({ enabled: true, intervalDays: 400 })).toEqual({ action: 'schedule', seconds: 90 * 86400 });
    expect(planReminder({ enabled: true, intervalDays: -3 })).toEqual({ action: 'schedule', seconds: 86400 });
  });
});

describe('parseInterval', () => {
  it('accepts integers 1..90', () => {
    expect(parseInterval('14')).toBe(14);
    expect(parseInterval(' 90 ')).toBe(90);
  });
  it('rejects everything else', () => {
    for (const bad of ['0', '91', '1.5', '-2', 'abc', '']) expect(parseInterval(bad)).toBeNull();
  });
});
