#!/usr/bin/env bash
# Smoke test inside Ubuntu: scaffold a minimal Next.js app (once) and serve
# it on 127.0.0.1:3000 so the Android Preview tab (WebView) can load it.
# PRoot notes: file-watching via inotify is unreliable -> polling watchers.
# Native SWC/Turbopack ARM64 binaries may fail under PRoot; if the dev
# server crashes, set NEXT_SMOKE_WEBPACK=1 to force the webpack bundler.
set -euo pipefail
export HOME="${HOME:-/root}"
export PATH="/usr/local/bin:$HOME/.local/bin:$PATH"
export NEXT_TELEMETRY_DISABLED=1
export WATCHPACK_POLLING=true
export CHOKIDAR_USEPOLLING=true

command -v node >/dev/null 2>&1 || { echo "node missing — run setup-ubuntu.sh first" >&2; exit 1; }
major="$(node -p 'process.versions.node.split(".")[0]')"
[ "$major" -ge 20 ] || { echo "node >=20 required, found $(node --version)" >&2; exit 1; }

mkdir -p "$HOME/projects"
cd "$HOME/projects"
if [ ! -d next-smoke ]; then
  CI=true npx --yes create-next-app@latest next-smoke \
    --ts --app --no-src-dir --use-npm --eslint --tailwind \
    --import-alias "@/*" --disable-git
fi
cd next-smoke
[ -d node_modules ] || npm install

echo "nextjs-smoke: serving http://127.0.0.1:3000"
if [ "${NEXT_SMOKE_WEBPACK:-0}" = "1" ]; then
  exec npm run dev -- --webpack --hostname 127.0.0.1 --port 3000
else
  exec npm run dev -- --hostname 127.0.0.1 --port 3000
fi
