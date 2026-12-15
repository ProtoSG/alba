import React, { useState } from 'react';
import { View } from 'react-native';
import { api } from '../api';
import { useGate } from '../gate';
import {
  MSPSS_HIGH,
  MSPSS_ITEMS,
  MSPSS_LOW,
  PSS4_INTRO,
  PSS4_ITEMS,
  PSS4_OPTIONS,
  emptyProfileForm,
  formFromProfile,
  toPayload,
  validateStep1,
  validateStep2,
  type FormErrors,
  type LivesWith,
  type ProfileForm,
  type Sex,
} from '../logic/profileForm';
import { Button, Card, Chip, Choice, Field, ProgressBar, Reveal, Screen, Text, colors, space } from '../ui';

function Group({ label, error, children }: { label: string; error?: string; children: React.ReactNode }) {
  return (
    <View style={{ marginBottom: space.xl }}>
      <Text variant="bodyStrong" style={{ marginBottom: space.sm }} accessibilityRole="header">
        {label}
      </Text>
      <View accessibilityRole="radiogroup" style={{ gap: space.sm }}>
        {children}
      </View>
      {!!error && (
        <Text variant="small" style={{ color: colors.errorInk, marginTop: space.xs }} accessibilityRole="alert">
          {error}
        </Text>
      )}
    </View>
  );
}

const YES_NO = [
  { value: true, label: 'Sí' },
  { value: false, label: 'No' },
];

function YesNo({ label, value, onChange, error }: { label: string; value: boolean | null; onChange: (v: boolean) => void; error?: string }) {
  return (
    <Group label={label} error={error}>
      <View style={{ flexDirection: 'row', gap: space.md }}>
        {YES_NO.map((o) => (
          <Chip key={o.label} label={o.label} selected={value === o.value} onPress={() => onChange(o.value)} />
        ))}
      </View>
    </Group>
  );
}

function NumberScale({ label, from, to, value, onChange, error, lowLabel, highLabel }: { label: string; from: number; to: number; value: number | null; onChange: (v: number) => void; error?: string; lowLabel?: string; highLabel?: string }) {
  const values = Array.from({ length: to - from + 1 }, (_, i) => from + i);
  return (
    <Group label={label} error={error}>
      <View style={{ flexDirection: 'row', flexWrap: 'wrap', gap: space.sm }}>
        {values.map((v) => (
          <Chip key={v} label={String(v)} selected={value === v} onPress={() => onChange(v)} style={{ minWidth: 48 }} />
        ))}
      </View>
      {(lowLabel || highLabel) && (
        <Text variant="small" tone="soft">
          {lowLabel}
          {lowLabel && highLabel ? ' · ' : ''}
          {highLabel}
        </Text>
      )}
    </Group>
  );
}

const SEX: { value: Sex; label: string }[] = [
  { value: 'FEMALE', label: 'Femenino' },
  { value: 'MALE', label: 'Masculino' },
  { value: 'PREFER_NOT_TO_SAY', label: 'Prefiero no decirlo' },
];
const LIVES: { value: LivesWith; label: string }[] = [
  { value: 'ALONE', label: 'Solo/a' },
  { value: 'FAMILY', label: 'Con familia' },
  { value: 'OTHERS', label: 'Con otras personas' },
];

const SLEEP_QUALITY = [
  { value: 1, label: '1 · Muy mala' },
  { value: 2, label: '2 · Mala' },
  { value: 3, label: '3 · Buena' },
  { value: 4, label: '4 · Muy buena' },
];

// P03 Perfil, in two screens. Used for first run (gate) and for editing from Ajustes.
export default function ProfileScreen({ navigation }: { navigation?: { goBack: () => void; canGoBack: () => boolean } }) {
  const { profile, refresh } = useGate();
  const editing = !!profile;
  const [form, setForm] = useState<ProfileForm>(() => (profile ? formFromProfile(profile) : emptyProfileForm()));
  const [step, setStep] = useState<1 | 2>(1);
  const [errors, setErrors] = useState<FormErrors>({});
  const [apiError, setApiError] = useState('');
  const [busy, setBusy] = useState(false);
  const set = <K extends keyof ProfileForm>(k: K, v: ProfileForm[K]) => {
    setForm((f) => ({ ...f, [k]: v }));
    setErrors((e) => ({ ...e, [k]: undefined }));
  };
  const setItem = (k: 'pss4' | 'mspss', i: number, v: number) => set(k, form[k].map((x, j) => (j === i ? v : x)));

  const next = () => {
    const e = validateStep1(form);
    setErrors(e);
    if (Object.keys(e).length === 0) setStep(2);
  };

  const save = async () => {
    const e = validateStep2(form);
    setErrors(e);
    const payload = toPayload(form);
    if (!payload) return;
    setBusy(true);
    setApiError('');
    try {
      await api.saveProfile(payload);
      await refresh();
      if (editing && navigation?.canGoBack()) navigation.goBack();
    } catch (err) {
      setApiError((err as Error).message);
    } finally {
      setBusy(false);
    }
  };

  return (
    <Screen top={!editing}>
      <ProgressBar value={step / 2} label={`Pantalla ${step} de 2`} />
      <Text variant="small" tone="faint" style={{ marginTop: space.sm }}>
        Pantalla {step} de 2
      </Text>
      <Text variant="title" style={{ marginTop: space.md }} accessibilityRole="header">
        {step === 1 ? 'Cuéntanos un poco de ti' : 'Tu bienestar en el último tiempo'}
      </Text>
      <Text tone="soft" style={{ marginTop: space.sm }}>
        No te pedimos tu nombre ni tu DNI.
      </Text>
      {editing && step === 1 && (
        <Text variant="small" tone="soft" style={{ marginTop: space.xs }}>
          Por privacidad no guardamos tus respuestas a las escalas de la segunda pantalla; vuelve a responderlas para actualizar tu perfil.
        </Text>
      )}
      <View style={{ height: space.xl }} />

      {step === 1 ? (
        <Reveal key="s1" from="right">
          <Group label="Sexo" error={errors.sex}>
            {SEX.map((o) => (
              <Choice key={o.value} label={o.label} selected={form.sex === o.value} onPress={() => set('sex', o.value)} />
            ))}
          </Group>
          <Field label="Edad (18 años o más)" value={form.age} onChangeText={(v) => set('age', v)} keyboardType="number-pad" />
          {!!errors.age && <ErrorText text={errors.age} />}
          <Field label="Ciclo actual (1 a 10)" value={form.semester} onChangeText={(v) => set('semester', v)} keyboardType="number-pad" />
          {!!errors.semester && <ErrorText text={errors.semester} />}
          <Group label="Área de la carrera" error={errors.healthSciences}>
            <Choice label="Ciencias de la salud" selected={form.healthSciences === true} onPress={() => set('healthSciences', true)} />
            <Choice label="Otras" selected={form.healthSciences === false} onPress={() => set('healthSciences', false)} />
          </Group>
          <Group label="¿Con quién vives?" error={errors.livesWith}>
            {LIVES.map((o) => (
              <Choice key={o.value} label={o.label} selected={form.livesWith === o.value} onPress={() => set('livesWith', o.value)} />
            ))}
          </Group>
          <YesNo label="¿Trabajas?" value={form.works} onChange={(v) => set('works', v)} error={errors.works} />
          <Button title="Siguiente" onPress={next} />
        </Reveal>
      ) : (
        <Reveal key="s2" from="right">
          <YesNo label="¿Los ingresos de tu familia se redujeron en los últimos 6 meses?" value={form.incomeReduction} onChange={(v) => set('incomeReduction', v)} error={errors.incomeReduction} />
          <NumberScale label="Nivel socioeconómico percibido" from={1} to={5} value={form.perceivedSes} onChange={(v) => set('perceivedSes', v)} error={errors.perceivedSes} lowLabel="1 = Muy bajo" highLabel="5 = Muy alto" />

          <Card style={{ padding: space.lg, marginBottom: space.xl }}>
            <Text variant="heading">{PSS4_INTRO}</Text>
            {PSS4_ITEMS.map((q, i) => (
              <View key={q} style={{ marginTop: space.lg }}>
                <Text variant="bodyStrong" style={{ marginBottom: space.sm }}>
                  {q}
                </Text>
                <View accessibilityRole="radiogroup" style={{ gap: space.sm }}>
                  {PSS4_OPTIONS.map((o) => (
                    <Choice key={o.value} label={o.label} selected={form.pss4[i] === o.value} onPress={() => setItem('pss4', i, o.value)} />
                  ))}
                </View>
              </View>
            ))}
            {!!errors.pss4 && <ErrorText text={errors.pss4} />}
          </Card>

          <Field label="Horas de sueño por noche (0 a 16)" value={form.sleepHours} onChangeText={(v) => set('sleepHours', v)} keyboardType="decimal-pad" />
          {!!errors.sleepHours && <ErrorText text={errors.sleepHours} />}
          <Group label="Calidad del sueño" error={errors.sleepQuality}>
            {SLEEP_QUALITY.map((o) => (
              <Choice key={o.value} label={o.label} selected={form.sleepQuality === o.value} onPress={() => set('sleepQuality', o.value)} />
            ))}
          </Group>

          <Card style={{ padding: space.lg, marginBottom: space.xl }}>
            <Text variant="heading">Apoyo social</Text>
            <Text variant="small" tone="soft" style={{ marginTop: space.xs }}>
              Indica qué tan de acuerdo estás con cada afirmación.
            </Text>
            {MSPSS_ITEMS.map((q, i) => (
              <View key={q} style={{ marginTop: space.lg }}>
                <NumberScale label={q} from={1} to={7} value={form.mspss[i]} onChange={(v) => setItem('mspss', i, v)} lowLabel={MSPSS_LOW} highLabel={MSPSS_HIGH} />
              </View>
            ))}
            {!!errors.mspss && <ErrorText text={errors.mspss} />}
          </Card>

          {!!apiError && (
            <View style={{ backgroundColor: colors.errorTint, padding: space.md, borderRadius: 10, marginBottom: space.md }} accessibilityRole="alert">
              <Text variant="small" style={{ color: colors.errorInk }}>
                {apiError}
              </Text>
            </View>
          )}
          <View style={{ gap: space.sm }}>
            <Button title={editing ? 'Guardar cambios' : 'Guardar y continuar'} onPress={save} loading={busy} />
            <Button title="Anterior" variant="ghost" onPress={() => setStep(1)} disabled={busy} />
          </View>
        </Reveal>
      )}
    </Screen>
  );
}

function ErrorText({ text }: { text: string }) {
  return (
    <Text variant="small" style={{ color: colors.errorInk, marginTop: -space.md, marginBottom: space.lg }} accessibilityRole="alert">
      {text}
    </Text>
  );
}
