#!/usr/bin/env bash
# Installs Hermes Agent INSIDE Ubuntu as a normal Linux install, then
# enables its OpenAI-compatible API server on 127.0.0.1:8642 for the app UI.
# Official installer: curl -fsSL https://hermesagent.com/install.sh | bash
# (downloaded to a file first so the app can log/hash it before running).
# API server config per https://hermesagent.com/docs/user-guide/features/api-server
# TODO(release): pin a Hermes version; updates stay optional (hermes update).
set -euo pipefail
export DEBIAN_FRONTEND=noninteractive
export HOME="${HOME:-/root}"
export PATH="$HOME/.local/bin:$HOME/.hermes/bin:/usr/local/bin:$PATH"

# Prerequisites: Node (Hermes PM) needs libatomic.so.1; installer needs
# curl + CA certs + git. Install unconditionally (apt is a no-op if present).
mkdir -p /var/lib/apt/lists/partial /var/cache/apt/archives/partial
apt-get -o DPkg::Lock::Timeout=600 update
apt-get -o DPkg::Lock::Timeout=600 install -y --no-install-recommends libatomic1 curl ca-certificates git

if command -v hermes >/dev/null 2>&1; then
  echo "hermes already installed: $(hermes --version 2>/dev/null || echo unknown)"
else
  tmp="$(mktemp)"
  trap 'rm -f "$tmp"' EXIT
  curl -fsSL https://hermesagent.com/install.sh -o "$tmp"
  # The official installer can fail at its final "app products or command
  # publication" step inside PRoot even when Hermes itself installed fine.
  # Tolerate that: success is decided by `hermes --version` below.
  bash "$tmp" || echo "official installer exited non-zero; verifying hermes binary..."
  hash -r
fi
command -v hermes >/dev/null 2>&1 || { echo "hermes not on PATH after install" >&2; exit 1; }
hermes --version

# تجميع bytecode مسبقاً بنفس PYTHONOPTIMIZE=1 الذي يستخدمه المشرف،
# فلا يدفع أول إقلاع Gateway كلفة ترجمة مئات الوحدات تحت PRoot.
# فشله لا يوقف التثبيت (سيُترجم عند أول تشغيل كالمعتاد).
hermes_bin="$(command -v hermes)"
hermes_home="$(dirname "$(dirname "$hermes_bin")")"
for py in "$hermes_home/bin/python" "$HOME/.hermes/venv/bin/python" \
          "$HOME/.local/share/uv/tools/hermes-agent/bin/python" python3; do
  if [ -x "$py" ] || command -v "$py" >/dev/null 2>&1; then
    site_pkgs="$("$py" -c 'import sysconfig; print(sysconfig.get_paths()["purelib"])' 2>/dev/null || true)"
    echo "precompiling Hermes bytecode with $py (PYTHONOPTIMIZE=1): $site_pkgs"
    if [ -n "$site_pkgs" ] && [ -d "$site_pkgs" ]; then
      PYTHONOPTIMIZE=1 "$py" -m compileall -q "$site_pkgs" 2>/dev/null \
        && echo "precompile done" || echo "precompile skipped/partial (non-fatal)"
    fi
    break
  fi
done

# --- API server: ~/.hermes/.env (idempotent; never overwrite an existing key)
mkdir -p "$HOME/.hermes/logs"
env_file="$HOME/.hermes/.env"
touch "$env_file"
chmod 600 "$env_file"
set_env() { # key value — replace or append
  if grep -q "^$1=" "$env_file"; then
    sed -i "s|^$1=.*|$1=$2|" "$env_file"
  else
    echo "$1=$2" >> "$env_file"
  fi
}
set_env API_SERVER_ENABLED true
set_env API_SERVER_HOST 127.0.0.1
set_env API_SERVER_PORT 8642
if ! grep -q '^API_SERVER_KEY=.\+' "$env_file"; then
  # Required even on loopback: the API exposes the full toolset incl. terminal.
  key="$(head -c 32 /dev/urandom | od -An -tx1 | tr -d ' \n')"
  set_env API_SERVER_KEY "$key"
  echo "generated API_SERVER_KEY in $env_file (app reads it from there)"
fi
echo "install-hermes: done (API server on 127.0.0.1:8642 via 'hermes gateway run')"
