#!/usr/bin/env bash
# Smoke test inside Ubuntu: scaffold a minimal Next.js app and serve it on
# localhost:3000 so the Android Preview tab (WebView) can load it.
# Known risk: native SWC/Turbopack binaries under PRoot/ARM64 — if the dev
# server crashes, retry with the webpack bundler flag for your Next version.
set -euo pipefail
cd /root/projects
if [ ! -d next-smoke ]; then
  npx --yes create-next-app@latest next-smoke --ts --app --no-src-dir \
    --use-npm --eslint --tailwind --import-alias "@/*"
fi
cd next-smoke
exec npm run dev -- --hostname 127.0.0.1 --port 3000
