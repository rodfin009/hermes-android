#!/usr/bin/env bash
# In-Ubuntu supervisor (installed to /usr/local/bin/hermes-supervisor.sh).
# systemd is unavailable under PRoot, so this loop keeps the Hermes
# gateway (messaging + cron + local API) alive and logs to ~/.hermes/logs.
set -u
mkdir -p "$HOME/.hermes/logs"
exec >>"$HOME/.hermes/logs/supervisor.log" 2>&1

while true; do
  echo "[$(date -Is)] starting hermes gateway"
  # TODO(research): confirm exact gateway command/flags + local API port.
  hermes gateway run || true
  echo "[$(date -Is)] gateway exited ($?), restarting in 5s"
  sleep 5
done
