// Official Spanish PHQ-9 items (see documentos/phq-9-cuestionario-oficial.typ).
export const INSTRUCTION =
  'Durante las últimas 2 semanas, ¿qué tan seguido ha tenido molestias debido a los siguientes problemas?';

export const OPTIONS = [
  { value: 0, label: 'Ningún día' },
  { value: 1, label: 'Varios días' },
  { value: 2, label: 'Más de la mitad de los días' },
  { value: 3, label: 'Casi todos los días' },
];

export const ITEMS = [
  'Poco interés o placer en hacer cosas.',
  'Se ha sentido decaído(a), deprimido(a) o sin esperanzas.',
  'Ha tenido dificultad para quedarse o permanecer dormido(a), o ha dormido demasiado.',
  'Se ha sentido cansado(a) o con poca energía.',
  'Sin apetito o ha comido en exceso.',
  'Se ha sentido mal con usted mismo(a) — o que es un fracaso o que ha quedado mal con usted mismo(a) o con su familia.',
  'Ha tenido dificultad para concentrarse en ciertas actividades, tales como leer el periódico o ver la televisión.',
  '¿Se ha movido o hablado tan lento que otras personas podrían haberlo notado? O lo contrario — muy inquieto(a) o agitado(a) que ha estado moviéndose mucho más de lo normal.',
  'Pensamientos de que estaría mejor muerto(a) o de lastimarse de alguna manera.',
];

export type Severity = 'MINIMAL' | 'MILD' | 'MODERATE' | 'MODERATELY_SEVERE' | 'SEVERE';

export const SEVERITY_LABEL: Record<Severity, string> = {
  MINIMAL: 'Mínima',
  MILD: 'Leve',
  MODERATE: 'Moderada',
  MODERATELY_SEVERE: 'Moderadamente severa',
  SEVERE: 'Severa',
};

export const RISK_BAND_LABEL: Record<string, string> = {
  low: 'Bajo',
  moderate: 'Moderado',
  high: 'Alto',
};

// Neutral description of the score range. Screening only: never worded as a diagnosis.
export const SEVERITY_EXPLAIN: Record<Severity, string> = {
  MINIMAL: 'Tu puntaje está en el rango más bajo del cuestionario (0 a 4).',
  MILD: 'Tu puntaje está en el rango 5 a 9 del cuestionario.',
  MODERATE: 'Tu puntaje está en el rango 10 a 14 del cuestionario.',
  MODERATELY_SEVERE: 'Tu puntaje está en el rango 15 a 19 del cuestionario.',
  SEVERE: 'Tu puntaje está en el rango 20 a 27 del cuestionario.',
};

export const riskBandLabel = (band: string | null | undefined): string => (band ? RISK_BAND_LABEL[band] ?? band : '');
export const severityLabel = (level: string): string => SEVERITY_LABEL[level as Severity] ?? level;
