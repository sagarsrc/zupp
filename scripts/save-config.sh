#!/usr/bin/env bash
# Exports the full Zupp configuration from a connected Android device via Zupp's official
# Settings -> Backup & restore -> Save configuration flow (ConfigBackup.exportTo) and writes:
#   configs/latest.json
#   configs/archive/zupp-<versionName>.json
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
ACT="$PKG/.MainActivity"

TMP_DIR="$(mktemp -d "${TMPDIR:-/tmp}/zupp-savecfg.XXXXXX")"
ORIG_TIMEOUT="$("${A[@]}" shell settings get system screen_off_timeout 2>/dev/null | tr -d '\r' || echo 60000)"
BEFORE_LS="$TMP_DIR/before_ls.txt"
CREATED_PHONE_FILE=""

cleanup() {
  "${A[@]}" shell settings put system screen_off_timeout "${ORIG_TIMEOUT:-60000}" >/dev/null 2>&1 || true
  "${A[@]}" shell rm -f /sdcard/zupp_cfg_ui.xml >/dev/null 2>&1 || true
  if [[ -n "$CREATED_PHONE_FILE" ]]; then
    "${A[@]}" shell rm -f "$CREATED_PHONE_FILE" >/dev/null 2>&1 || true
  fi
  rm -rf "$TMP_DIR"
}
trap cleanup EXIT

"${A[@]}" shell settings put system screen_off_timeout 180000 >/dev/null 2>&1 || true

ui_dump() {
  local attempt out
  for attempt in 1 2 3; do
    "${A[@]}" shell uiautomator dump /sdcard/zupp_cfg_ui.xml >/dev/null 2>&1 || true
    "${A[@]}" exec-out cat /sdcard/zupp_cfg_ui.xml > "$TMP_DIR/ui.xml" 2>/dev/null || true
    if python3 -c "import xml.etree.ElementTree as ET; ET.parse('$TMP_DIR/ui.xml')" >/dev/null 2>&1; then
      return 0
    fi
    sleep 1
  done
  return 1
}

# usage: ui_tap --text "Label" | --desc "Desc" | --contains "Substr" | --id "android:id/..."
ui_tap() {
  ui_dump || { echo "uiautomator dump failed" >&2; return 1; }
  python3 - "$TMP_DIR/ui.xml" "$@" <<'PY'
import re, sys, xml.etree.ElementTree as ET
path = sys.argv[1]
mode, needle = sys.argv[2], sys.argv[3]
root = ET.parse(path).getroot()
for node in root.iter("node"):
    text = node.attrib.get("text", "")
    desc = node.attrib.get("content-desc", "")
    rid = node.attrib.get("resource-id", "")
    hit = (
        (mode == "--text" and text == needle) or
        (mode == "--desc" and desc == needle) or
        (mode == "--contains" and (needle in text or needle in desc)) or
        (mode == "--id" and rid == needle)
    )
    if hit:
        m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", node.attrib.get("bounds", ""))
        if m:
            x1, y1, x2, y2 = map(int, m.groups())
            print((x1 + x2) // 2, (y1 + y2) // 2)
            sys.exit(0)
sys.exit(3)
PY
}

tap_and_run() {
  local coords x y
  coords="$(ui_tap "$@")" || { echo "UI node not found: $* " >&2; return 1; }
  x="${coords% *}"; y="${coords#* }"
  "${A[@]}" shell input tap "$x" "$y"
}

wait_for_text() {
  local needle="$1" i
  for i in $(seq 1 20); do
    if ui_dump && python3 - "$TMP_DIR/ui.xml" "$needle" <<'PY'
import sys, xml.etree.ElementTree as ET
needle = sys.argv[2]
for n in ET.parse(sys.argv[1]).getroot().iter("node"):
    if needle in (n.attrib.get("text", "") + " " + n.attrib.get("content-desc", "")):
        sys.exit(0)
sys.exit(1)
PY
    then
      return 0
    fi
    sleep 0.5
  done
  return 1
}

echo "[save-config] Using adb device serial: $SERIAL"

# Wake, dismiss non-secure keyguard, force-stop and start Zupp fresh on Home.
"${A[@]}" shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1 || true
"${A[@]}" shell wm dismiss-keyguard >/dev/null 2>&1 || true
"${A[@]}" shell am force-stop "$PKG"
"${A[@]}" shell am start -n "$ACT" >/dev/null
sleep 2

# MainActivity can restore Zupp Settings (or nested gesture detail) via rememberSaveable —
# Back out until the Home gear is present.
for backStep in 1 2 3 4; do
  if ui_dump && grep -q 'content-desc="Zupp settings"' "$TMP_DIR/ui.xml"; then
    break
  fi
  if ! tap_and_run --desc "Back"; then
    "${A[@]}" shell input keyevent KEYCODE_BACK || true
  fi
  sleep 1.5
done

# Open Zupp Settings via the Home gear ("Zupp settings") — retry until Settings opens.
SETTINGS_OPEN=0
for attempt in 1 2 3; do
  tap_and_run --desc "Zupp settings" || tap_and_run --desc "Settings" || true
  sleep 1.5
  if ui_dump && grep -q 'text="Gestures &amp; inputs"' "$TMP_DIR/ui.xml"; then
    SETTINGS_OPEN=1
    break
  fi
done
[[ "$SETTINGS_OPEN" -eq 1 ]] || { echo "Zupp Settings did not open" >&2; exit 1; }

# Scroll Settings until Backup & restore "Save configuration" row is visible and settled.
FOUND_SAVE=0
for i in 1 2 3 4 5 6 7 8; do
  if ui_dump && grep -q 'text="Save configuration"' "$TMP_DIR/ui.xml"; then
    sleep 1
    if ui_dump && grep -q 'text="Save configuration"' "$TMP_DIR/ui.xml"; then
      FOUND_SAVE=1
      break
    fi
  fi
  "${A[@]}" shell input swipe 540 1750 540 650 280
  sleep 0.8
done
[[ "$FOUND_SAVE" -eq 1 ]] || { echo "Could not find 'Save configuration' in Zupp Settings" >&2; exit 1; }

# Snapshot existing Downloads files so we NEVER delete a pre-existing user file.
"${A[@]}" shell ls /sdcard/Download/ | tr -d '\r' > "$BEFORE_LS" 2>/dev/null || true
START_EPOCH="$("${A[@]}" shell date +%s | tr -d '\r')"

# Tap "Save configuration" until DocumentsUI CreateDocument actually opens (focus check + retry).
SAF_OPEN=0
for attempt in 1 2 3; do
  tap_and_run --text "Save configuration" || true
  for i in 1 2 3 4 5 6 7 8; do
    sleep 0.5
    if "${A[@]}" shell dumpsys window 2>/dev/null | grep -q "mCurrentFocus=.*documentsui"; then
      SAF_OPEN=1
      break
    fi
  done
  [[ "$SAF_OPEN" -eq 1 ]] && break
done
[[ "$SAF_OPEN" -eq 1 ]] || { echo "DocumentsUI Save dialog did not open" >&2; exit 1; }

# Read intended filename from the EditText ONLY (not the recent-files TextView list!).
INTENDED_NAME="$(ui_dump && python3 - "$TMP_DIR/ui.xml" <<'PY'
import sys, xml.etree.ElementTree as ET
for n in ET.parse(sys.argv[1]).getroot().iter("node"):
    cls = n.attrib.get("class", "")
    rid = n.attrib.get("resource-id", "")
    t = n.attrib.get("text", "").strip()
    if cls.endswith("EditText") and rid == "android:id/title" and t.endswith(".json"):
        print(t)
        break
PY
)"
[[ -n "${INTENDED_NAME:-}" ]] || { echo "Could not read filename EditText from DocumentsUI" >&2; exit 1; }

# Tap SAVE until DocumentsUI closes and Zupp MainActivity is focused again (or Replace handled).
SAVED=0
for attempt in 1 2 3; do
  if ! tap_and_run --text "SAVE"; then
    tap_and_run --id "android:id/button1" || true
  fi
  for i in $(seq 1 12); do
    sleep 0.5
    FOCUS="$("${A[@]}" shell dumpsys window 2>/dev/null | grep mCurrentFocus | tr -d '\r')"
    if echo "$FOCUS" | grep -q "$PKG"; then
      SAVED=1
      break
    fi
    # Handle replace confirmation if filename already existed.
    if ui_dump && grep -q 'text="Replace"' "$TMP_DIR/ui.xml"; then
      tap_and_run --text "REPLACE" || tap_and_run --text "Replace" || true
    fi
  done
  [[ "$SAVED" -eq 1 ]] && break
done
[[ "$SAVED" -eq 1 ]] || { echo "DocumentsUI did not return to Zupp after SAVE" >&2; exit 1; }

PHONE_FILE="/sdcard/Download/${INTENDED_NAME}"
FILE_MTIME="$("${A[@]}" shell stat -c '%Y' "$PHONE_FILE" 2>/dev/null | tr -d '\r' || echo 0)"
if [[ -z "$FILE_MTIME" || "$FILE_MTIME" -lt "$START_EPOCH" ]]; then
  echo "Exported file was not written during this run (mtime=$FILE_MTIME < start=$START_EPOCH)" >&2
  exit 1
fi

# Clean up exported phone file on exit (created by this run; never pre-existing files).
CREATED_PHONE_FILE="$PHONE_FILE"

"${A[@]}" pull "$PHONE_FILE" "$TMP_DIR/exported.json" >/dev/null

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

# Return cleanly from Zupp Settings to Zupp Home.
"${A[@]}" shell input keyevent KEYCODE_HOME >/dev/null 2>&1 || true
