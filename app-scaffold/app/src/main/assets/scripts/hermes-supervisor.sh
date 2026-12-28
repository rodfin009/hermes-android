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
# Rotate: keep the log bounded instead of growing forever.
if [ -f "$HOME/.hermes/logs/supervisor.log" ] && \
   [ "$(stat -c%s "$HOME/.hermes/logs/supervisor.log" 2>/dev/null || echo 0)" -gt 1048576 ]; then
  tail -c 262144 "$HOME/.hermes/logs/supervisor.log" > "$HOME/.hermes/logs/supervisor.log.tmp" \
    && mv "$HOME/.hermes/logs/supervisor.log.tmp" "$HOME/.hermes/logs/supervisor.log"
fi
exec >>"$HOME/.hermes/logs/supervisor.log" 2>&1

child=""
watchdog=""

kill_child() {
  [ -z "$child" ] && return
  kill -TERM "$child" 2>/dev/null
  for _ in 1 2 3 4 5 6 7 8 9 10; do
    kill -0 "$child" 2>/dev/null || break
    sleep 0.2
  done
  kill -KILL "$child" 2>/dev/null
  child=""
}

stop() {
  echo "[$(date -Is)] supervisor stopping"
  [ -n "$watchdog" ] && kill "$watchdog" 2>/dev/null
  kill_child
  exit 0
}
trap stop TERM INT

backoff=5
while true; do
  echo "[$(date -Is)] starting: hermes gateway run"
  hermes gateway run &
  child=$!
  started=$SECONDS

  # One watchdog subprocess: logs health once, warns at 120s, and
  # restarts a gateway that was healthy then fails /health 6x (30s).
  # bash /dev/tcp instead of forking curl under PRoot.
  (
    fails=0
    announced=0
    t=0
    while kill -0 "$child" 2>/dev/null; do
      sleep 5
      t=$((t + 5))
      if (exec 3<>/dev/tcp/127.0.0.1/8642) 2>/dev/null; then
        if [ "$announced" != 1 ]; then
          echo "[$(date -Is)] API server healthy on 127.0.0.1:8642"
          announced=1
        fi
        fails=0
      elif [ "$announced" = 1 ]; then
        fails=$((fails + 1))
        if [ "$fails" -ge 6 ]; then
          echo "[$(date -Is)] watchdog: /health failed 6x, restarting gateway"
          kill -TERM "$child" 2>/dev/null
          sleep 2
          kill -KILL "$child" 2>/dev/null
          break
        fi
      elif [ "$t" -ge 120 ] && [ "$announced" = 0 ]; then
        echo "[$(date -Is)] WARNING: /health not answering after 120s"
        announced=2
      fi
    done
  ) &
  watchdog=$!

  wait "$child"
  code=$?
  kill "$watchdog" 2>/dev/null
  wait "$watchdog" 2>/dev/null || true
  child=""
  watchdog=""

  # Healthy for a minute => reset backoff so a later crash restarts fast.
  [ $((SECONDS - started)) -ge 60 ] && backoff=5
  echo "[$(date -Is)] gateway exited ($code), restarting in ${backoff}s"
  sleep "$backoff"
  [ "$backoff" -lt 60 ] && backoff=$((backoff * 2))
done
