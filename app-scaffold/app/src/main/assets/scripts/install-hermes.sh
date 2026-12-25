#!/usr/bin/env bash
# Installs Hermes Agent INSIDE Ubuntu as a normal Linux install.
# Official installer (Hermes docs, getting-started/installation):
#   curl -fsSL https://hermesagent.com/install.sh | bash
# We download to a file first so the app can log/hash it before running.
# TODO(release): pin a Hermes version and verify installer checksum
# before shipping; updates stay optional (hermes update + snapshot).
set -euo pipefail

if command -v hermes >/dev/null 2>&1; then
  echo "hermes already installed: $(hermes --version 2>/dev/null || echo unknown)"
  exit 0
fi

# Node (provided by Hermes PM) needs libatomic.so.1; install ahead of time
# because apt inside PRoot runs as fake root and must be tested on device.
if ! ldconfig -p 2>/dev/null | grep -q 'libatomic\.so\.1'; then
  apt-get update
  apt-get install -y libatomic1 curl ca-certificates git
fi

tmp="$(mktemp)"
trap 'rm -f "$tmp"' EXIT
curl -fsSL https://hermesagent.com/install.sh -o "$tmp"
bash "$tmp"

export PATH="$HOME/.local/bin:$HOME/.hermes/bin:$PATH"
hermes --version
