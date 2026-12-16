import React from 'react';
import { StyleSheet, View } from 'react-native';
import { Pressable } from './Pressable';
import { Text } from './Text';
import { haptic } from './motion';
import { colors, radius, space } from './tokens';

// Full-width single-choice row (used by the questionnaire and the profile form).
export function Choice({ label, selected, onPress, testID }: { label: string; selected: boolean; onPress: () => void; testID?: string }) {
  return (
    <Pressable
      testID={testID}
      accessibilityRole="radio"
      accessibilityLabel={label}
      accessibilityState={{ selected, checked: selected }}
      aria-checked={selected}
      onPress={() => {
        haptic.select();
        onPress();
      }}
      scaleTo={0.98}
      style={[s.answer, selected ? { backgroundColor: colors.primaryTint, borderColor: colors.primary } : { backgroundColor: colors.surface, borderColor: colors.control }]}
    >
      <View style={[s.radio, selected && { borderColor: colors.primary, backgroundColor: colors.primary }]}>{selected && <View style={s.radioDot} />}</View>
      <Text variant="bodyStrong" style={{ flex: 1, marginLeft: space.md }}>
        {label}
      </Text>
    </Pressable>
  );
}

const s = StyleSheet.create({
  answer: { flexDirection: 'row', alignItems: 'center', minHeight: 56, paddingHorizontal: space.lg, paddingVertical: space.md, borderRadius: radius.md, borderWidth: 1.5 },
  radio: { width: 24, height: 24, borderRadius: 12, borderWidth: 2, borderColor: colors.control, alignItems: 'center', justifyContent: 'center' },
  radioDot: { width: 8, height: 8, borderRadius: 4, backgroundColor: '#fff' },
});
