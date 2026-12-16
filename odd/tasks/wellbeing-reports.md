# Wellbeing aggregate reports (RF14) + model retrain + env docs
Branch: feat/align-thesis. Delivery: ask-on-risk. Runners: mvn test (backend, Testcontainers), uv run pytest (ml).

## Specs
- S1: "los 3 primeros hazlos" — item 1: retrain the model with the 100 000-row dataset and deploy it to ml-service.
- S2: item 2: RF14 "Ofrecer a Bienestar reportes agregados y anónimos".
  - Assumption: backend endpoint `GET /api/reports/summary?from&to`, guarded by a shared token (`WELLBEING_REPORT_TOKEN`, header `X-Report-Token`), disabled when unset; no user roles or migration.
  - Assumption: only students with a current, non-revoked consent count; counts between 1 and min-cell-1 (default 5) are suppressed (null); fewer than min-cell students suppresses the whole breakdown.
- S3: item 3: document the new env vars. `.env*` files are permission-denied for the agent, so the block is handed to the user.

## Tasks
- T1 S1 inline — retrain + deploy model, update metadata/docs. Status: running.
- T2 S2 inline — reports endpoint + tests + README. Risk: item 2 (new unauthenticated-by-JWT route). Status: in progress.
- T3 S3 inline — hand env block to user. Status: pending.

## Log
- L1 (2026-12-16): "los 3 primeros hazlos" (1 retrain, 2 RF14 reports, 3 .env.example vars).
