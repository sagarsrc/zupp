#!/usr/bin/env bash
# Exports the full Zupp configuration from a connected Android device via Zupp's shell-only
# config export API (ConfigExportReceiver -> ConfigBackup.encode, protected by DUMP permission)
# and writes:
#   configs/latest.json
#   configs/archive/zupp-<versionName>.json
#
# No UI automation, no root, no debuggable build: the receiver writes the same typed JSON as
# Settings -> Backup & restore -> Save configuration to the app's external files dir, which
# adb pulls, validates and cleans up.
#
# Usage:
#   ./scripts/save-config.sh [--serial <adb-serial>] [--out <dir>]
#
# Serial resolution order: --serial > $ANDROID_SERIAL > first Wi-Fi (host:port) adb device >
# first connected adb device. No IP addresses or ports are hardcoded or written to repo files.
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
OUT_DIR="$ROOT/configs"
SERIAL="${ANDROID_SERIAL:-}"

while [[ $# -gt 0 ]]; do
  case "$1" in
    --serial) SERIAL="$2"; shift 2 ;;
    --out) OUT_DIR="$2"; shift 2 ;;
    *) echo "Unknown arg: $1" >&2; exit 2 ;;
  esac
done

ADB="${ADB:-$HOME/Library/Android/sdk/platform-tools/adb}"
[[ -x "$ADB" ]] || ADB="$(command -v adb || true)"
[[ -n "$ADB" ]] || { echo "adb not found (set ADB=/path/to/adb)" >&2; exit 1; }

if [[ -z "$SERIAL" ]]; then
  SERIAL="$("$ADB" devices | awk 'NR>1 && $2=="device" && $1 ~ /:/ {print $1; exit}')"
fi
if [[ -z "$SERIAL" ]]; then
  SERIAL="$("$ADB" devices | awk 'NR>1 && $2=="device" {print $1; exit}')"
fi
[[ -n "$SERIAL" ]] || { echo "No adb device connected (connect Wi-Fi adb or pass --serial)" >&2; exit 1; }

A=("$ADB" -s "$SERIAL")
PKG="com.zupp.gestures"
ACTION="com.zupp.gestures.action.EXPORT_CONFIG"
RECEIVER="$PKG/.ConfigExportReceiver"
PHONE_FILE="/sdcard/Android/data/$PKG/files/zupp-config-export.json"

TMP_DIR="$(mktemp -d "${TMPDIR:-/tmp}/zupp-savecfg.XXXXXX")"
cleanup() {
  "${A[@]}" shell rm -f "$PHONE_FILE" "$PHONE_FILE.tmp" >/dev/null 2>&1 || true
  rm -rf "$TMP_DIR"
}
trap cleanup EXIT

echo "[save-config] Using adb device serial: $SERIAL"

# Remove any stale export so existence proves the broadcast just produced it.
"${A[@]}" shell rm -f "$PHONE_FILE" "$PHONE_FILE.tmp" >/dev/null 2>&1 || true

EXPORTED=0
for attempt in 1 2 3; do
  "${A[@]}" shell am broadcast -a "$ACTION" -n "$RECEIVER" >/dev/null 2>&1 || true
  for _ in $(seq 1 20); do
    if "${A[@]}" shell test -s "$PHONE_FILE" >/dev/null 2>&1; then
      EXPORTED=1
      break
    fi
    sleep 0.25
  done
  [[ "$EXPORTED" -eq 1 ]] && break
done
[[ "$EXPORTED" -eq 1 ]] || {
  echo "Config export API did not produce $PHONE_FILE (is the latest Zupp APK installed?)" >&2
  exit 1
}

"${A[@]}" pull "$PHONE_FILE" "$TMP_DIR/exported.json" >/dev/null
"${A[@]}" shell rm -f "$PHONE_FILE" "$PHONE_FILE.tmp" >/dev/null 2>&1 || true

VERSION_NAME="$(sed -n 's/.*versionName = "\([^"]*\)".*/\1/p' "$ROOT/app/build.gradle.kts" | head -1)"
[[ -n "$VERSION_NAME" ]] || { echo "Could not read versionName from app/build.gradle.kts" >&2; exit 1; }

mkdir -p "$OUT_DIR" "$OUT_DIR/archive"
python3 - "$TMP_DIR/exported.json" "$OUT_DIR/latest.json" "$OUT_DIR/archive/zupp-${VERSION_NAME}.json" <<'PY'
import json, re, sys, time
src, latest, archived = sys.argv[1], sys.argv[2], sys.argv[3]
raw = open(src, encoding="utf-8").read()
obj = json.loads(raw)
if obj.get("format") != "zupp-backup" or obj.get("version") != 1:
    raise SystemExit("Invalid zupp backup format/version")
# exportedAtMs must be from the last 5 minutes (never an old backup file).
exported_ms = obj.get("exportedAtMs") or 0
if abs(time.time() * 1000 - exported_ms) > 5 * 60 * 1000:
    raise SystemExit(f"Backup exportedAtMs is stale: {exported_ms}")
data = obj.get("data")
if not isinstance(data, dict) or len(data) < 25:
    raise SystemExit(f"Backup has suspiciously few keys: {len(data) if isinstance(data, dict) else None}")
if re.search(r"\b(?:\d{1,3}\.){3}\d{1,3}\b", raw):
    raise SystemExit("Refusing to write config containing an IPv4 address")
if "ghp_" in raw or "gho_" in raw or "android_id" in raw:
    raise SystemExit("Refusing to write config containing serial/token-like string")
normalized = json.dumps(obj, indent=2, ensure_ascii=False) + "\n"
open(latest, "w", encoding="utf-8").write(normalized)
open(archived, "w", encoding="utf-8").write(normalized)
print(f"[save-config] Wrote {len(data)} preference entries -> {latest}")
print(f"[save-config] Archived release snapshot -> {archived}")
PY
