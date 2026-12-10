#!/usr/bin/env bash
set -euo pipefail
APK="${1:?usage: verify-apk-no-secrets.sh path/to/app.apk}"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
unzip -qq "$APK" -d "$TMP"
if grep -R -a -q -E 'x-cg-pro-api-key|COINGECKO_API_KEY|HELIUS_API_KEY|helius-rpc.com/\?api-key=|api-key=[A-Za-z0-9_-]{20,}' "$TMP" 2>/dev/null; then
  echo 'APK contains a forbidden API-key-shaped value; match content is intentionally not printed' >&2
  exit 1
fi
echo 'APK secret scan passed'
