import React from 'react';
import { Linking, View } from 'react-native';
import type { NativeStackScreenProps } from '@react-navigation/native-stack';
import type { HelpResource } from '../api';
import { resourcesToShow, telUrl } from '../logic/help';
import type { RootStackParamList } from '../navigation';
import { Button, Card, Reveal, Screen, Text, colors, space } from '../ui';

export function HelpResourceList({ resources }: { resources: HelpResource[] }) {
  return (
    <View style={{ gap: space.md }}>
      {resources.map((r) => (
        <Card key={r.name} tone={{ tint: colors.surface, line: colors.careLine }} style={{ padding: space.lg }}>
          <Text variant="heading" style={{ color: colors.careInk }}>
            {r.name}
          </Text>
          {!!r.detail && (
            <Text variant="small" tone="soft" style={{ marginTop: space.xs, marginBottom: space.md }}>
              {r.detail}
            </Text>
          )}
          <Button title={`Llamar al ${r.phone}`} variant="care" onPress={() => Linking.openURL(telUrl(r.phone)).catch(() => {})} hint={`Llama a ${r.name}`} />
        </Card>
      ))}
    </View>
  );
}

// P07 Recursos de ayuda: shown FIRST whenever the server flags high risk (score >= 15 or item 9 > 0).
export default function HelpResourcesScreen({ route, navigation }: NativeStackScreenProps<RootStackParamList, 'Resources'>) {
  const a = route.params.assessment;
  return (
    <Screen>
      <Reveal>
        <Text variant="title" style={{ color: colors.careInk }} accessibilityRole="header">
          {a.item9Positive ? 'Gracias por contarlo. Mereces apoyo.' : 'No tienes que pasar por esto solo(a)'}
        </Text>
        <Text style={{ marginTop: space.sm, marginBottom: space.lg }} tone="soft">
          {a.item9Positive
            ? 'En una de tus respuestas mencionaste pensamientos de hacerte daño o de que estarías mejor muerto(a). Hablar con alguien hoy puede ayudarte. Estas líneas son gratuitas y confidenciales.'
            : 'Tus respuestas muestran un malestar que merece atención. Hablar con un profesional puede ayudarte a sentirte mejor. Estas líneas son gratuitas y confidenciales.'}
        </Text>
      </Reveal>
      <Reveal index={1}>
        <HelpResourceList resources={resourcesToShow(a.helpResources)} />
      </Reveal>
      <Reveal index={2} style={{ marginTop: space.xl, gap: space.sm }}>
        <Button title="Contactar a Bienestar" variant="secondary" onPress={() => navigation.navigate('Contact', { assessmentId: a.id })} hint="Tú decides si quieres que Bienestar se comunique contigo" />
        <Button title="Ver mi resultado" onPress={() => navigation.replace('Result', { assessment: a })} />
      </Reveal>
    </Screen>
  );
}
