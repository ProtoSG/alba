import { PSS4_ITEMS, PSS4_OPTIONS, emptyProfileForm, formFromProfile, toPayload, validateStep1, validateStep2, type ProfileForm } from '../logic/profileForm';

const valid = (): ProfileForm => ({
  sex: 'FEMALE',
  age: '21',
  semester: '5',
  healthSciences: true,
  livesWith: 'FAMILY',
  works: false,
  incomeReduction: false,
  perceivedSes: 3,
  pss4: [1, 3, 3, 2],
  sleepHours: '6,5',
  sleepQuality: 2,
  mspss: [5, 6, 4],
});

describe('profile validation', () => {
  it('flags every required field of an empty form', () => {
    expect(Object.keys(validateStep1(emptyProfileForm())).sort()).toEqual(['age', 'healthSciences', 'livesWith', 'semester', 'sex', 'works']);
    expect(Object.keys(validateStep2(emptyProfileForm())).sort()).toEqual(['incomeReduction', 'mspss', 'perceivedSes', 'pss4', 'sleepHours', 'sleepQuality']);
  });
  it('accepts a complete form', () => {
    expect(validateStep1(valid())).toEqual({});
    expect(validateStep2(valid())).toEqual({});
  });
  it('requires age 18 to 80 as an integer', () => {
    for (const bad of ['17', '81', '20.5', 'abc', '']) expect(validateStep1({ ...valid(), age: bad }).age).toBeDefined();
    for (const ok of ['18', '80']) expect(validateStep1({ ...valid(), age: ok }).age).toBeUndefined();
  });
  it('requires cycle 1 to 10', () => {
    for (const bad of ['0', '11', '']) expect(validateStep1({ ...valid(), semester: bad }).semester).toBeDefined();
    expect(validateStep1({ ...valid(), semester: '10' }).semester).toBeUndefined();
  });
  it('requires sleep hours 0 to 16 (comma allowed)', () => {
    for (const bad of ['-1', '17', '']) expect(validateStep2({ ...valid(), sleepHours: bad }).sleepHours).toBeDefined();
    expect(validateStep2({ ...valid(), sleepHours: '7,5' }).sleepHours).toBeUndefined();
  });
  it('requires all 4 PSS-4 and 3 MSPSS answers', () => {
    expect(validateStep2({ ...valid(), pss4: [1, null, 3, 2] }).pss4).toBeDefined();
    expect(validateStep2({ ...valid(), mspss: [1, 2, null] }).mspss).toBeDefined();
  });
});

describe('toPayload (contract C2 endpoint 8)', () => {
  it('sends raw items, never scores, and parses numbers', () => {
    const p = toPayload(valid())!;
    expect(p).toEqual({
      sex: 'FEMALE',
      age: 21,
      semester: 5,
      healthSciences: true,
      livesWith: 'FAMILY',
      works: false,
      incomeReduction: false,
      perceivedSes: 3,
      pss4Items: [1, 3, 3, 2],
      sleepHours: 6.5,
      sleepQuality: 2,
      mspssItems: [5, 6, 4],
    });
    expect(p).not.toHaveProperty('pss4Score');
    expect(p).not.toHaveProperty('socialSupportScore');
    expect(p).not.toHaveProperty('fullName');
  });
  it('returns null while incomplete', () => expect(toPayload({ ...valid(), sex: null })).toBeNull());
});

describe('profile prefill and scale wording', () => {
  it('prefills the plain fields but leaves the raw scales empty', () => {
    const f = formFromProfile({ sex: 'MALE', age: 22, semester: 3, healthSciences: false, livesWith: 'ALONE', works: true, incomeReduction: true, perceivedSes: 2, sleepHours: 7, sleepQuality: 3 });
    expect(f.age).toBe('22');
    expect(f.pss4).toEqual([null, null, null, null]);
    expect(f.mspss).toEqual([null, null, null]);
  });
  it('has 4 PSS-4 items with options 0 to 4', () => {
    expect(PSS4_ITEMS).toHaveLength(4);
    expect(PSS4_OPTIONS.map((o) => o.value)).toEqual([0, 1, 2, 3, 4]);
    expect(PSS4_OPTIONS[0].label).toBe('Nunca');
    expect(PSS4_OPTIONS[4].label).toBe('Muy a menudo');
  });
});
