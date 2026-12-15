// Local repeating reminder (expo-notifications). Skipped gracefully on web or when permission is denied.
import { Platform } from 'react-native';
import * as Notifications from 'expo-notifications';
import { api } from './api';
import { REMINDER_ID, planReminder, type ReminderSettings } from './logic/reminders';

let configured = false;

function load() {
  if (Platform.OS === 'web') return null;
  if (!configured) {
    Notifications.setNotificationHandler({
      handleNotification: async () => ({ shouldShowAlert: true, shouldPlaySound: false, shouldSetBadge: false }),
    });
    configured = true;
  }
  return Notifications;
}

/** Cancels and reschedules the local reminder from the settings. Returns false when it could not be scheduled. */
export async function applyReminder(settings: ReminderSettings, askPermission = false): Promise<boolean> {
  try {
    if (!load()) return false;
    await Notifications.cancelScheduledNotificationAsync(REMINDER_ID).catch(() => {});
    const plan = planReminder(settings);
    if (plan.action === 'cancel') return true;
    let perm = await Notifications.getPermissionsAsync();
    if (!perm.granted && askPermission) perm = await Notifications.requestPermissionsAsync();
    if (!perm.granted) return false;
    if (Platform.OS === 'android') {
      await Notifications.setNotificationChannelAsync('reminders', { name: 'Recordatorios', importance: Notifications.AndroidImportance.DEFAULT });
    }
    await Notifications.scheduleNotificationAsync({
      identifier: REMINDER_ID,
      content: { title: 'Alba', body: 'Es un buen momento para tu próxima evaluación. Toma unos minutos para ti.' },
      trigger: { type: Notifications.SchedulableTriggerInputTypes.TIME_INTERVAL, seconds: plan.seconds, repeats: true, channelId: 'reminders' },
    });
    return true;
  } catch {
    return false;
  }
}

/** Reads the server preference and mirrors it locally (app start and after each assessment). */
export async function syncReminders(): Promise<void> {
  try {
    await applyReminder(await api.getReminders());
  } catch {}
}
