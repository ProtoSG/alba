import React from 'react';
import { StyleSheet, View } from 'react-native';
import { Pressable } from './Pressable';
import { Text } from './Text';
import { haptic } from './motion';
import { colors, radius, space } from './tokens';

// Labelled checkbox with a 44pt minimum touch target and a >= 3:1 border.
export function Checkbox({ label, checked, onChange, testID }: { label: string; checked: boolean; onChange: (v: boolean) => void; testID?: string }) {
  return (
    <Pressable
      testID={testID}
      accessibilityRole="checkbox"
      accessibilityLabel={label}
      accessibilityState={{ checked }}
      aria-checked={checked}
      onPress={() => {
        haptic.select();
        onChange(!checked);
      }}
      scaleTo={0.99}
      style={s.row}
    >
      <View style={[s.box, checked && { backgroundColor: colors.primary, borderColor: colors.primary }]}>{checked && <Text style={s.tick}>✓</Text>}</View>
      <Text style={{ flex: 1, marginLeft: space.md }}>{label}</Text>
    </Pressable>
  );
}

const s = StyleSheet.create({
  row: { flexDirection: 'row', alignItems: 'center', minHeight: 48, paddingVertical: space.xs },
  box: { width: 28, height: 28, borderRadius: radius.sm / 2, borderWidth: 2, borderColor: colors.control, backgroundColor: colors.surface, alignItems: 'center', justifyContent: 'center' },
  tick: { color: colors.onPrimary, fontSize: 18, lineHeight: 22, fontWeight: '700' },
});
