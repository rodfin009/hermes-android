#!/usr/bin/env bash
# In-Ubuntu supervisor (installed to /usr/local/bin/hermes-supervisor.sh).
# systemd is unavailable under PRoot, so this loop keeps the Hermes gateway
# (messaging + cron + API server on 127.0.0.1:8642) alive.
# 'hermes gateway run' is the documented foreground mode for Termux/Docker/WSL.
# API server is enabled via API_SERVER_* in ~/.hermes/.env (install-hermes.sh).
set -u
export HOME="${HOME:-/root}"
export PATH="$HOME/.local/bin:$HOME/.hermes/bin:/usr/local/bin:$PATH"
mkdir -p "$HOME/.hermes/logs"
exec >>"$HOME/.hermes/logs/supervisor.log" 2>&1

child=""
stop() {
  echo "[$(date -Is)] supervisor stopping"
  [ -n "$child" ] && kill -TERM "$child" 2>/dev/null
  exit 0
}
trap stop TERM INT

backoff=5
while true; do
  echo "[$(date -Is)] starting: hermes gateway run"
  hermes gateway run &
  child=$!
  # Liveness probe (public /health route) once the API server is up.
  # bash /dev/tcp instead of forking curl every 2s under PRoot.
  ( for _ in $(seq 1 120); do
      sleep 1
      if (exec 3<>/dev/tcp/127.0.0.1/8642) 2>/dev/null; then
        echo "[$(date -Is)] API server healthy on 127.0.0.1:8642"
        exit 0
      fi
    done
    echo "[$(date -Is)] WARNING: /health not answering after 120s" ) &
  started=$SECONDS
  wait "$child"
  code=$?
  # A gateway that stayed up a minute was healthy: reset backoff so a
  # later crash restarts fast instead of waiting out an old 60s cap.
  [ $((SECONDS - started)) -ge 60 ] && backoff=5
  echo "[$(date -Is)] gateway exited ($code), restarting in ${backoff}s"
  sleep "$backoff"
  [ "$backoff" -lt 60 ] && backoff=$((backoff * 2))
done
