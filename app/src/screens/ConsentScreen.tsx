import React, { useCallback, useEffect, useState } from 'react';
import { View } from 'react-native';
import { api, type ConsentDocument } from '../api';
import { useAuth } from '../auth';
import { useGate } from '../gate';
import { Button, Card, Checkbox, ErrorState, LoadingState, Reveal, Screen, Text, colors, radius, space } from '../ui';

export const CONSENT_DECLINED_NOTICE = 'Sin tu consentimiento no podemos continuar con Alba. Puedes volver cuando quieras y revisarlo de nuevo.';

// P02 Consentimiento: finalidad, datos tratados, voluntariedad y cómo revocar.
export default function ConsentScreen() {
  const { logout } = useAuth();
  const { refresh } = useGate();
  const [doc, setDoc] = useState<ConsentDocument | null>(null);
  const [error, setError] = useState('');
  const [checked, setChecked] = useState(false);
  const [busy, setBusy] = useState(false);
  const [showFull, setShowFull] = useState(false);

  const load = useCallback(() => {
    setError('');
    api.consentDocument().then(setDoc).catch((e: Error) => setError(e.message));
  }, []);
  useEffect(load, [load]);

  const accept = async () => {
    if (!doc || !checked) return;
    setBusy(true);
    setError('');
    try {
      await api.acceptConsent(doc.version);
      await refresh();
    } catch (e) {
      setError((e as Error).message);
      setBusy(false);
    }
  };

  if (!doc) {
    return <Screen top>{error ? <ErrorState message={error} onRetry={load} /> : <LoadingState label="Cargando el consentimiento…" />}</Screen>;
  }
  const sections = [
    { title: 'Para qué usamos tus datos', body: doc.purpose },
    { title: 'Qué datos tratamos', body: doc.dataProcessed },
    { title: 'Tu participación es voluntaria', body: doc.voluntary },
    { title: 'Cómo revocar tu consentimiento', body: doc.howToRevoke },
  ];
  return (
    <Screen top>
      <Reveal>
        <Text variant="title" accessibilityRole="header">
          Consentimiento informado
        </Text>
        <Text variant="small" tone="faint" style={{ marginTop: space.xs, marginBottom: space.lg }}>
          Versión {doc.version}
        </Text>
      </Reveal>
      {sections.map((sec, i) => (
        <Reveal key={sec.title} index={i + 1} style={{ marginBottom: space.md }}>
          <Card style={{ padding: space.lg }}>
            <Text variant="heading">{sec.title}</Text>
            <Text tone="soft" style={{ marginTop: space.xs }}>
              {sec.body}
            </Text>
          </Card>
        </Reveal>
      ))}
      {!!doc.body && (
        <View style={{ marginBottom: space.md }}>
          <Button title={showFull ? 'Ocultar el texto completo' : 'Leer el texto completo'} variant="ghost" onPress={() => setShowFull(!showFull)} />
          {showFull && (
            <Card style={{ padding: space.lg }}>
              <Text variant="small" tone="soft">
                {doc.body}
              </Text>
            </Card>
          )}
        </View>
      )}
      <Card tone={{ tint: colors.surface, line: colors.control }} style={{ padding: space.lg, borderWidth: 1.5, borderRadius: radius.md, marginBottom: space.lg }}>
        <Checkbox testID="consent-checkbox" label="He leído y acepto el consentimiento informado." checked={checked} onChange={setChecked} />
      </Card>
      {!!error && (
        <View style={{ backgroundColor: colors.errorTint, padding: space.md, borderRadius: radius.sm, marginBottom: space.md }} accessibilityRole="alert">
          <Text variant="small" style={{ color: colors.errorInk }}>
            {error}
          </Text>
        </View>
      )}
      <View style={{ gap: space.sm }}>
        <Button title="Acepto" onPress={accept} disabled={!checked} loading={busy} />
        <Button title="No acepto" variant="secondary" disabled={busy} onPress={() => void logout(CONSENT_DECLINED_NOTICE)} hint="Cierra tu sesión y vuelve al acceso" />
      </View>
    </Screen>
  );
}
