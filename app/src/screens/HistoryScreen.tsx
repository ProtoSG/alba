import React, { useCallback, useState } from 'react';
import { PixelRatio, View, useWindowDimensions } from 'react-native';
import { useFocusEffect } from '@react-navigation/native';
import Svg, { Circle, Line, Path, Rect, Text as SvgText } from 'react-native-svg';
import type { CompositeScreenProps } from '@react-navigation/native';
import type { BottomTabScreenProps } from '@react-navigation/bottom-tabs';
import type { NativeStackScreenProps } from '@react-navigation/native-stack';
import { api, type Assessment } from '../api';
import { exportReportPdf } from '../exportReport';
import { MAX_SCORE, REFERENCE_NOTE, buildChart } from '../logic/chart';
import { formatDateTime, SCREENING_LEGEND } from '../logic/report';
import type { RootStackParamList, TabParamList } from '../navigation';
import { severityLabel, type Severity } from '../phq9';
import { Button, Card, EmptyState, ErrorState, LoadingState, Reveal, Screen, Tag, Text, colors, fonts, severity, space } from '../ui';

type Props = CompositeScreenProps<BottomTabScreenProps<TabParamList, 'History'>, NativeStackScreenProps<RootStackParamList>>;

// PHQ-9 bands, drawn as soft background stripes behind the line.
const BANDS: { from: number; to: number; level: Severity }[] = [
  { from: 0, to: 5, level: 'MINIMAL' },
  { from: 5, to: 10, level: 'MILD' },
  { from: 10, to: 15, level: 'MODERATE' },
  { from: 15, to: 20, level: 'MODERATELY_SEVERE' },
  { from: 20, to: 27, level: 'SEVERE' },
];

function TrendChart({ items }: { items: Assessment[] }) {
  const { width: winW } = useWindowDimensions();
  const [w, setW] = useState(0);
  // Labels follow the system font scale (no fixed pixel size).
  const fontSize = 12 * Math.max(1, PixelRatio.getFontScale());
  const g = buildChart(items, w || winW, fontSize);
  const summary = `Evolución del puntaje: ${[...items].reverse().slice(-12).map((d) => d.totalScore).join(', ')} (de 27). Líneas de referencia en 10, 15 y 20.`;
  const { left, right } = g.plot;

  return (
    <View onLayout={(e) => setW(e.nativeEvent.layout.width)} accessible accessibilityLabel={summary}>
      {w > 0 && (
        <Svg width={w} height={g.height}>
          {BANDS.map((b) => (
            <Rect key={b.level} x={left} width={right - left} y={g.y(b.to)} height={g.y(b.from) - g.y(b.to)} fill={severity[b.level].tint} opacity={0.7} />
          ))}
          {[0, MAX_SCORE].map((t) => (
            <SvgText key={t} x={left - 6} y={g.y(t) + fontSize / 3} fontSize={fontSize} fill={colors.inkSoft} textAnchor="end" fontFamily={fonts.regular}>
              {t}
            </SvgText>
          ))}
          {g.refs.map((r) => (
            <React.Fragment key={r.value}>
              <Line x1={left} x2={right} y1={r.y} y2={r.y} stroke={colors.inkSoft} strokeWidth={1.5} strokeDasharray="6 4" />
              <SvgText x={right + 6} y={r.y + fontSize / 3} fontSize={fontSize} fill={colors.inkSoft} fontFamily={fonts.bold}>
                {r.label}
              </SvgText>
            </React.Fragment>
          ))}
          {g.points.length > 1 && <Path d={g.path} stroke={colors.primary} strokeWidth={2.5} fill="none" strokeLinejoin="round" strokeLinecap="round" />}
          {g.points.map((p, i) => {
            const sev = items.find((it) => it.id === p.id)?.severityLevel ?? 'MINIMAL';
            return <Circle key={`${p.id}-${i}`} cx={p.x} cy={p.y} r={6} fill="#fff" stroke={severity[sev].solid} strokeWidth={3} />;
          })}
          {g.xLabels.map((l) => (
            <SvgText key={l.x} x={l.x} y={g.height - fontSize * 0.8} fontSize={fontSize} fill={colors.inkSoft} textAnchor="middle" fontFamily={fonts.regular}>
              {l.text}
            </SvgText>
          ))}
          <Line x1={left} x2={right} y1={g.y(0)} y2={g.y(0)} stroke={colors.inkSoft} />
        </Svg>
      )}
    </View>
  );
}

// P09 Seguimiento.
export default function HistoryScreen({ navigation }: Props) {
  const [items, setItems] = useState<Assessment[] | null>(null);
  const [error, setError] = useState('');
  const [exporting, setExporting] = useState(false);
  const [exportError, setExportError] = useState('');

  const load = useCallback(() => {
    setError('');
    api.history().then(setItems).catch((e: Error) => setError(e.message));
  }, []);
  useFocusEffect(load);

  const exportPdf = async () => {
    if (!items) return;
    setExporting(true);
    setExportError('');
    try {
      await exportReportPdf(items);
    } catch {
      setExportError('No pudimos generar el informe. Inténtalo de nuevo.');
    } finally {
      setExporting(false);
    }
  };

  if (error) return <Screen><ErrorState message={error} onRetry={load} /></Screen>;
  if (!items) return <Screen><LoadingState label="Cargando tu seguimiento…" /></Screen>;
  if (items.length === 0) {
    return (
      <Screen>
        <EmptyState title="Aún no tienes evaluaciones" body="Cuando completes tu primera evaluación, aquí verás cómo evoluciona tu bienestar." action={{ title: 'Comenzar evaluación', onPress: () => navigation.navigate('Form') }} />
      </Screen>
    );
  }

  return (
    <Screen>
      <Reveal>
        <Text variant="title">Tu evolución</Text>
        <Text variant="small" tone="soft" style={{ marginTop: space.xs }}>
          {SCREENING_LEGEND}
        </Text>
      </Reveal>
      <Reveal index={1} style={{ marginTop: space.lg, marginBottom: space.xl }}>
        <Card lifted style={{ padding: space.lg }}>
          {items.length >= 2 ? (
            <>
              <TrendChart items={items} />
              <Text variant="small" tone="soft" style={{ marginTop: space.sm }}>
                Escala de 0 a 27. La más reciente está a la derecha. {REFERENCE_NOTE}
              </Text>
            </>
          ) : (
            <Text tone="soft">Necesitas dos o más evaluaciones para ver tu evolución.</Text>
          )}
        </Card>
      </Reveal>
      <View style={{ marginBottom: space.xl }}>
        <Button title="Exportar PDF" variant="secondary" onPress={exportPdf} loading={exporting} hint="Genera un informe con tu historial y el gráfico" />
        {!!exportError && (
          <Text variant="small" style={{ color: colors.errorInk, marginTop: space.sm }} accessibilityRole="alert">
            {exportError}
          </Text>
        )}
      </View>
      {items.map((a, i) => {
        const sev = severity[a.severityLevel];
        return (
          <Reveal key={a.id} index={i + 2} style={{ marginBottom: space.md }}>
            <Card style={{ padding: space.lg }}>
              <Text variant="small" tone="faint">
                {formatDateTime(a.createdAt)}
              </Text>
              <View style={{ flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between', flexWrap: 'wrap', gap: space.sm, marginTop: space.sm }}>
                <Text variant="heading">{a.totalScore} / 27</Text>
                <Tag label={severityLabel(a.severityLevel)} tint={sev.tint} ink={sev.ink} />
              </View>
            </Card>
          </Reveal>
        );
      })}
    </Screen>
  );
}
