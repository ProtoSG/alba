// Profile form (P03): state, validation and the C2 payload. Scores are computed by the server.
export type Sex = 'FEMALE' | 'MALE' | 'PREFER_NOT_TO_SAY';
export type LivesWith = 'ALONE' | 'FAMILY' | 'OTHERS';

export type ProfileForm = {
  sex: Sex | null;
  age: string;
  semester: string;
  healthSciences: boolean | null;
  livesWith: LivesWith | null;
  works: boolean | null;
  incomeReduction: boolean | null;
  perceivedSes: number | null;
  pss4: (number | null)[];
  sleepHours: string;
  sleepQuality: number | null;
  mspss: (number | null)[];
};

export type ProfilePayload = {
  sex: Sex;
  age: number;
  semester: number;
  healthSciences: boolean;
  livesWith: LivesWith;
  works: boolean;
  incomeReduction: boolean;
  perceivedSes: number;
  pss4Items: number[];
  sleepHours: number;
  sleepQuality: number;
  mspssItems: number[];
};

export const emptyProfileForm = (): ProfileForm => ({
  sex: null,
  age: '',
  semester: '',
  healthSciences: null,
  livesWith: null,
  works: null,
  incomeReduction: null,
  perceivedSes: null,
  pss4: [null, null, null, null],
  sleepHours: '',
  sleepQuality: null,
  mspss: [null, null, null],
});

export type FormErrors = Partial<Record<keyof ProfileForm, string>>;

const parseNumber = (text: string): number => (text.trim() === '' ? NaN : Number(text.trim().replace(',', '.')));
const isInt = (n: number) => Number.isInteger(n);

export function validateStep1(f: ProfileForm): FormErrors {
  const e: FormErrors = {};
  if (!f.sex) e.sex = 'Elige una opción.';
  const age = parseNumber(f.age);
  if (!isInt(age) || age < 18 || age > 80) e.age = 'Ingresa una edad entre 18 y 80 años.';
  const sem = parseNumber(f.semester);
  if (!isInt(sem) || sem < 1 || sem > 10) e.semester = 'Ingresa un ciclo entre 1 y 10.';
  if (f.healthSciences === null) e.healthSciences = 'Elige una opción.';
  if (!f.livesWith) e.livesWith = 'Elige una opción.';
  if (f.works === null) e.works = 'Elige una opción.';
  return e;
}

export function validateStep2(f: ProfileForm): FormErrors {
  const e: FormErrors = {};
  if (f.incomeReduction === null) e.incomeReduction = 'Elige una opción.';
  if (f.perceivedSes === null) e.perceivedSes = 'Elige un nivel del 1 al 5.';
  if (f.pss4.some((v) => v === null)) e.pss4 = 'Responde las 4 preguntas.';
  const sleep = parseNumber(f.sleepHours);
  if (Number.isNaN(sleep) || sleep < 0 || sleep > 16) e.sleepHours = 'Ingresa entre 0 y 16 horas.';
  if (f.sleepQuality === null) e.sleepQuality = 'Elige una opción.';
  if (f.mspss.some((v) => v === null)) e.mspss = 'Responde las 3 afirmaciones.';
  return e;
}

export const isFormValid = (f: ProfileForm): boolean => Object.keys(validateStep1(f)).length === 0 && Object.keys(validateStep2(f)).length === 0;

/** Returns the C2 body for PUT /api/profile, or null when the form is incomplete or out of range. */
export function toPayload(f: ProfileForm): ProfilePayload | null {
  if (!isFormValid(f)) return null;
  return {
    sex: f.sex!,
    age: parseNumber(f.age),
    semester: parseNumber(f.semester),
    healthSciences: f.healthSciences!,
    livesWith: f.livesWith!,
    works: f.works!,
    incomeReduction: f.incomeReduction!,
    perceivedSes: f.perceivedSes!,
    pss4Items: f.pss4 as number[],
    sleepHours: parseNumber(f.sleepHours),
    sleepQuality: f.sleepQuality!,
    mspssItems: f.mspss as number[],
  };
}

type StoredProfile = {
  sex: Sex;
  age: number;
  semester: number;
  healthSciences: boolean;
  livesWith: LivesWith;
  works: boolean;
  incomeReduction: boolean;
  perceivedSes: number;
  sleepHours: number;
  sleepQuality: number;
};

/** Prefills the 10 plain fields; the raw scale items are never returned by the server and must be answered again. */
export function formFromProfile(p: StoredProfile): ProfileForm {
  return {
    ...emptyProfileForm(),
    sex: p.sex,
    age: String(p.age),
    semester: String(p.semester),
    healthSciences: p.healthSciences,
    livesWith: p.livesWith,
    works: p.works,
    incomeReduction: p.incomeReduction,
    perceivedSes: p.perceivedSes,
    sleepHours: String(p.sleepHours),
    sleepQuality: p.sleepQuality,
  };
}

// PSS-4 (Cohen), Spanish. In the last month... Items 2 and 3 are positively worded (the server reverses them).
export const PSS4_INTRO = 'En el último mes, ¿con qué frecuencia…';
export const PSS4_ITEMS = [
  '…has sentido que no podías controlar las cosas importantes de tu vida?',
  '…te has sentido seguro(a) de tu capacidad para manejar tus problemas personales?',
  '…has sentido que las cosas te iban bien?',
  '…has sentido que las dificultades se acumulaban tanto que no podías superarlas?',
];
export const PSS4_OPTIONS = [
  { value: 0, label: 'Nunca' },
  { value: 1, label: 'Casi nunca' },
  { value: 2, label: 'De vez en cuando' },
  { value: 3, label: 'A menudo' },
  { value: 4, label: 'Muy a menudo' },
];

// MSPSS short form: one item each for family, friends and a significant person (1-7).
export const MSPSS_ITEMS = [
  'Mi familia realmente intenta ayudarme.',
  'Puedo contar con mis amigos cuando las cosas van mal.',
  'Hay una persona especial que está a mi lado cuando la necesito.',
];
export const MSPSS_LOW = '1 = Muy en desacuerdo';
export const MSPSS_HIGH = '7 = Muy de acuerdo';
