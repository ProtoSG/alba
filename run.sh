#!/usr/bin/env bash
# Starts the full stack: PostgreSQL + ml-service + backend (Docker) and the Expo app.
#
# Usage:
#   ./run.sh          # services + app in the browser (web)
#   ./run.sh phone    # services + Expo QR for a physical device (same Wi-Fi); binds :8080 to the LAN
#   ./run.sh obs      # like web, plus Prometheus + Grafana (127.0.0.1:3000)
#   ./run.sh stop     # stop the Docker services
set -euo pipefail

cd "$(dirname "$0")"
MODE="${1:-web}"

if [[ "$MODE" == "stop" ]]; then
  docker compose --profile piloto --profile observabilidad down
  exit 0
fi

if [[ ! -f .env ]]; then
  cp .env.example .env
  echo "Created .env from .env.example"
fi

# Backend is published on 127.0.0.1 only, except for phone mode (LAN device access).
if [[ "$MODE" == "phone" ]]; then
  export BACKEND_BIND=0.0.0.0
fi

PROFILES=()
if [[ "$MODE" == "obs" ]]; then
  PROFILES=(--profile observabilidad)
fi

echo "Starting backend services (this builds images on the first run)..."
docker compose "${PROFILES[@]}" up -d --build --wait

echo "Services healthy: db, ml (internal), backend :8080"
if [[ "$MODE" == "obs" ]]; then
  echo "Grafana: http://localhost:3000 (user admin, password GRAFANA_ADMIN_PASSWORD)"
fi

cd app
if [[ ! -d node_modules ]]; then
  npm install
fi

case "$MODE" in
  web|obs)
    export EXPO_PUBLIC_API_URL="http://localhost:8080"
    exec npx expo start --web
    ;;
  phone)
    LAN_IP="$(ip route get 1.1.1.1 | awk '{for (i=1;i<=NF;i++) if ($i=="src") print $(i+1)}')"
    export EXPO_PUBLIC_API_URL="http://${LAN_IP}:8080"
    echo "App will call the API at ${EXPO_PUBLIC_API_URL}"
    exec npx expo start --lan
    ;;
  *)
    echo "Unknown mode: $MODE (use web | phone | obs | stop)" >&2
    exit 1
    ;;
esac
