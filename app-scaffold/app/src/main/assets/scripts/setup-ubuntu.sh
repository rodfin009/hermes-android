#!/usr/bin/env bash
# Runs INSIDE the Ubuntu rootfs (via PRoot) on first install.
# Idempotent: safe to re-run after a failed/interrupted setup.
set -euo pipefail
export DEBIAN_FRONTEND=noninteractive

apt-get update
apt-get install -y --no-install-recommends \
  ca-certificates curl wget git unzip xz-utils \
  python3 python3-pip python3-venv \
  ripgrep ffmpeg jq procps psmisc \
  build-essential pkg-config

# Node.js LTS (ARM64) — pin the major version; verify against NodeSource
# or use the distro package if it is new enough for current Next.js.
# TODO(research): choose Node source + pinned version, verify checksum.
if ! command -v node >/dev/null 2>&1; then
  echo "TODO: install Node.js LTS ARM64 (pinned) here" >&2
fi

mkdir -p /root/projects /root/.hermes
echo "setup-ubuntu: done"
