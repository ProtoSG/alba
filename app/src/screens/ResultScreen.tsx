import React from 'react';
import { StyleSheet, View } from 'react-native';
import Svg, { Circle } from 'react-native-svg';
import type { NativeStackScreenProps } from '@react-navigation/native-stack';
import { resourcesToShow } from '../logic/help';
import { estimatePercent } from '../logic/result';
import type { RootStackParamList } from '../navigation';
import { SEVERITY_EXPLAIN, riskBandLabel, severityLabel } from '../phq9';
import { Button, Card, Reveal, Screen, Tag, Text, colors, radius, severity, space } from '../ui';
import { HelpResourceList } from './HelpResourcesScreen';

const NOTICE_FALLBACK = 'Resultado de tamizaje, no diagnóstico. No reemplaza la evaluación de un profesional de salud mental.';

function ScoreRing({ score, color, track }: { score: number; color: string; track: string }) {
  const size = 132;
  const stroke = 12;
  const r = (size - stroke) / 2;
  const c = 2 * Math.PI * r;
  return (
    <View style={{ width: size, height: size, alignItems: 'center', justifyContent: 'center' }}>
      <Svg width={size} height={size} style={StyleSheet.absoluteFill}>
        <Circle cx={size / 2} cy={size / 2} r={r} stroke={track} strokeWidth={stroke} fill="none" />
        <Circle
          cx={size / 2}
          cy={size / 2}
          r={r}
          stroke={color}
          strokeWidth={stroke}
          fill="none"
          strokeLinecap="round"
          strokeDasharray={`${(score / 27) * c} ${c}`}
          transform={`rotate(-90 ${size / 2} ${size / 2})`}
        />
      </Svg>
      <Text variant="display" accessibilityLabel={`${score} de 27`}>
        {score}
      </Text>
      <Text variant="small" tone="faint">
        / 27
      </Text>
    </View>
  );
}

// P06 Resultado. Screening only: the PHQ-9 result stands on its own; the model estimate is a separate, complementary box.
export default function ResultScreen({ route, navigation }: NativeStackScreenProps<RootStackParamList, 'Result'>) {
  const a = route.params.assessment;
  const sev = severity[a.severityLevel];
  const pct = estimatePercent(a.prediction);

  return (
    <Screen>
      <Reveal>
        <Card lifted style={{ marginBottom: space.lg, alignItems: 'center' }}>
          <Text variant="small" tone="faint" style={{ marginBottom: space.md }}>
            Tu puntaje PHQ-9
          </Text>
          <ScoreRing score={a.totalScore} color={sev.solid} track={sev.tint} />
          <View style={{ marginTop: space.lg, alignItems: 'center' }}>
            <Tag label={`Nivel ${severityLabel(a.severityLevel).toLowerCase()}`} tint={sev.tint} ink={sev.ink} />
          </View>
          <Text tone="soft" center style={{ marginTop: space.md }}>
            {SEVERITY_EXPLAIN[a.severityLevel]}
          </Text>
          <Text variant="bodyStrong" center style={{ marginTop: space.md }}>
            Resultado de tamizaje, no diagnóstico
          </Text>
          <Text variant="small" tone="soft" center style={{ marginTop: space.xs }}>
            {a.screeningNotice || NOTICE_FALLBACK}
          </Text>
        </Card>
      </Reveal>

      {a.highRisk && (
        <Reveal index={1}>
          <Card tone={{ tint: colors.careTint, line: colors.careLine }} style={{ marginBottom: space.lg }}>
            <Text variant="heading" style={{ color: colors.careInk, marginBottom: space.md }}>
              Si necesitas hablar con alguien ahora
            </Text>
            <HelpResourceList resources={resourcesToShow(a.helpResources)} />
          </Card>
        </Reveal>
      )}

      <Reveal index={2}>
        <Card tone={{ tint: colors.infoTint }} style={{ marginBottom: space.lg }} >
          <View accessible accessibilityLabel="Estimación complementaria del modelo">
            <Text variant="heading" style={{ color: colors.info }} accessibilityRole="header">
              Estimación complementaria del modelo
            </Text>
          </View>
          {pct !== null ? (
            <>
              <Text style={{ marginTop: space.sm }}>
                Probabilidad estimada de síntomas moderados o más (PHQ-9 ≥ 10), a partir de tu perfil:{' '}
                <Text variant="bodyStrong">{pct} %</Text>
              </Text>
              <View style={s.probTrack} accessibilityRole="progressbar" accessibilityLabel={`Probabilidad estimada ${pct} por ciento`} accessibilityValue={{ min: 0, max: 100, now: pct }}>
                <View style={[s.probFill, { width: `${pct}%` }]} />
              </View>
              <Text variant="small" tone="soft" style={{ marginTop: space.sm }}>
                Es una orientación estadística, no un diagnóstico ni un veredicto sobre ti. Tu puntaje PHQ-9 es lo que cuenta.
              </Text>
            </>
          ) : (
            <>
              <Text variant="bodyStrong" style={{ marginTop: space.sm }}>
                Estimación no disponible
              </Text>
              <Text variant="small" tone="soft" style={{ marginTop: space.xs }}>
                Tu resultado del PHQ-9 sigue siendo válido.
              </Text>
            </>
          )}
        </Card>
      </Reveal>

      <Reveal index={3}>
        <View style={{ gap: space.sm }}>
          <Button title="Contactar a Bienestar" variant="secondary" onPress={() => navigation.navigate('Contact', { assessmentId: a.id })} hint="Tú decides si quieres que Bienestar se comunique contigo" />
          <Button
            title={`Ver contenido para tu nivel (${riskBandLabel(a.riskBand).toLowerCase()})`}
            onPress={() => navigation.navigate('Tabs', { screen: 'Library', params: { risk: a.riskBand } })}
          />
          <Button title="Volver al inicio" variant="ghost" onPress={() => navigation.navigate('Tabs', { screen: 'Home' })} />
        </View>
      </Reveal>
    </Screen>
  );
}

const s = StyleSheet.create({
  probTrack: { height: 10, borderRadius: radius.pill, backgroundColor: '#fff', overflow: 'hidden', marginTop: space.md, borderWidth: 1, borderColor: colors.control },
  probFill: { height: 10, borderRadius: radius.pill, backgroundColor: colors.info },
});
