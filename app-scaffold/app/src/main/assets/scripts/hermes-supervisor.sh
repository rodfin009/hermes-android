#!/usr/bin/env bash
# In-Ubuntu supervisor (installed to /usr/local/bin/hermes-supervisor.sh).
# systemd is unavailable under PRoot, so this loop keeps the Hermes gateway
# (messaging + cron + API server on 127.0.0.1:8642) alive.
# 'hermes gateway run' is the documented foreground mode for Termux/Docker/WSL.
# API server is enabled via API_SERVER_* in ~/.hermes/.env (install-hermes.sh).
set -u
export HOME="${HOME:-/root}"
export PATH="$HOME/.local/bin:$HOME/.hermes/bin:/usr/local/bin:$PATH"
# UTF-8 mode يلغي فحوص locale عند إقلاع Python (الـlocale أصلاً
# C.UTF-8). لا PYTHONOPTIMIZE: يحذف asserts ويقلب __debug__ في كل
# مكتبات Gateway مقابل مكسب سرعة مهمل (مراجعة DeepSeek 2026-12-28).
# لا PYTHONDONTWRITEBYTECODE: بعد تحديث Hermes نحتاج كتابة .pyc مرة
# واحدة ثم تُقرأ من القرص في كل إقلاع لاحق.
export PYTHONUTF8=1
mkdir -p "$HOME/.hermes/logs"
# Rotate: keep the log bounded instead of growing forever.
if [ -f "$HOME/.hermes/logs/supervisor.log" ] && \
   [ "$(stat -c%s "$HOME/.hermes/logs/supervisor.log" 2>/dev/null || echo 0)" -gt 1048576 ]; then
  tail -c 262144 "$HOME/.hermes/logs/supervisor.log" > "$HOME/.hermes/logs/supervisor.log.tmp" \
    && mv "$HOME/.hermes/logs/supervisor.log.tmp" "$HOME/.hermes/logs/supervisor.log"
fi
exec >>"$HOME/.hermes/logs/supervisor.log" 2>&1
echo "BOOT_STAGE supervisor_start=$(date +%s%3N)"

child=""
watchdog=""

kill_child() {
  [ -z "$child" ] && return
  # Signal the whole process group (setsid below) so forked Python/MCP
  # children cannot keep port 8642 bound after stop.
  kill -TERM -- "-$child" 2>/dev/null || kill -TERM "$child" 2>/dev/null
  for _ in 1 2 3 4 5 6 7 8 9 10; do
    kill -0 "$child" 2>/dev/null || break
    sleep 0.2
  done
  kill -KILL -- "-$child" 2>/dev/null || kill -KILL "$child" 2>/dev/null
  child=""
}

# Real HTTP /health (zero-fork via bash /dev/tcp): a wedged Python
# event loop still accepts TCP, so connect-only checks miss hangs.
check_health() {
  (
    exec 3<>/dev/tcp/127.0.0.1/8642 || exit 1
    printf 'GET /health HTTP/1.0\r\nHost: 127.0.0.1\r\nConnection: close\r\n\r\n' >&3 || exit 1
    IFS= read -t 2 -r status <&3 || exit 1
    exec 3>&-
    [[ "$status" == *" 200 "* || "$status" == *" 204 "* ]]
  ) 2>/dev/null
}

stop() {
  echo "[$(date -Is)] supervisor stopping"
  [ -n "$watchdog" ] && kill "$watchdog" 2>/dev/null
  kill_child
  exit 0
}
trap stop TERM INT

# متصفح واحد مرئي داخل التطبيق: سجّل جسر MCP وعطّل أدوات المتصفح
# الثقيلة الأصلية (Chromium) حتى لا يرى النموذج متصفحين. بحث الويب يبقى.
# تسريع: إن كان الإعداد مطبقاً أصلاً لا نشغّل Python/YAML قبل Gateway.
CFG="$HOME/.hermes/config.yaml"
python3 - <<'PYEOF'
import os, sys
try:
    import yaml
except Exception as e:
    print('BOOT_STAGE config_migration_failed=no_yaml', e); sys.exit(1)
path = os.path.expanduser("~/.hermes/config.yaml")
data = {}
if os.path.exists(path):
    with open(path) as f:
        data = yaml.safe_load(f) or {}
mcp = data.setdefault("mcp_servers", {})
# Hide native headless browser tools from every model; do not delete them.
# The only browser exposed is our visible in-app WebView MCP tool.
mcp.pop("hermes_browser", None)
mcp["visible_browser"] = {
    "command": "python3",
    "args": ["/usr/local/bin/hermes-browser-mcp.py"],
    "enabled": True,
}
mcp["hermes_link"] = {
    "command": "python3",
    "args": ["/usr/local/bin/hermes-link-mcp.py"],
    "enabled": True,
}
for direct in ("github", "gitlab", "notion"):
    mcp.pop(direct, None)
agent = data.setdefault("agent", {})
disabled = agent.get("disabled_toolsets") or []
if isinstance(disabled, str):
    disabled = [disabled]
for name in ("browser", "browser_cdp", "computer_use"):
    if name not in disabled:
        disabled.append(name)
agent["disabled_toolsets"] = disabled
# API sessions expand the hermes-api-server composite and do not pass
# disabled_toolsets to AIAgent, so an explicit platform list is required
# to actually hide browser_* from the model-visible tool list.
visible_toolsets = [
    "web", "terminal", "file", "code_execution", "vision", "image_gen",
    "skills", "todo", "memory", "session_search", "connections",
    "delegation", "cronjob",
]
platforms = data.setdefault("platform_toolsets", {})
for platform in ("api_server", "cli", "cron"):
    platforms[platform] = list(visible_toolsets)
tools = data.setdefault("tools", {})
tool_search = tools.setdefault("tool_search", {})
tool_search["enabled"] = False
tool_search["defer"] = []
new_text = yaml.safe_dump(data, allow_unicode=True, sort_keys=False)
old_text = ""
if os.path.exists(path):
    with open(path) as f:
        old_text = f.read()
if new_text != old_text:
    with open(path, "w") as f:
        f.write(new_text)
# Fail closed: never start a gateway whose model-visible tool list was
# not verified to hide native browser tools and expose only ours.
assert mcp.get("visible_browser", {}).get("args") == ["/usr/local/bin/hermes-browser-mcp.py"]
assert os.path.exists(os.environ.get("HERMES_MCP_SCRIPT", "/usr/local/bin/hermes-browser-mcp.py"))
for platform in ("api_server", "cli", "cron"):
    assert platforms[platform] == visible_toolsets, platform
    assert not ({"browser", "browser_cdp", "computer_use", "hermes-api-server"} & set(platforms[platform]))
assert tool_search["enabled"] is False and tool_search["defer"] == []
gen = os.environ.get("HERMES_GATEWAY_GENERATION", "")
if gen:
    with open(os.path.expanduser("~/.hermes/gateway-generation"), "w") as f:
        f.write(gen + "\n")
print("BOOT_STAGE visible_browser_only=1 mcp_script=True generation=" + gen)
PYEOF
if [ $? -ne 0 ]; then echo "BOOT_STAGE config_migration_failed=1 gateway_not_started"; exit 1; fi
# Prove the actual model tool list with Hermes' own resolver/definitions.
# Fail closed: a gateway that would expose browser_* never starts.
HERMES_PY=""
for py in "$HOME/.hermes/bin/python" "$HOME/.hermes/venv/bin/python" \
          "$HOME/.local/share/uv/tools/hermes-agent/bin/python"; do
  [ -x "$py" ] && HERMES_PY="$py" && break
done
if [ -n "$HERMES_PY" ] && [ -f /usr/local/bin/hermes-tool-list-proof.py ]; then
  if ! "$HERMES_PY" /usr/local/bin/hermes-tool-list-proof.py; then
    echo "BOOT_STAGE model_tool_list_failed=1 gateway_not_started"; exit 1
  fi
else
  echo "BOOT_STAGE model_tool_list_skipped=no_hermes_python"
fi

backoff=1
while true; do
  echo "[$(date -Is)] starting: hermes gateway run"
  echo "BOOT_STAGE gateway_launch=$(date +%s%3N)"
  echo "BOOT_STAGE hermes_exec=$(date +%s%3N)"
  if command -v setsid >/dev/null 2>&1; then
    setsid hermes gateway run &
  else
    hermes gateway run &
  fi
  child=$!
  started=$SECONDS

  # One watchdog subprocess: logs health once, warns at 120s, and
  # restarts a gateway that was healthy then fails /health 6x (30s).
  # bash /dev/tcp instead of forking curl under PRoot.
  (
    fails=0
    announced=0
    t=0
    watch_started=$SECONDS
    while kill -0 "$child" 2>/dev/null; do
      if [ "$announced" = 1 ]; then sleep 5; t=$((t + 5)); else sleep 0.25; fi
      if check_health; then
        if [ "$announced" != 1 ]; then
          echo "[$(date -Is)] API server healthy on 127.0.0.1:8642"
          echo "BOOT_STAGE health_ready=$(date +%s%3N)"
          announced=1
        fi
        fails=0
      elif [ "$announced" = 1 ]; then
        fails=$((fails + 1))
        if [ "$fails" -ge 6 ]; then
          echo "[$(date -Is)] watchdog: /health failed 6x, restarting gateway"
          kill -TERM -- "-$child" 2>/dev/null || kill -TERM "$child" 2>/dev/null
          sleep 2
          kill -KILL -- "-$child" 2>/dev/null || kill -KILL "$child" 2>/dev/null
          break
        fi
      elif [ $((SECONDS - watch_started)) -ge 120 ] && [ "$announced" = 0 ]; then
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
  [ $((SECONDS - started)) -ge 60 ] && backoff=1
  echo "[$(date -Is)] gateway exited ($code), restarting in ${backoff}s"
  sleep "$backoff"
  [ "$backoff" -lt 30 ] && backoff=$((backoff * 2))
done
