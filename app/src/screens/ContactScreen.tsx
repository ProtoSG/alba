import React, { useState } from 'react';
import { View } from 'react-native';
import type { NativeStackScreenProps } from '@react-navigation/native-stack';
import { api } from '../api';
import { validateContactValue, type Channel } from '../logic/contact';
import type { RootStackParamList } from '../navigation';
import { Button, Card, Checkbox, Chip, Field, Reveal, Screen, Text, colors, space } from '../ui';

// P08 Contacto con Bienestar (RF07). Only the student starts it; nothing is sent without pressing "Enviar solicitud".
export default function ContactScreen({ route, navigation }: NativeStackScreenProps<RootStackParamList, 'Contact'>) {
  const assessmentId = route.params?.assessmentId;
  const [channel, setChannel] = useState<Channel>('EMAIL');
  const [value, setValue] = useState('');
  const [message, setMessage] = useState('');
  const [share, setShare] = useState(false);
  const [fieldError, setFieldError] = useState('');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const [sent, setSent] = useState(false);

  const submit = async () => {
    const err = validateContactValue(channel, value);
    setFieldError(err ?? '');
    if (err) return;
    setBusy(true);
    setError('');
    try {
      await api.sendWellbeingContact({
        channel,
        contactValue: value.trim(),
        ...(message.trim() ? { message: message.trim() } : {}),
        shareLatestResult: share,
        ...(share && assessmentId ? { assessmentId } : {}),
      });
      setSent(true);
    } catch (e) {
      setError((e as Error).message);
    } finally {
      setBusy(false);
    }
  };

  if (sent) {
    return (
      <Screen>
        <Reveal>
          <Card tone={{ tint: colors.primaryTint }} style={{ marginTop: space.lg }}>
            <Text variant="title" accessibilityRole="header">
              Solicitud enviada
            </Text>
            <Text style={{ marginTop: space.sm }}>
              Recibimos tu solicitud. El equipo de Bienestar se comunicará contigo por {channel === 'EMAIL' ? 'correo' : 'teléfono'}.
              {share ? ' Compartiste tu último resultado.' : ' No compartiste tu resultado.'}
            </Text>
            <Text variant="small" tone="soft" style={{ marginTop: space.sm }}>
              Si necesitas ayuda ahora, puedes llamar a la Línea 113, opción 5, o al SAMU 106.
            </Text>
          </Card>
          <View style={{ marginTop: space.xl }}>
            <Button title="Volver" onPress={() => navigation.goBack()} />
          </View>
        </Reveal>
      </Screen>
    );
  }

  return (
    <Screen>
      <Text variant="title" accessibilityRole="header">
        Contactar a Bienestar
      </Text>
      <Text tone="soft" style={{ marginTop: space.sm, marginBottom: space.lg }}>
        Esta solicitud es voluntaria y la decides tú. No enviamos nada a Bienestar a menos que pulses «Enviar solicitud».
      </Text>
      <Text variant="label" tone="soft" style={{ marginBottom: 6 }}>
        ¿Cómo prefieres que te contacten?
      </Text>
      <View accessibilityRole="radiogroup" style={{ flexDirection: 'row', gap: space.md, marginBottom: space.lg }}>
        <Chip label="Correo" selected={channel === 'EMAIL'} onPress={() => setChannel('EMAIL')} />
        <Chip label="Teléfono" selected={channel === 'PHONE'} onPress={() => setChannel('PHONE')} />
      </View>
      <Field
        label={channel === 'EMAIL' ? 'Correo de contacto' : 'Teléfono de contacto'}
        value={value}
        onChangeText={(v) => {
          setValue(v);
          setFieldError('');
        }}
        keyboardType={channel === 'EMAIL' ? 'email-address' : 'phone-pad'}
      />
      {!!fieldError && (
        <Text variant="small" style={{ color: colors.errorInk, marginTop: -space.md, marginBottom: space.lg }} accessibilityRole="alert">
          {fieldError}
        </Text>
      )}
      <Field label="Mensaje (opcional)" value={message} onChangeText={setMessage} multiline autoCapitalize="sentences" style={{ minHeight: 96, textAlignVertical: 'top', paddingTop: 12 }} />
      <Card style={{ padding: space.lg, marginBottom: space.lg }}>
        <Checkbox testID="share-result" label="Compartir mi último resultado con Bienestar" checked={share} onChange={setShare} />
        <Text variant="small" tone="soft" style={{ marginTop: space.xs }}>
          Está desactivado por defecto. Si no lo marcas, Bienestar no recibe tu puntaje ni tus respuestas.
        </Text>
      </Card>
      {!!error && (
        <View style={{ backgroundColor: colors.errorTint, padding: space.md, borderRadius: 10, marginBottom: space.md }} accessibilityRole="alert">
          <Text variant="small" style={{ color: colors.errorInk }}>
            {error}
          </Text>
        </View>
      )}
      <Button title="Enviar solicitud" onPress={submit} loading={busy} />
    </Screen>
  );
}
