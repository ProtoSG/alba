import React, { useCallback, useEffect, useState } from 'react';
import { Alert, Platform, Switch, View } from 'react-native';
import type { CompositeScreenProps } from '@react-navigation/native';
import type { BottomTabScreenProps } from '@react-navigation/bottom-tabs';
import type { NativeStackScreenProps } from '@react-navigation/native-stack';
import { api } from '../api';
import { useAuth } from '../auth';
import { useGate } from '../gate';
import { DEFAULT_INTERVAL_DAYS, MAX_INTERVAL_DAYS, MIN_INTERVAL_DAYS, parseInterval } from '../logic/reminders';
import { applyReminder } from '../notifications';
import type { RootStackParamList, TabParamList } from '../navigation';
import { Button, Card, ErrorState, Field, LoadingState, Reveal, Screen, Text, colors, space } from '../ui';

type Props = CompositeScreenProps<BottomTabScreenProps<TabParamList, 'Settings'>, NativeStackScreenProps<RootStackParamList>>;

const fmtDate = (iso: string | null) => (iso ? new Date(iso).toLocaleDateString('es-PE', { day: '2-digit', month: 'long', year: 'numeric' }) : '—');

function confirm(title: string, message: string, confirmLabel: string, onConfirm: () => void) {
  if (Platform.OS === 'web') {
    if (typeof window !== 'undefined' && window.confirm(`${title}\n\n${message}`)) onConfirm();
    return;
  }
  Alert.alert(title, message, [
    { text: 'Cancelar', style: 'cancel' },
    { text: confirmLabel, style: 'destructive', onPress: onConfirm },
  ]);
}

// P12 Ajustes: consentimiento, recordatorios, perfil y cierre de sesión.
export default function SettingsScreen({ navigation }: Props) {
  const { logout } = useAuth();
  const { consent, refresh } = useGate();
  const [enabled, setEnabled] = useState(true);
  const [days, setDays] = useState(String(DEFAULT_INTERVAL_DAYS));
  const [loaded, setLoaded] = useState(false);
  const [error, setError] = useState('');
  const [fieldError, setFieldError] = useState('');
  const [status, setStatus] = useState('');
  const [busy, setBusy] = useState(false);

  const load = useCallback(() => {
    setError('');
    api
      .getReminders()
      .then((r) => {
        setEnabled(r.enabled);
        setDays(String(r.intervalDays));
        setLoaded(true);
      })
      .catch((e: Error) => setError(e.message));
  }, []);
  useEffect(load, [load]);

  const saveReminders = async (nextEnabled: boolean, nextDays: string) => {
    const n = parseInterval(nextDays);
    if (n === null) {
      setFieldError(`Ingresa un número entero de días entre ${MIN_INTERVAL_DAYS} y ${MAX_INTERVAL_DAYS}.`);
      return;
    }
    setFieldError('');
    setStatus('');
    setBusy(true);
    try {
      const saved = await api.saveReminders({ enabled: nextEnabled, intervalDays: n });
      setEnabled(saved.enabled);
      setDays(String(saved.intervalDays));
      const scheduled = await applyReminder(saved, true);
      if (!saved.enabled) setStatus('Recordatorios desactivados.');
      else if (scheduled) setStatus(`Te recordaremos cada ${saved.intervalDays} días.`);
      else setStatus(`Guardamos tu preferencia (cada ${saved.intervalDays} días), pero este dispositivo no puede mostrar notificaciones. Revisa los permisos.`);
    } catch (e) {
      setError((e as Error).message);
    } finally {
      setBusy(false);
    }
  };

  const revoke = () =>
    confirm('Revocar consentimiento', 'Ya no podrás hacer nuevas evaluaciones hasta aceptar de nuevo el consentimiento. ¿Quieres revocarlo?', 'Revocar', async () => {
      try {
        await api.revokeConsent();
        await applyReminder({ enabled: false, intervalDays: DEFAULT_INTERVAL_DAYS });
        await refresh(); // consent no longer up to date: the gate returns to Consentimiento
      } catch (e) {
        setError((e as Error).message);
      }
    });

  if (error && !loaded) return <Screen><ErrorState message={error} onRetry={load} /></Screen>;
  if (!loaded) return <Screen><LoadingState /></Screen>;

  return (
    <Screen>
      <Text variant="title" accessibilityRole="header">
        Ajustes
      </Text>

      <Reveal index={1} style={{ marginTop: space.lg }}>
        <Card style={{ padding: space.lg }}>
          <Text variant="heading">Consentimiento</Text>
          <Text tone="soft" style={{ marginTop: space.xs }}>
            {consent?.accepted && !consent.revokedAt ? `Aceptado · versión ${consent.version ?? '—'} · ${fmtDate(consent.acceptedAt)}` : 'Sin consentimiento vigente'}
          </Text>
          <Text variant="small" tone="soft" style={{ marginTop: space.xs, marginBottom: space.md }}>
            Si lo revocas, no podrás hacer nuevas evaluaciones hasta aceptarlo de nuevo.
          </Text>
          <Button title="Revocar consentimiento" variant="secondary" onPress={revoke} />
        </Card>
      </Reveal>

      <Reveal index={2} style={{ marginTop: space.lg }}>
        <Card style={{ padding: space.lg }}>
          <Text variant="heading">Recordatorios</Text>
          <View style={{ flexDirection: 'row', alignItems: 'center', minHeight: 48, marginTop: space.sm }}>
            <Text style={{ flex: 1, marginRight: space.md }}>Recordarme volver a evaluarme</Text>
            <Switch
              value={enabled}
              disabled={busy}
              onValueChange={(v) => {
                setEnabled(v);
                void saveReminders(v, days);
              }}
              trackColor={{ false: colors.control, true: colors.primary }}
              thumbColor="#fff"
              accessibilityLabel="Recordarme volver a evaluarme"
            />
          </View>
          <Field label="Cada cuántos días (1 a 90)" value={days} onChangeText={setDays} keyboardType="number-pad" editable={enabled} />
          {!!fieldError && (
            <Text variant="small" style={{ color: colors.errorInk, marginTop: -space.md, marginBottom: space.md }} accessibilityRole="alert">
              {fieldError}
            </Text>
          )}
          <Button title="Guardar recordatorio" onPress={() => saveReminders(enabled, days)} disabled={!enabled} loading={busy} />
          {!!status && (
            <Text variant="small" tone="soft" style={{ marginTop: space.sm }} accessibilityRole="alert">
              {status}
            </Text>
          )}
        </Card>
      </Reveal>

      <Reveal index={3} style={{ marginTop: space.lg, gap: space.sm }}>
        <Button title="Editar mi perfil" variant="secondary" onPress={() => navigation.navigate('ProfileEdit')} />
        <Button title="Cerrar sesión" variant="ghost" onPress={() => void logout()} />
      </Reveal>
      {!!error && (
        <Text variant="small" style={{ color: colors.errorInk, marginTop: space.md }} accessibilityRole="alert">
          {error}
        </Text>
      )}
    </Screen>
  );
}
