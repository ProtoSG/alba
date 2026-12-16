import React, { useCallback, useEffect, useState } from 'react';
import { View } from 'react-native';
import type { CompositeScreenProps } from '@react-navigation/native';
import type { BottomTabScreenProps } from '@react-navigation/bottom-tabs';
import type { NativeStackScreenProps } from '@react-navigation/native-stack';
import { api, type ContentSummary, type RiskBand } from '../api';
import type { RootStackParamList, TabParamList } from '../navigation';
import { RISK_BAND_LABEL } from '../phq9';
import { Card, Chip, EmptyState, ErrorState, LoadingState, Pressable, Reveal, Screen, Text, colors, space } from '../ui';

type Props = CompositeScreenProps<BottomTabScreenProps<TabParamList, 'Library'>, NativeStackScreenProps<RootStackParamList>>;
type Filter = RiskBand | 'all';
const FILTERS: { value: Filter; label: string }[] = [
  { value: 'all', label: 'Todos' },
  { value: 'low', label: RISK_BAND_LABEL.low },
  { value: 'moderate', label: RISK_BAND_LABEL.moderate },
  { value: 'high', label: RISK_BAND_LABEL.high },
];

// P10 Biblioteca de contenido psicoeducativo.
export default function LibraryScreen({ route, navigation }: Props) {
  const [filter, setFilter] = useState<Filter>(route.params?.risk ?? 'all');
  const [items, setItems] = useState<ContentSummary[] | null>(null);
  const [error, setError] = useState('');

  // Arriving from Resultado with a risk band selects that filter.
  useEffect(() => {
    if (route.params?.risk) setFilter(route.params.risk);
  }, [route.params?.risk]);

  const load = useCallback(() => {
    setError('');
    setItems(null);
    api.contentList(filter === 'all' ? undefined : filter).then(setItems).catch((e: Error) => setError(e.message));
  }, [filter]);
  useEffect(load, [load]);

  return (
    <Screen>
      <Text variant="title">Para cuidar de ti</Text>
      <Text tone="soft" style={{ marginTop: space.xs, marginBottom: space.lg }}>
        Ideas sencillas que puedes aplicar a tu ritmo. No reemplazan la atención de un profesional.
      </Text>
      <View accessibilityRole="radiogroup" style={{ flexDirection: 'row', flexWrap: 'wrap', gap: space.sm, marginBottom: space.xl }}>
        {FILTERS.map((f) => (
          <Chip key={f.value} label={f.label} selected={filter === f.value} onPress={() => setFilter(f.value)} style={{ minWidth: 72 }} />
        ))}
      </View>
      {error ? (
        <ErrorState message={error} onRetry={load} />
      ) : !items ? (
        <LoadingState label="Cargando contenido…" />
      ) : items.length === 0 ? (
        <EmptyState title="Aún no hay contenido" body="No encontramos piezas para este filtro. Prueba con otro." />
      ) : (
        items.map((c, i) => (
          <Reveal key={c.id} index={i} style={{ marginBottom: space.md }}>
            <Pressable accessibilityRole="button" accessibilityLabel={c.title} onPress={() => navigation.navigate('ContentDetail', { id: c.id })}>
              <Card>
                <View style={{ width: 28, height: 4, borderRadius: 2, backgroundColor: colors.hill2, marginBottom: space.md }} />
                <Text variant="heading">{c.title}</Text>
                <Text tone="soft" style={{ marginTop: space.sm }}>
                  {c.summary}
                </Text>
                <Text variant="small" tone="faint" style={{ marginTop: space.sm }}>
                  {c.disclaimer}
                </Text>
              </Card>
            </Pressable>
          </Reveal>
        ))
      )}
    </Screen>
  );
}
