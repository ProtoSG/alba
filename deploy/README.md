# Deployment

All commands run from the repository root. Secrets live in `.env` (not versioned); every variable has a dev-only default in `docker-compose.yml`.

## Profiles

| Goal | Command |
|---|---|
| Core stack (db, ml, backend on 127.0.0.1:8080) | `docker compose up -d --build --wait` |
| Pilot with HTTPS proxy (ports 80/443, `DOMAIN` in `.env`) | `docker compose --profile piloto up -d --build --wait` |
| Metrics (Prometheus, Grafana on 127.0.0.1:3000) | `docker compose --profile observabilidad up -d --build --wait` |
| Both | `docker compose --profile piloto --profile observabilidad up -d --build --wait` |

`./run.sh [web|phone|obs|stop]` wraps the development flow (`phone` publishes :8080 on the LAN, `obs` adds the observability profile).

Only the proxy publishes ports to the internet. `db` and `ml` live on the internal network only; Caddy answers 404 for `/actuator/*`.

## Pilot server

Minimum: 2 vCPU, 4 GB RAM, 30 GB disk.

Before the pilot, regenerate every secret in `.env`: `POSTGRES_PASSWORD`, `JWT_SECRET` (`openssl rand -base64 48`), `DATA_ENCRYPTION_KEY` (`openssl rand -base64 32`), `GRAFANA_ADMIN_PASSWORD`. Changing `DATA_ENCRYPTION_KEY` makes existing encrypted data unreadable.

## Updates

1. Back up the database:
   `docker compose exec -T db sh -c 'pg_dump -U "$POSTGRES_USER" "$POSTGRES_DB"' > backup-$(date +%F).sql`
2. Tag the release in Git: `git tag -a vX.Y.Z -m "release vX.Y.Z"`.
3. Rebuild and restart: `docker compose --profile piloto up -d --build --wait`.

Restore: `docker compose exec -T db sh -c 'psql -U "$POSTGRES_USER" "$POSTGRES_DB"' < backup-YYYY-MM-DD.sql`.
