# Wellbeing aggregate reports (RF14) + model retrain + env docs
Branch: feat/align-thesis. Delivery: ask-on-risk. Runners: mvn test (backend, Testcontainers), uv run pytest (ml).

## Specs
- S1: "los 3 primeros hazlos" — item 1: retrain the model with the 100 000-row dataset and deploy it to ml-service.
- S2: item 2: RF14 "Ofrecer a Bienestar reportes agregados y anónimos".
  - Assumption: backend endpoint `GET /api/reports/summary?from&to`, guarded by a shared token (`WELLBEING_REPORT_TOKEN`, header `X-Report-Token`), disabled when unset; no user roles or migration.
  - Assumption: only students with a current, non-revoked consent count; counts between 1 and min-cell-1 (default 5) are suppressed (null); fewer than min-cell students suppresses the whole breakdown.
- S3: item 3: document the new env vars. `.env*` files are permission-denied for the agent, so the block is handed to the user.

## Tasks
- T1 S1 inline — retrain on 100k (75 min), LR selected AUC 0.840 sens 0.749, version bumped to 1.1.0-synthetic, ml restarted, E2E 46/46, ml-service 37, ml 5. Status: done.
- T2 S2 inline — reports endpoint + tests + README. Risk: item 2. d6dff99 + def63f6; verifier recheck B1 PASS, B2 PASS; RDD assess medium, under_budget (not due). Status: done.
- T3 S3 inline — env block handed to user (agent cannot edit .env*). Status: done (user applies).

## Log
- L1 (2026-12-16): "los 3 primeros hazlos" (1 retrain, 2 RF14 reports, 3 .env.example vars).
- L2: independent verifier on d6dff99: B1 secondary suppression recoverable from visible totals (and item-9 via bands vs severity); B2 cells counted rows, not students. Fix: student unit (latest per student), whole-breakdown withholding, bands withheld on small item-9 difference; highRisk field dropped (equals riskBand.HIGH). Backend 54/54.
- L3: verifier recheck on def63f6: B1 PASS, B2 PASS, no new counter-examples.
