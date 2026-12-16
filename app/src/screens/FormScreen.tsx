import React, { useState } from 'react';
import { View } from 'react-native';
import type { NativeStackScreenProps } from '@react-navigation/native-stack';
import { api } from '../api';
import type { RootStackParamList } from '../navigation';
import { syncReminders } from '../notifications';
import { INSTRUCTION, ITEMS, OPTIONS } from '../phq9';
import { Button, Card, Choice, ProgressBar, Reveal, Screen, Text, colors, haptic, radius, space } from '../ui';

type Props = NativeStackScreenProps<RootStackParamList, 'Form'>;

const TOTAL = ITEMS.length; // exactly 9 PHQ-9 steps, one question per screen

// P05 Cuestionario PHQ-9.
export default function FormScreen({ navigation }: Props) {
  const [step, setStep] = useState(0);
  const [answers, setAnswers] = useState<(number | null)[]>(Array(TOTAL).fill(null));
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const last = step === TOTAL - 1;
  const complete = answers.every((a) => a !== null);

  const submit = async () => {
    if (!complete) return;
    setError('');
    setBusy(true);
    try {
      const result = await api.createAssessment(answers as number[]);
      haptic.success();
      void syncReminders(); // restart the countdown after each assessment
      // High risk (score >= 15 or item 9 > 0, decided by the server): help resources come first.
      navigation.replace(result.highRisk ? 'Resources' : 'Result', { assessment: result });
    } catch (e) {
      setError((e as Error).message);
    } finally {
      setBusy(false);
    }
  };

  return (
    <Screen>
      <ProgressBar value={(step + 1) / TOTAL} label={`Pregunta ${step + 1} de ${TOTAL}`} />
      <Text variant="small" tone="faint" style={{ marginTop: space.sm, marginBottom: space.xl }}>
        Pregunta {step + 1} de {TOTAL}
      </Text>

      <Reveal key={step} from="right">
        <Text variant="small" tone="soft">
          {INSTRUCTION}
        </Text>
        <Text variant="title" style={{ marginTop: space.md, marginBottom: space.xl }} accessibilityRole="header">
          {ITEMS[step]}
        </Text>
        {step === 8 && (
          <Card tone={{ tint: colors.careTint }} style={{ marginBottom: space.lg, padding: space.lg }}>
            <Text variant="small" style={{ color: colors.careInk }}>
              Esta pregunta es importante. Responde con sinceridad: aquí no te juzgamos.
            </Text>
          </Card>
        )}
        <View accessibilityRole="radiogroup" style={{ gap: space.md }}>
          {OPTIONS.map((o) => (
            <Choice key={o.value} label={o.label} selected={answers[step] === o.value} onPress={() => setAnswers(answers.map((a, i) => (i === step ? o.value : a)))} />
          ))}
        </View>
      </Reveal>

      {!!error && (
        <View style={{ backgroundColor: colors.errorTint, padding: space.md, borderRadius: radius.sm, marginTop: space.lg }} accessibilityRole="alert">
          <Text variant="small" style={{ color: colors.errorInk }}>
            No pudimos enviar tus respuestas: {error}. Puedes intentarlo de nuevo.
          </Text>
        </View>
      )}

      <View style={{ marginTop: space.xl, gap: space.sm }}>
        {last ? (
          <Button title="Ver mi resultado" onPress={submit} loading={busy} disabled={!complete} />
        ) : (
          <Button title="Siguiente" onPress={() => setStep(step + 1)} disabled={answers[step] === null} />
        )}
        {step > 0 && <Button title="Anterior" variant="ghost" onPress={() => setStep(step - 1)} disabled={busy} />}
      </View>
    </Screen>
  );
}
