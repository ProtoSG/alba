// Browser E2E for the Alba web build (react-native-web): 5 scenarios, 46 checks.
// Needs the backend stack (docker compose up) and `npx expo start --web` running.
// Run: npm run e2e:web   Env: E2E_APP_URL (http://localhost:8081), CHROMIUM_PATH (/usr/bin/chromium),
//      E2E_SHOTS_DIR (screenshots; default: a temp directory).
const { chromium } = require('playwright-core');
const path = require('path');
const fs = require('fs');

const os = require('os');
const APP = process.env.E2E_APP_URL || 'http://localhost:8081';
const SHOTS = process.env.E2E_SHOTS_DIR || fs.mkdtempSync(path.join(os.tmpdir(), 'alba-e2e-'));
fs.mkdirSync(SHOTS, { recursive: true });

const results = [];
const problems = [];
const ok = (name, cond, detail = '') => {
  results.push({ name, pass: !!cond, detail });
  console.log(`${cond ? 'PASS' : 'FAIL'}  ${name}${detail ? ' — ' + detail : ''}`);
};

async function newPage(browser) {
  const ctx = await browser.newContext({ viewport: { width: 412, height: 915 }, reducedMotion: 'reduce', locale: 'es-PE' });
  const page = await ctx.newPage();
  page.on('pageerror', (e) => problems.push(`pageerror: ${e.message}`));
  page.on('console', (m) => { if (m.type() === 'error') problems.push(`console: ${m.text().slice(0, 200)}`); });
  page.on('response', (r) => { if (r.status() >= 500) problems.push(`HTTP ${r.status()} ${r.url()}`); });
  page.setDefaultTimeout(15000);
  await page.goto(APP);
  return page;
}

const btn = (p, name) => p.getByRole('button', { name, exact: true });
const radio = (p, name, nth = 0) => p.getByRole('radio', { name, exact: true }).nth(nth);
// react-native-web renders bottom-tab items without an ARIA role, so find them by their label.
const tab = (p, name) => p.getByText(name, { exact: true }).filter({ visible: true }).last();
const text = (p, t) => p.getByText(t, { exact: false }).filter({ visible: true }).first();
const shot = (p, name) => p.screenshot({ path: path.join(SHOTS, `${name}.png`), fullPage: true });
const visible = async (loc, ms = 8000) => { try { await loc.waitFor({ state: 'visible', timeout: ms }); return true; } catch { return false; } };

async function register(p, email) {
  await text(p, 'Crear cuenta').click();
  await p.getByLabel('Correo electrónico').fill(email);
  await p.getByLabel('Contraseña').first().fill('password123');
  await btn(p, 'Crear mi cuenta').click();
}

async function acceptConsent(p, shotName) {
  ok('consent screen shown after register', await visible(btn(p, 'Acepto')));
  ok('consent shows "No acepto"', await visible(btn(p, 'No acepto'), 2000));
  if (shotName) await shot(p, shotName);
  const acceptDisabled = await btn(p, 'Acepto').getAttribute('aria-disabled');
  ok('"Acepto" disabled until the box is checked', acceptDisabled === 'true', `aria-disabled=${acceptDisabled}`);
  await p.getByRole('checkbox', { name: 'He leído y acepto el consentimiento informado.' }).click();
  await btn(p, 'Acepto').click();
}

async function fillProfile(p, prefix, { lowRisk }) {
  ok('profile screen 1 of 2', await visible(text(p, 'Pantalla 1 de 2')));
  ok('profile says no name/DNI', await visible(text(p, 'No te pedimos tu nombre ni tu DNI'), 2000));
  if (prefix) await shot(p, `${prefix}-perfil-1`);
  await radio(p, 'Femenino').click();
  await p.getByLabel('Edad (18 años o más)').fill('21');
  await p.getByLabel('Ciclo actual (1 a 10)').fill('5');
  await radio(p, 'Otras').click();
  await radio(p, lowRisk ? 'Con familia' : 'Solo/a').click();
  // "¿Trabajas?" is the only Sí/No group on screen 1
  await radio(p, lowRisk ? 'No' : 'Sí', 0).click();
  await btn(p, 'Siguiente').click();

  ok('profile screen 2 of 2', await visible(text(p, 'Pantalla 2 de 2')));
  await radio(p, lowRisk ? 'No' : 'Sí', 0).click(); // income reduction
  await radio(p, '3', 0).click(); // perceived SES (first 1-5 scale)
  const pss = lowRisk ? ['Casi nunca', 'A menudo', 'A menudo', 'Casi nunca'] : ['A menudo', 'Casi nunca', 'Casi nunca', 'A menudo'];
  for (let i = 0; i < 4; i++) await radio(p, pss[i], i).click();
  await p.getByLabel('Horas de sueño por noche (0 a 16)').fill(lowRisk ? '7.5' : '5');
  await radio(p, lowRisk ? '3 · Buena' : '1 · Muy mala').click();
  // three MSPSS 1-7 scales follow the SES scale: radios named "6"/"2" appear once per 1-7 scale
  const v = lowRisk ? '6' : '2';
  const offset = Number(v) <= 5 ? 1 : 0; // values 1-5 also exist in the SES scale above
  for (let i = 0; i < 3; i++) await radio(p, v, i + offset).click();
  if (prefix) await shot(p, `${prefix}-perfil-2`);
  await btn(p, 'Guardar y continuar').click();
}

async function answerPhq(p, answers, prefix) {
  const labels = ['Ningún día', 'Varios días', 'Más de la mitad de los días', 'Casi todos los días'];
  await btn(p, 'Comenzar evaluación').click();
  for (let i = 0; i < 9; i++) {
    await radio(p, labels[answers[i]]).waitFor();
    if (i === 0) {
      const nextDisabled = await btn(p, 'Siguiente').getAttribute('aria-disabled');
      ok('PHQ-9 cannot advance with an empty item', nextDisabled === 'true', `aria-disabled=${nextDisabled}`);
      if (prefix) await shot(p, `${prefix}-phq9-pregunta1`);
    }
    await radio(p, labels[answers[i]]).click();
    if (i === 1) { // back button keeps the previous answer
      await btn(p, 'Anterior').click();
      const sel = await radio(p, labels[answers[0]]).getAttribute('aria-checked');
      ok('PHQ-9 back button keeps the previous answer', sel === 'true', `aria-checked=${sel}`);
      await btn(p, 'Siguiente').click();
    }
    if (i === 8 && prefix) await shot(p, `${prefix}-phq9-item9`);
    await btn(p, i === 8 ? 'Ver mi resultado' : 'Siguiente').click();
  }
}

(async () => {
  const browser = await chromium.launch({ executablePath: process.env.CHROMIUM_PATH || '/usr/bin/chromium', args: ['--no-sandbox'] });
  const id = Date.now().toString(36);

  // ---- Scenario 1: normal flow ----------------------------------------------------------
  console.log('\n== Scenario 1: new student, moderate result, follow-up ==');
  let p = await newPage(browser);
  ok('access screen', await visible(text(p, 'Un espacio para cuidarte')));
  await shot(p, 'fig7-01-acceso');
  await register(p, `e2e-a-${id}@test.local`);
  await acceptConsent(p, 'fig7-02-consentimiento');
  await fillProfile(p, 'fig7-03', { lowRisk: false });
  ok('tabs after profile', await visible(tab(p, 'Inicio')));
  for (const t of ['Seguimiento', 'Contenido', 'Ajustes']) ok(`tab "${t}" exists`, await visible(tab(p, t), 2000));
  await shot(p, '04-inicio');

  await answerPhq(p, [1, 1, 2, 1, 1, 1, 1, 1, 0], 's1'); // score 9 → mild, not high risk
  ok('result screen (no high risk → no resources first)', await visible(text(p, 'Resultado de tamizaje, no diagnóstico')));
  ok('score shown out of 27', await visible(text(p, '27'), 2000));
  ok('ML estimate in a separate box', await visible(text(p, 'Estimación complementaria del modelo'), 2000));
  await shot(p, 's1-resultado');
  await btn(p, 'Volver al inicio').click().catch(() => {});

  await tab(p, 'Seguimiento').click();
  ok('one assessment → "dos o más" message', await visible(text(p, 'Necesitas dos o más evaluaciones')));
  await tab(p, 'Inicio').click();
  await answerPhq(p, [2, 2, 2, 2, 1, 1, 1, 1, 0], null); // score 12 → moderate
  await visible(text(p, 'Resultado de tamizaje, no diagnóstico'));
  await btn(p, 'Volver al inicio').click().catch(() => {});
  await tab(p, 'Seguimiento').click();
  ok('history lists both assessments', await visible(text(p, '12 / 27')) && await visible(text(p, '9 / 27'), 2000));
  const svgText = await p.locator('svg').allTextContents();
  const ref = ['10', '15', '20'].every((n) => svgText.join(' ').includes(n));
  ok('chart has reference values 10/15/20', ref);
  ok('PDF export button', await visible(btn(p, 'Exportar PDF'), 2000));
  await shot(p, 'fig9-01-seguimiento');

  await tab(p, 'Contenido').click();
  ok('library lists content', await visible(text(p, 'no reemplaza')));
  await shot(p, 'fig9-02-biblioteca');
  await p.locator('[role="button"]').filter({ hasText: /TCC|Respiraci|pensamient|actividad/i }).first().click().catch(() => {});
  ok('content detail shows disclaimer', await visible(text(p, 'no reemplaza la atención'), 5000));
  await shot(p, 's1-contenido-detalle');
  await p.getByRole('button').filter({ visible: true }).first().click(); // header back arrow

  await tab(p, 'Ajustes').click();
  ok('settings: reminders section', await visible(btn(p, 'Guardar recordatorio')));
  await shot(p, 's1-ajustes');
  p.once('dialog', (d) => d.accept());
  await btn(p, 'Revocar consentimiento').click();
  // a custom confirm may be rendered instead of a native dialog
  if (await visible(btn(p, 'Revocar'), 1500)) await btn(p, 'Revocar').click();
  ok('after revoking, consent screen is shown again', await visible(btn(p, 'Acepto'), 8000));
  await shot(p, 's1-tras-revocar');
  await p.context().close();

  // ---- Scenario 2: item 9 positive with low score ---------------------------------------
  console.log('\n== Scenario 2: item 9 positive, low score ==');
  p = await newPage(browser);
  await register(p, `e2e-b-${id}@test.local`);
  await acceptConsent(p, null);
  await fillProfile(p, null, { lowRisk: true });
  await answerPhq(p, [0, 0, 0, 0, 0, 0, 0, 0, 1], 'fig8');
  ok('help resources shown FIRST', await visible(text(p, 'Línea 113')));
  ok('SAMU 106 shown', await visible(text(p, '106'), 2000));
  ok('call buttons 113 and 106', await visible(btn(p, 'Llamar al 113'), 2000) && await visible(btn(p, 'Llamar al 106'), 2000));
  await shot(p, 'fig8-02-recursos');
  await btn(p, 'Contactar a Bienestar').click();
  const share = p.getByRole('checkbox', { name: 'Compartir mi último resultado con Bienestar' });
  ok('Bienestar form: share result unchecked by default', (await share.getAttribute('aria-checked')) === 'false');
  await radio(p, 'Correo').click().catch(() => {});
  await p.getByRole('textbox').first().fill(`contacto-${id}@test.local`);
  await shot(p, 's2-bienestar');
  await btn(p, 'Enviar solicitud').click();
  ok('Bienestar request confirmed', await visible(text(p, 'Recibimos tu solicitud')));
  await shot(p, 's2-bienestar-confirmacion');
  await btn(p, 'Volver').click();
  ok('back on help resources', await visible(btn(p, 'Ver mi resultado')));
  await btn(p, 'Ver mi resultado').click();
  ok('result after resources', await visible(text(p, 'Resultado de tamizaje, no diagnóstico')));
  ok('result keeps the care message for item 9', await visible(text(p, '113'), 3000));
  await shot(p, 'fig8-03-resultado');
  await p.context().close();

  // ---- Scenario 3: "No acepto" ----------------------------------------------------------
  console.log('\n== Scenario 3: declines consent ==');
  p = await newPage(browser);
  await register(p, `e2e-c-${id}@test.local`);
  await btn(p, 'No acepto').click();
  ok('"No acepto" returns to access', await visible(btn(p, 'Ingresar').or(btn(p, 'Crear mi cuenta'))));
  await shot(p, 's3-no-acepto');
  await p.context().close();

  // ---- Scenario 4: login error is generic -----------------------------------------------
  console.log('\n== Scenario 4: login errors ==');
  p = await newPage(browser);
  await p.getByLabel('Correo electrónico').fill(`e2e-a-${id}@test.local`);
  await p.getByLabel('Contraseña').first().fill('wrong-password');
  await btn(p, 'Ingresar').click();
  ok('wrong password → generic message', await visible(text(p, 'Correo o contraseña incorrectos')));
  await p.getByLabel('Correo electrónico').fill(`nobody-${id}@test.local`);
  await btn(p, 'Ingresar').click();
  ok('unknown email → same generic message', await visible(text(p, 'Correo o contraseña incorrectos')));
  await p.context().close();

  // ---- Scenario 5: session expiry -------------------------------------------------------
  console.log('\n== Scenario 5: session expired ==');
  p = await newPage(browser);
  await p.getByLabel('Correo electrónico').fill(`e2e-b-${id}@test.local`);
  await p.getByLabel('Contraseña').first().fill('password123');
  await btn(p, 'Ingresar').click();
  await visible(tab(p, 'Inicio'));
  await p.route('**/api/assessments', (r) => r.fulfill({ status: 401, contentType: 'application/json', body: '{"code":"SESION_EXPIRADA","message":"x"}' }));
  await tab(p, 'Seguimiento').click();
  ok('401 → back to access with "Tu sesión expiró"', await visible(text(p, 'Tu sesión expiró')));
  await shot(p, 's5-sesion-expirada');
  await p.context().close();

  await browser.close();
  console.log(`Screenshots: ${SHOTS}`);
  const failed = results.filter((r) => !r.pass);
  console.log(`\n${results.length - failed.length}/${results.length} checks passed`);
  if (problems.length) console.log('Runtime problems:\n  ' + [...new Set(problems)].join('\n  '));
  process.exit(failed.length ? 1 : 0);
})().catch(async (e) => { console.error('ABORTED:', e.message.split('\n').slice(0, 6).join('\n')); console.log(results.filter(r=>!r.pass)); process.exit(2); });
