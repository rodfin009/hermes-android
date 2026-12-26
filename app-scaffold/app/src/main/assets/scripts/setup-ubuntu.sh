#!/usr/bin/env bash
# Runs INSIDE Ubuntu Base 24.04 ARM64 (via PRoot) on first install.
# Idempotent: safe to re-run after a failed/interrupted setup.
set -euo pipefail
export DEBIAN_FRONTEND=noninteractive
export HOME="${HOME:-/root}"

mkdir -p /var/lib/apt/lists/partial /var/cache/apt/archives/partial
apt-get -o DPkg::Lock::Timeout=600 update
apt-get -o DPkg::Lock::Timeout=600 install -y --no-install-recommends \
  ca-certificates curl wget git unzip xz-utils gnupg \
  libatomic1 \
  python3 python3-pip python3-venv \
  ripgrep ffmpeg jq procps psmisc \
  build-essential pkg-config

# Node.js 22 LTS (ARM64) — Ubuntu 24.04's distro Node (18) is too old for
# current Next.js (>=20.9). Pinned tarball from nodejs.org, checksum-verified.
NODE_VERSION="22.14.0"
need_node=1
if command -v node >/dev/null 2>&1; then
  major="$(node -p 'process.versions.node.split(".")[0]' 2>/dev/null || echo 0)"
  [ "${major:-0}" -ge 20 ] && need_node=0
fi
if [ "$need_node" = "1" ]; then
  case "$(uname -m)" in
    aarch64|arm64) node_arch="arm64" ;;
    x86_64)        node_arch="x64" ;;
    *) echo "unsupported arch: $(uname -m)" >&2; exit 1 ;;
  esac
  tarball="node-v${NODE_VERSION}-linux-${node_arch}.tar.xz"
  tmpdir="$(mktemp -d)"
  trap 'rm -rf "$tmpdir"' EXIT
  curl -fsSL "https://nodejs.org/dist/v${NODE_VERSION}/${tarball}" -o "$tmpdir/$tarball"
  curl -fsSL "https://nodejs.org/dist/v${NODE_VERSION}/SHASUMS256.txt" -o "$tmpdir/SHASUMS256.txt"
  (cd "$tmpdir" && grep " ${tarball}\$" SHASUMS256.txt | sha256sum -c -)
  tar -xJf "$tmpdir/$tarball" -C /usr/local --strip-components=1
  hash -r
fi
echo "node: $(node --version)  npm: $(npm --version)"

mkdir -p "$HOME/projects" "$HOME/.hermes/logs"
echo "setup-ubuntu: done"
