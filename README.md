# Alba - MVP

Mobile app for early detection and follow-up of depressive symptoms in university students
(UNMSM, Lima) using the PHQ-9 questionnaire plus a Machine Learning risk estimate.

> **WARNING: all data is SYNTHETIC. No real student data was used. Model results are NOT
> clinically valid and the system is NOT a diagnostic tool.** Real data collection starts only
> after ethics committee approval and institutional authorisation.

The requirement source is the thesis summary `contexto-tesis-claude-code.md` (requirements RF/RNF,
business rules RN01-RN10, decisions A1-A7). Its section 15 records how the code matches it.

## Architecture

```mermaid
flowchart LR
  App[React Native app - Expo] -- REST + JWT --> API[Spring Boot backend :8080]
  API -- JDBC / Flyway --> DB[(PostgreSQL 16)]
  API -- POST /predict, 12 non-clinical variables, 1.5 s timeout --> ML[FastAPI ML service :8000]
  ML --- M[(modelo.joblib + metadata.json, read-only volume)]
```

| Dir | Content |
|---|---|
| `ml/` | Synthetic dataset generator, nested-CV benchmark (LR, RF, XGBoost), Colab notebook, exported model |
| `ml-service/` | FastAPI `/predict`, `/health`, `/model-info`, `/metrics` |
| `backend/` | Spring Boot 3 / Java 21 modular monolith (9 modules) |
| `app/` | Expo React Native (TypeScript strict) |
| `deploy/` | Caddy, Prometheus and Grafana configuration, deployment notes |
| `dataset.csv` | Generated synthetic dataset (100 000 rows, ~6 MB), ready to upload to Google Colab |
| `docker-compose.yml` | db + ml + backend; profiles `piloto` (proxy) and `observabilidad` (prometheus, grafana) |

Fixed rules (computed in the backend, never by the model):

- RN01 score = sum of the 9 items (0-27). RN02 severity 0-4 / 5-9 / 10-14 / 15-19 / 20-27.
- RN03 high risk = score >= 15 **or** item 9 > 0. High risk always returns the help resources
  (Linea 113 option 5 and SAMU 106), and the app shows them before anything else (RN06).
- RN05 no assessment without a current consent: `403 CONSENTIMIENTO_REQUERIDO`.
- RN07 ML timeout 1.5 s; on error or timeout the estimate is "not available" and the PHQ-9 result stands.
- RN08 session 60 minutes. RN09 reminders every 14 days by default, can be turned off.

## Synthetic data and the ML model

Binary task (RN04): label = PHQ-9 >= 10. Predictors are the 12 non-clinical variables of the
thesis (sex, age, semester, health-sciences programme, lives with, works, family income reduction,
perceived socioeconomic level, PSS-4 stress, sleep hours, sleep quality, MSPSS social support).
**PHQ-9 items, score and severity are never predictors**: the ML service rejects any extra field
(422) and `ml/tests/test_anti_leak.py` and `ml-service/tests` check it.

`ml/generate_dataset.py` (seed 42, 100 000 rows) draws the 12 variables, then derives the PHQ-9 items
from a latent driven mainly by sleep, stress and (lack of) social support. This rule was written by
us: the models only learn it. Scores below show the pipeline works; they say nothing about real students.

### Benchmark (nested CV: outer 5x3 repeated stratified folds, inner 3 folds; mean ± SD over 15 folds)

| Model | Sensitivity | AUC-ROC | Specificity | Precision | F1 | Brier |
|---|---|---|---|---|---|---|
| Logistic Regression | 0.749 ± 0.006 | 0.840 ± 0.004 | 0.763 ± 0.005 | 0.575 ± 0.005 | 0.651 ± 0.004 | 0.156 ± 0.011 |
| Random Forest | 0.751 ± 0.006 | 0.835 ± 0.004 | 0.755 ± 0.005 | 0.568 ± 0.005 | 0.647 ± 0.004 | 0.150 ± 0.008 |
| XGBoost | 0.750 ± 0.006 | 0.840 ± 0.004 | 0.761 ± 0.005 | 0.574 ± 0.005 | 0.650 ± 0.004 | 0.151 ± 0.010 |
| Baseline: always positive | 1.000 | 0.500 | 0.000 | 0.300 | 0.462 | 0.700 |
| Baseline: prevalence-random | 0.302 | 0.500 | 0.701 | 0.302 | 0.302 | 0.210 |

Selection (rules fixed in the thesis): eligible if mean sensitivity >= 0.70 and AUC >= 0.70 (RNF06);
highest AUC; a simpler model within 0.02 AUC wins (LR, then RF, then XGB); ties by Brier. With
100 000 rows the differences are statistically significant (Nadeau-Bengio corrected t-test, p < 0.001)
but tiny (at most 0.005 AUC, inside the 0.02 margin), so **Logistic Regression** is selected
(`eligible: true`, model `1.1.0-synthetic`, threshold 0.310 chosen in the inner loop as the
maximum-specificity threshold with sensitivity >= 0.75; trained in about 75 min on 12 cores). Top
predictors by permutation importance: PSS-4, social support, sleep hours, sleep quality. Bump
`MODEL_VERSION` in `ml/train_benchmark.py` on every retrain: the backend records each version once (RF13). Bootstrap CI95, confusion matrices and the test details: `ml/results/metrics.json`;
plots: `ml/results/comparison.png`, `ml/results/roc.png`.

If no model is eligible, the export keeps `eligible: false` and the backend marks every estimate as
`DISABLED`, so screening continues with the PHQ-9 only. `ML_ENABLED=false` does the same by hand.

### Run the benchmark

```bash
cd ml
uv sync
uv run python generate_dataset.py     # writes ../dataset.csv
uv run python train_benchmark.py      # add --quick for a fast smoke run
                                      # -> results/metrics.json, results/*.png,
                                      #    model/modelo.joblib, model/metadata.json
uv run pytest -q                      # anti-leak tests
uv run python build_notebook.py       # regenerates benchmark.ipynb
cp model/modelo.joblib model/metadata.json ../ml-service/model/   # deploy the model
```

To replace the model in a running stack, copy the two files into `ml-service/model/` and restart
the `ml` service: the backend does not change (A4).

### Google Colab

Open `ml/benchmark.ipynb` in Colab and upload `dataset.csv` (Files panel) to the working directory.
The first cell pins the library versions; the notebook loads `dataset.csv` or generates the data
inline if the file is absent.

## API contract

Backend JSON is camelCase; ML JSON is snake_case. Every backend route except register and login
needs `Authorization: Bearer <jwt>`; a missing, invalid or expired token returns
`401 SESION_EXPIRADA`. Errors are `{"code": "...", "message": "..."}`.

**Backend (16 operations)**

| Method / path | Body / result |
|---|---|
| `POST /api/auth/register` | `{email, password(>=8)}` -> 201 `{token, expiresAt, userId}`; 409 `CORREO_REGISTRADO` |
| `POST /api/auth/login` | `{email, password}` -> 200; 401 `CREDENCIALES_INVALIDAS` (same for unknown email and wrong password) |
| `GET /api/consent/document` | current consent text and version |
| `GET /api/consent` | `{accepted, version, acceptedAt, revokedAt, currentVersion, upToDate}` |
| `POST /api/consent` | `{version}` -> 201 |
| `DELETE /api/consent` | revoke -> 204 |
| `GET /api/profile` | profile, or 404 `PERFIL_NO_REGISTRADO` |
| `PUT /api/profile` | 12 variables; PSS-4 and MSPSS items are sent raw and scored by the server |
| `POST /api/assessments` | `{answers:[9 ints 0-3]}` -> 201 Assessment; 403 `CONSENTIMIENTO_REQUERIDO` |
| `GET /api/assessments` | Assessment[] newest first |
| `GET /api/assessments/{id}` | Assessment (404 if it belongs to someone else) |
| `GET /api/content?risk=low\|moderate\|high` | psychoeducation list (risk optional) |
| `GET /api/content/{id}` | psychoeducation piece |
| `POST /api/wellbeing-contacts` | student-initiated contact request with Bienestar -> 201 `PENDIENTE` |
| `GET /api/reminders` / `PUT /api/reminders` | `{enabled, intervalDays(1-90), nextDueAt}` |
| `GET /api/reports/summary?from=YYYY-MM-DD&to=YYYY-MM-DD` | RF14, for Bienestar: header `X-Report-Token` (not a student JWT); aggregate counts only, see below; 403 `ACCESO_DENEGADO`; 404 `REPORTES_DESHABILITADOS` when no token is configured |

Assessment: `{id, createdAt, answers, totalScore, severityLevel, highRisk, item9Positive, riskBand,
screeningNotice, helpResources[], prediction{status: AVAILABLE|UNAVAILABLE|DISABLED, probability,
positive, threshold, modelVersion}}`. The assessment and its answers are saved in one transaction;
the ML call happens after it, so the result is returned even when the ML is down (A2).

**ML service**: `POST /predict` with the 12 variables -> `{probability, positive, threshold, eligible,
model_version, algorithm}`; `GET /health`; `GET /model-info` (metadata); `GET /metrics` (Prometheus).
`ml-service/scripts/measure_latency.py` measures RNF03 (last run: p50 4.0 ms, p95 4.6 ms over 200 requests).

Sensitive columns (answers, the 12 profile variables, contact data) are encrypted at rest with
AES-256-GCM; the key comes from `DATA_ENCRYPTION_KEY` (base64, 32 bytes) and the backend refuses to
start without it.

**Aggregate reports (RF14)**: `GET /api/reports/summary` returns `{from, to, minCellSize, suppressed,
students, assessments, severity{}, riskBand{}, predictions{AVAILABLE, UNAVAILABLE, DISABLED, NONE},
wellbeingContacts{total, PENDIENTE, ATENDIDO}}` for the period (both dates optional, inclusive,
America/Lima). It holds counts only, never emails, ids, answers or profile values, and counts only
students with a current, non-revoked consent. Every breakdown counts students (each one's latest
assessment or contact request in the period), never rows. With fewer than `minCellSize` students the
whole report body is withheld (`suppressed: true`); a breakdown with any cell between 1 and
`minCellSize - 1` comes back with all its cells `null`, so no hidden cell can be recovered by
subtraction; risk bands are also withheld when comparing them with severity would reveal a small number
of item-9 cases. Known limit: two requests whose periods differ slightly can be subtracted, so the
token is for Bienestar only. Set `WELLBEING_REPORT_TOKEN` (`openssl rand -hex 32`) to
enable it and share the token only with Bienestar.

## How to run

### Everything with Docker

```bash
./run.sh            # db + ml + backend (Docker) and the app in the browser
./run.sh phone      # same, Expo QR for a physical device; backend bound to the LAN
./run.sh obs        # also Prometheus + Grafana (http://localhost:3000)
./run.sh stop
```

Or by hand: `docker compose up -d --build --wait`, with `--profile observabilidad` for metrics and
`--profile piloto` for the HTTPS proxy (`DOMAIN=...`). Health: `curl localhost:8080/actuator/health`.
The db and ml services are internal only; the backend listens on 127.0.0.1 unless `BACKEND_BIND` says
otherwise. Secrets come from `.env` (not versioned); the compose file has dev-only defaults. See
`deploy/README.md` for the pilot (server size, backups, secret regeneration).

Environment variables: `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD`, `JWT_SECRET`,
`JWT_EXPIRATION_MINUTES` (60), `DATA_ENCRYPTION_KEY`, `ML_TIMEOUT_MS` (1500), `ML_ENABLED` (true),
`CONSENT_VERSION` (1.0), `WELLBEING_REPORT_TOKEN` (empty: reports off), `REPORT_MIN_CELL_SIZE` (5), `BACKEND_BIND` (127.0.0.1), `DOMAIN`, `GRAFANA_ADMIN_PASSWORD`.

### Parts individually

```bash
# ML service
cd ml-service && uv sync && uv run pytest && uv run uvicorn app.main:app --port 8000

# Backend (tests use Testcontainers, so Docker must be reachable)
cd backend && mvn test && mvn spring-boot:run   # needs DB_URL, DB_USER, DB_PASSWORD, DATA_ENCRYPTION_KEY

# App
cd app && npm install
npx expo start          # or: npm run web / npm run android
npm run typecheck && npm test
```

On an Android emulator use `EXPO_PUBLIC_API_URL=http://10.0.2.2:8080`; on a physical device use the
LAN IP of the host.

### Tests

| Part | Runner | Tests |
|---|---|---|
| Backend | JUnit 5 + Testcontainers | 54 |
| ML service | pytest | 37 |
| ML training | pytest | 5 |
| App | jest (jest-expo) | 73 |
| App E2E (web) | Playwright + Chromium (`npm run e2e:web`, 5 scenarios) | 46 checks |
| App E2E (device) | Maestro (`app/.maestro/`, 2 flows) | written, not yet executed |

## App

First run: Acceso -> Consentimiento -> Perfil (two screens) -> tabs **Inicio, Seguimiento,
Contenido, Ajustes**. High-risk results open the help resources first. The result screen shows
"Resultado de tamizaje, no diagnóstico" and the model estimate in a separate box. Seguimiento has
the history, the chart with reference lines at 10, 15 and 20, and the PDF export. Ajustes holds
consent revocation, reminders (local notifications, native only) and profile editing.

### Design system (`app/src/ui/`)

- **Tokens** (`tokens.ts`): cool-mist canvas, lagoon-teal primary, lavender for "supportive info" (ML estimate), warm plum for the care card (never red). PHQ-9 severity levels use five soft tints. Text/background pairs are >= 4.5:1; control borders use the `control` token (>= 3:1). Nunito with a system-font fallback; font scaling is never disabled.
- **Primitives**: `Screen`, `Text`, `Button`, `Card`, `Chip`/`Tag`, `Choice`, `Checkbox`, `ProgressBar`, `Field`, `Reveal`, `Pressable`, `Sunrise`, and `LoadingState`/`ErrorState`/`EmptyState`. Touch targets are at least 44 px.
- **Motion** (Reanimated): press scale, animated progress, staggered entrance, step slide in the questionnaire, light haptics. With "reduce motion" only fades remain; haptics are native-only.
- Reanimated 3 needs `react-native-reanimated/plugin` in `app/babel.config.js`; after changing it start with `npx expo start --clear`.

## Known limitations

- Synthetic data; model metrics are not evidence of clinical validity.
- PHQ-9 is a screening tool, not a diagnosis. Wellbeing contact requests are only stored
  (`PENDIENTE`); the Bienestar contact details still have to be validated before the pilot.
- Spanish wording of the PHQ-9, PSS-4 and the three MSPSS items must be fixed to validated versions.
- Score, severity and the high-risk flags stay in plain columns (needed for history and charts);
  only answers, profile and contact data are encrypted.
- CORS is open (`*`) and the compose file carries dev-only secrets: regenerate them for the pilot.
- No refresh tokens, password reset or login rate limiting. The SUS evaluation (RNF04) is pending.
