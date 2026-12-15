import React, { useCallback, useEffect, useState } from 'react';
import type { NativeStackScreenProps } from '@react-navigation/native-stack';
import { api, type ContentDetail } from '../api';
import type { RootStackParamList } from '../navigation';
import { Card, ErrorState, LoadingState, Screen, Text, colors, space } from '../ui';

// P11 Detalle del contenido. Every piece shows its disclaimer.
export default function ContentDetailScreen({ route }: NativeStackScreenProps<RootStackParamList, 'ContentDetail'>) {
  const [item, setItem] = useState<ContentDetail | null>(null);
  const [error, setError] = useState('');
  const load = useCallback(() => {
    setError('');
    api.contentDetail(route.params.id).then(setItem).catch((e: Error) => setError(e.message));
  }, [route.params.id]);
  useEffect(load, [load]);

  if (error) return <Screen><ErrorState message={error} onRetry={load} /></Screen>;
  if (!item) return <Screen><LoadingState /></Screen>;
  return (
    <Screen>
      <Text variant="title" accessibilityRole="header">
        {item.title}
      </Text>
      <Text tone="soft" style={{ marginTop: space.sm }}>
        {item.summary}
      </Text>
      <Card style={{ marginTop: space.lg }}>
        <Text>{item.body}</Text>
      </Card>
      <Card tone={{ tint: colors.infoTint }} style={{ marginTop: space.lg, padding: space.lg }}>
        <Text variant="small">{item.disclaimer}</Text>
      </Card>
    </Screen>
  );
}
