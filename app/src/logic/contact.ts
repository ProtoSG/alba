// Wellbeing contact form (P08): validation only. Nothing is sent unless the student submits.
export type Channel = 'EMAIL' | 'PHONE';

export function validateContactValue(channel: Channel, value: string): string | null {
  const v = value.trim();
  if (!v) return channel === 'EMAIL' ? 'Ingresa un correo de contacto.' : 'Ingresa un número de teléfono.';
  if (channel === 'EMAIL') return /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(v) ? null : 'Ingresa un correo válido.';
  const digits = v.replace(/[\s()+-]/g, '');
  return /^\d{7,15}$/.test(digits) ? null : 'Ingresa un teléfono válido (7 a 15 dígitos).';
}
