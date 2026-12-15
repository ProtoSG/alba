# Feature: align-thesis

Objective: align the Alba code base with the thesis spec in `contexto-tesis-claude-code.md` (sections 3-14) and implement the section 13.1 pending items.
Branch: `feat/align-thesis` (baseline `c06025c`). Delivery strategy: `ask-on-risk`. Runners: `mvn test` (backend), `uv run pytest` (ml-service, ml), `npm test` + `npm run typecheck` (app).

## Specs

The thesis document `contexto-tesis-claude-code.md` is the requirement source; every S# below quotes its fixed values. Section 15 of that document holds the gap audit (2026-12-15).

- **S1 Critical clinical values** (RN03, RN06, RN07, RN08):
  - RN03 "Riesgo alto | Puntaje ≥ 15 **o** ítem 9 > 0, calculado en el servidor con reglas fijas".
  - RN06 "Línea 113 opción 5 y SAMU 106, **antes** de cualquier otro contenido".
  - RN07 "Tiempo de espera del ML | 1.5 s; si se agota, la estimación queda como \"no disponible\"".
  - RN08 "Sesión | 60 minutos".
- **S2 Consent** (RF02, RN05, 13.1 #1): "Guarda la fecha y la versión del texto. Se revoca desde P12 Ajustes. Tras revocar, el servidor rechaza evaluaciones con `CONSENTIMIENTO_REQUERIDO`. Si cambia la versión del texto, se pide aceptar de nuevo". The consent screen "Muestra la finalidad, los datos tratados, la voluntariedad y cómo revocarlo" and "La casilla es obligatoria, y \"No acepto\" cierra el flujo".
- **S3 Student profile** (RF15, Tabla 10): the 12 variables, "Las 12 variables van en **dos pantallas**" and "Aclara que no se piden nombre ni DNI". Registration no longer asks for a full name (data minimisation, RNF05).
- **S4 ML model** (RN04, A3, section 10): binary label "PHQ-9 ≥ 10, sin usar los ítems como predictores"; "Los ítems del PHQ-9, el puntaje y la severidad nunca son predictores. Debe haber una prueba automática que lo verifique" (13.1 #7). Pipeline, Tabla 11 search spaces, nested CV 5×3 outer / 3 inner, threshold "de máxima especificidad entre los que tienen **sensibilidad ≥ 0.75**", selection rules 1-4, baselines, export `modelo.joblib` + `metadata.json`. Data stays synthetic until ethics approval.
- **S5 ML service** (5.1.6): "`/predict`: recibe las 12 variables y devuelve la probabilidad, la clase y la versión"; "`/health`, `/model-info` y `/metrics`"; validates the 12 variables complete and in range; model read from a read-only volume; RNF03 p95 < 2 s measurable (13.1 #8).
- **S6 Assessment flow** (section 9 steps 1-7): consent check, server-side RN01-RN03, assessment + answers "en una sola transacción", profile → ML with 1.5 s timeout, prediction stored with model version or "no disponible", single response payload with the screening legend and help resources. Estimation can be disabled when RNF06 is not met.
- **S7 Data model**: UUID ids, Flyway, the 10 tables of section 8 (`usuario`, `consentimiento`, `perfil_estudiante`, `evaluacion`, `respuesta_item`, `prediccion`, `modelo_version`, `recordatorio`, `contacto_bienestar`, `contenido_psicoeducativo`). Encryption at rest (13.1 #5): "Columnas sensibles (respuestas, perfil y lo que corresponda) con la clave en una variable de entorno, fuera del repo".
- **S8 Wellbeing contact** (RF07, P08, 13.1 #2): "Lo inicia siempre el estudiante, desde el resultado o los recursos. Nunca se envían datos identificados sin su decisión expresa. Se guarda en `contacto_bienestar`".
- **S9 Reminders** (RF08, RN09, 13.1 #3): "Cada 14 días por defecto, configurables y desactivables desde Ajustes. Usan la tabla `recordatorio` y notificaciones de Expo".
- **S10 PDF report** (RF12, 13.1 #4): "Historial y gráfico de evolución, con la leyenda \"tamizaje, no diagnóstico\"".
- **S11 App UX** (section 7): first run "Acceso → Consentimiento → Perfil → Inicio", bottom bar "**Inicio, Seguimiento, Contenido y Ajustes**"; result shows the legend "tamizaje, no diagnóstico" and the estimate "**en un recuadro aparte**"; high risk shows resources "**primero**", also for item 9 positive with low score; chart "con líneas de referencia en **10, 15 y 20**" and a message asking for two or more assessments when only one exists; content pieces say they do not replace professional care; login error does not say which field failed; session expiry handled.
- **S12 Accessibility** (13.1 #6): "Contraste ≥ 4.5:1, texto escalable al 200 % sin cortes, objetivos táctiles ≥ 24×24 (recomendado 48 dp / 44 pt)".
- **S13 Deployment** (Tabla 21, RNF09, RNF10): services `db`, `backend`, `ml`, `proxy` (profile `piloto`), `prometheus` and `grafana` (profile `observabilidad`); internal network; db and ml internal only; backend 8080 local only; healthchecks and automatic restart; model on a read-only volume; Prometheus scrape every 15 s; backend works when ML is down (A2).
- **S14 Tests**: automated tests for every new rule; app gets a unit-test runner.

### Shared contracts (all units must follow exactly)

**C1 ML service (snake_case).** `POST /predict` body, `extra="forbid"` (any other field, including `phq1`..`phq9`, `total_score`, `severity`, returns 422):

| Field | Type / range |
|---|---|
| `sex` | `"female"` \| `"male"` \| `"prefer_not_to_say"` |
| `age` | int 18-80 |
| `semester` | int 1-10 |
| `health_sciences` | bool |
| `lives_with` | `"alone"` \| `"family"` \| `"others"` |
| `works` | bool |
| `income_reduction` | bool |
| `perceived_ses` | int 1-5 |
| `pss4` | int 0-16 |
| `sleep_hours` | float 0-16 |
| `sleep_quality` | int 1-4 |
| `social_support` | int 3-21 |

Response: `{"probability": 0.0-1.0, "positive": bool, "threshold": float, "eligible": bool, "model_version": str, "algorithm": str}`. `positive = probability >= threshold`. `eligible` = the model met RNF06 (mean sensitivity ≥ 0.70 and mean AUC ≥ 0.70).
`GET /health` → `{"status":"ok","model_version":str}`. `GET /model-info` → the full `metadata.json`. `GET /metrics` → Prometheus text format.
Files: `<MODEL_DIR>/modelo.joblib` and `<MODEL_DIR>/metadata.json`, `MODEL_DIR` env var, default `model`.
`metadata.json` keys: `algorithm`, `model_version`, `trained_at`, `features` (ordered list = the 12 fields above), `threshold`, `eligible`, `metrics` (per-model mean, sd and bootstrap CI95 for sensitivity, auc, specificity, precision, f1, brier, accuracy), `n_samples`, `prevalence`, `model_sha256`, `synthetic_data` (bool).

**C2 Backend REST (camelCase, JWT on everything except register/login).** Error body `{"code": "...", "message": "..."}`.

| # | Method / path | Body / result |
|---|---|---|
| 1 | `POST /api/auth/register` | `{email, password(>=8)}` → 201 `{token, expiresAt, userId}`; 409 `CORREO_REGISTRADO` |
| 2 | `POST /api/auth/login` | `{email, password}` → 200 same; 401 `CREDENCIALES_INVALIDAS` (same for unknown email and wrong password) |
| 3 | `GET /api/consent/document` | current text `{version, purpose, dataProcessed, voluntary, howToRevoke, body}` |
| 4 | `GET /api/consent` | `{accepted, version, acceptedAt, revokedAt, currentVersion, upToDate}` |
| 5 | `POST /api/consent` | `{version}` (must equal current) → 201 status as in #4 |
| 6 | `DELETE /api/consent` | revoke → 204 |
| 7 | `GET /api/profile` | profile → 200, or 404 `PERFIL_NO_REGISTRADO` |
| 8 | `PUT /api/profile` | `{sex: FEMALE\|MALE\|PREFER_NOT_TO_SAY, age, semester, healthSciences, livesWith: ALONE\|FAMILY\|OTHERS, works, incomeReduction, perceivedSes, pss4Items[4 ints 0-4], sleepHours, sleepQuality, mspssItems[3 ints 1-7]}` → 200 profile. Server computes `pss4Score` (items 2 and 3 reversed as `4 - x`, sum 0-16) and `socialSupportScore` (sum 3-21); the response returns the 10 plain fields plus both scores, never the raw items |
| 9 | `POST /api/assessments` | `{answers:[9 ints 0-3]}` → 201 Assessment; 403 `CONSENTIMIENTO_REQUERIDO` without current consent; 400 `RESPUESTAS_INCOMPLETAS` |
| 10 | `GET /api/assessments` | Assessment[] newest first |
| 11 | `GET /api/assessments/{id}` | Assessment (404 if not the caller's) |
| 12 | `GET /api/content?risk=low\|moderate\|high` (risk optional; omitted = all) | `[{id, title, summary, technique, riskLevels, disclaimer}]` |
| 13 | `GET /api/content/{id}` | `{id, title, summary, body, technique, riskLevels, disclaimer}` |
| 14 | `POST /api/wellbeing-contacts` | `{channel: EMAIL\|PHONE, contactValue, message?, shareLatestResult: bool, assessmentId?}` → 201 `{id, createdAt, status:"PENDIENTE"}` |
| 15 | `GET /api/reminders` | `{enabled, intervalDays, nextDueAt}` (default enabled, 14) |
| 16 | `PUT /api/reminders` | `{enabled, intervalDays(1-90)}` → 200 same shape |

Assessment: `{id(uuid), createdAt, answers[9], totalScore, severityLevel (MINIMAL|MILD|MODERATE|MODERATELY_SEVERE|SEVERE), highRisk, item9Positive, riskBand (low|moderate|high: high if highRisk, moderate if totalScore>=10, else low), screeningNotice, helpResources: [{name, phone, detail}] (non-empty iff highRisk: "Línea 113, opción 5" / "113" and "SAMU" / "106"), prediction: {status: AVAILABLE|UNAVAILABLE|DISABLED, probability, positive, threshold, modelVersion}}`.
`screeningNotice` = "Resultado de tamizaje, no diagnóstico. No reemplaza la evaluación de un profesional de salud mental."
Any request with a missing, invalid or expired token → 401 `SESION_EXPIRADA`.

## Tasks

| ID | Specs | Route | Status | Commit |
|---|---|---|---|---|
| T1 | S1 | inline (small, on the current code) | done (RED/GREEN `Phq9ScoringTest.highRiskFromScore15OrItem9`; 15 tests pass; typecheck OK; assess medium/under_budget) | `7e1e1ae` |
| T2 | S4, S5 | delegated writer, unit ML (`ml/`, `ml-service/`) — parallel reason (a) | done (ml 5 + ml-service 37 tests; LR eligible, AUC 0.815, sens 0.746; p95 4.6 ms) | `45e48fa` |
| T3 | S2, S3, S6, S7, S8, S9, S14 | delegated writer, unit backend (`backend/`) — parallel reason (a) | done; verifier blocker B1 (encoded-path consent bypass) fixed + regression test; RN07 total deadline fixed; 49 tests | `3805b5e`, `855dbe9`, `26d6fb6` |
| T4 | S2, S3, S8-S12, S14 | delegated writer, unit app (`app/`) — parallel reason (a) | done (73 jest tests, typecheck, web export; screens not exercised on a device; Maestro flows not executed) | `db32e77` |
| T5 | S13 | delegated writer, unit deploy (compose, `deploy/`, `run.sh`) — parallel reason (a) | done (config/caddy/promtool valid; stack healthy; Grafana metric names fixed) | `8ab11c3`, `bc007ca` |
| T6 | S1-S14 | inline: seam check (full stack up, end-to-end), README, section 15 update | done (live e2e: consent guard, item 9 → 113/106, score 15 high risk, ML down → UNAVAILABLE in 1.5 s, ciphertext in DB, Prometheus targets up) | see Log |

Route evidence: T2-T5 are independent units with disjoint edit surfaces bound only by contracts C1/C2, each several hundred lines, launched together. T3 touches auth, consent guard and encryption (high-risk item 2) → independent verifier after it.

## Log

- **L1 (2026-12-15, user):** "ahora lee @/home/ares/Work/alba-main/contexto-tesis-claude-code.md  y planifica lo que haras y luego hazlo"
- **L2 (2026-12-15, user decision):** "Alinear código a tesis (Recommended)" — phases: critical fixes, then profile + versioned consent + binary ML without PHQ items with anti-leak test, then the rest of 13.1; git init for work-unit commits.
- **L3:** Audit done by 3 read-only explorers; findings written to section 15 of the thesis doc. Repo had no git: initialised, baseline commit `c06025c`, branch `feat/align-thesis`.
- **L4:** Constraint: a permission deny rule blocks reading/writing `.env` and `.env.example`; new env vars (e.g. `DATA_ENCRYPTION_KEY`) get dev-only defaults in compose and must be added to `.env.example` by the user.
- **L5:** T2-T5 ran as 4 parallel writers. Seam fixes inline: Grafana panels used metric names the ML service does not export (`bc007ca`); backend p95 histogram enabled.
- **L6:** Independent verifier on T3 (high-risk item 2). Blocker B1: `ConsentInterceptor` matched the raw request URI, so `POST /api/%61ssessments` skipped RN05. Fixed by binding the guard to `@RequiresConsent` handlers; probes added as `ConsentGuardRegressionTest` (RED then GREEN). Also N2 (Jackson coerced 3.9/"2" into answers) fixed. Non-blocking notes kept as decisions in section 15 (plaintext score columns, 409 on duplicate email).
- **L7:** Verifier note N4 showed the 1.5 s timeout applied per connect/read (worst case ~3 s): RED test with a trickled body, fixed with a single deadline (`26d6fb6`).
- **L8:** Live e2e against the rebuilt stack passed; headless Chromium renders the login screen without console errors. README rewritten; section 15 of the thesis doc rewritten with the final state, the Figure 10 sequence diagram and remaining thesis-side corrections.
- **L9:** user must add `DATA_ENCRYPTION_KEY`, `BACKEND_BIND`, `ML_TIMEOUT_MS`, `ML_ENABLED`, `JWT_EXPIRATION_MINUTES`, `CONSENT_VERSION`, `DOMAIN`, `GRAFANA_ADMIN_PASSWORD` to `.env.example` (deny rule). Not done: Maestro E2E on a device, proxy with a real domain, 200 % text scaling on a device, data collection/pilot (13.2, 13.3). RDD: commits after `c06025c` assessed only for T1 (medium, under_budget).

- **L10 (2026-12-15, user):** "haz todas las pruebas. busca la manera y prueba la app, tambien el modelo ML ya está?"
- **L11:** All suites green: backend 49, ml-service 37, ml 5, app 73 + typecheck. No Android SDK/emulator on the machine, so the app was driven in the browser with Playwright + system Chromium: 5 scenarios, 46 checks, all pass (`npm run e2e:web`, committed in `fd1460f`). The E2E found: radios/checkboxes without `aria-checked` on web (fixed), font-dependent Unicode tab icons rendering broken (Ionicons), duplicated screening legend, and content/help text in "usted" while the app uses "tú" (V3 migration, `e315421`). Not fixed: bottom-tab items have no ARIA role on web (library rendering). ML answer to the user: pipeline complete and eligible on synthetic data; the thesis model needs real data after ethics approval.
