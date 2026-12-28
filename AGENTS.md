# AGENTS.md — Zupp (gesture launcher)

Guidance for coding agents working on this repo.

## What this is

**Zupp** is an Android 17 (API 37) home-screen launcher focused on gestures (13 Nova-style home
gestures + 4 extra inputs → actions) with a stock-launcher baseline (Groups pane, Home panes, folders,
A–Z App Drawer with dynamic Top apps, search, personalization).

- Package: `com.zupp.gestures`
- Repo: `git@github.com:sagarsrc/zupp.git` (SSH key `~/.ssh/id_ed25519_sagarsrc`, account **sagarsrc**)
- Device: **Pixel 10** (`frankel`, Android 17 / SDK 37, 1080×2424 @ 420dpi)
- Docs: `docs/experiments/001-zupp-gesture-launcher/` (`plans/`, `findings/`, `checkpoints/`),
  `docs/contract-notes/`, `docs/ux-audit/`, `docs/launcher-baseline/`, `README.md`

### Hard rules from the user

- Never use other git/gh accounts. Push only as **sagarsrc** (SSH remote; for `gh` API calls use
  `GH_TOKEN=$(gh auth token -u sagarsrc)` and `--repo sagarsrc/zupp`).
- All commits **and tags are SSH-signed** with `~/.ssh/id_ed25519_sagarsrc` (`commit.gpgsign=true`,
  `tag.gpgsign=true`, `gpg.format=ssh`, `allowedSignersFile=~/.ssh/allowed_signers_sagarsrc`).
- Do not add a real IP address, port or device serial to committed docs/notes — use placeholders
  like `<phone-tailscale-ip>`, `<mac-tailscale-ip>`, `<port>`.
- No emulator. Test on the connected Pixel 10 via adb.
- No widgets unless explicitly asked. No Google News/Discover. Logo is identity only.
- Pitch-black background, minimal UI (gear icon only), Home pane stays decluttered.
- Never commit real tokens/keystores; release APK uses the local debug keystore for now.

## Build / test

```bash
cd ~/work/zupp
export JAVA_HOME=/opt/homebrew/opt/openjdk@21 ANDROID_HOME=$HOME/Library/Android/sdk
GRADLE=~/.gradle/wrapper/dists/gradle-9.9.4-bin/cz5288b31tb0e8cpplasp7z5l/gradle-9.9.4/bin/gradle
$GRADLE :app:assembleRelease :app:testDebugUnitTest :app:lintDebug --console=plain
```

- APK: `app/build/outputs/apk/release/app-release.apk` (R8 release, ~2.9 MB).
- Unit tests: `GestureEngineTest`, `ActionCodecTest`, `DefaultBindingsTest`, `ModelContractTest`,
  `AppRankingTest`, `BankingAppsTest`, `ConfigBackupCodecTest` (+ others under `app/src/test`).
- Bump `versionCode` + `versionName` in `app/build.gradle.kts` for every user-visible release and
  verify `output-metadata.json` shows the new values (v1.0.9 once shipped with stale 1.0.8 metadata).

## Device install (USB or Wi-Fi adb)

```bash
ADB=~/Library/Android/sdk/platform-tools/adb
$ADB install -r app/build/outputs/apk/release/app-release.apk
$ADB shell pm grant com.zupp.gestures android.permission.WRITE_SECURE_SETTINGS  # optional, enables auto-restore
$ADB shell cmd role add-role-holder --user 0 android.app.role.HOME com.zupp.gestures
$ADB shell am force-stop com.zupp.gestures && $ADB shell am start -n com.zupp.gestures/.MainActivity
```

- On a fresh install, also grant `WRITE_SECURE_SETTINGS` so Zupp can auto-restore its Accessibility
  service after updates/force-stops and auto-pause it for banking/payment apps.
- Wi-Fi debugging: `adb connect <phone-ip>:<port>` (port changes each time Wireless debugging is
  toggled; re-discover with `dns-sd` or `adb connect <phone-tailscale-ip>:<port>` over Tailscale).

### Hack: send an APK update over Tailscale when Wireless debugging is off

When the phone is on the same **Tailscale** tailnet but Wireless debugging is off (no adb port open)
and Taildrop (`tailscale file cp … pixel-10:`) times out, serve the APK from the Mac over HTTP on the
Mac's Tailscale IP and open the URL in the phone's browser:

```bash
# 1. Find the Mac's and phone's Tailscale IPs (do not commit them)
tailscale status | grep -i -E "macbook|pixel|android"

# 2. Serve the latest APK bound only to the Mac's Tailscale IP (background)
cp app/build/outputs/apk/release/app-release.apk /tmp/zupp-<version>.apk
(cd /tmp && nohup python3 -m http.server 8099 --bind <mac-tailscale-ip> >/tmp/zupp_http.log 2>&1 &)
curl -sI http://<mac-tailscale-ip>:8099/zupp-<version>.apk   # verify 200 OK

# 3. Send the user the link: http://<mac-tailscale-ip>:8099/zupp-<version>.apk
#    They download in the phone browser (unknown-sources prompt) -> install -> optional
#    Settings -> Backup & restore -> Import configuration.
```

- Check whether adb is actually reachable first: `adb devices` and/or a quick TCP scan of the
  phone's Tailscale IP (Wireless debugging off = no adb port open, only port 1).
- Serving binds to the tailnet interface only; keep the server up until the user confirms install,
  then kill the python process.

## Releasing (as sagarsrc)

### Save device config snapshot on EVERY release (required)

Before `git commit` / tagging every release, save the current on-device Zupp configuration into
this repo under **`configs/`** and include it in the signed release commit (so every release tag
contains its exact matching config snapshot, recoverable via `git checkout v<version> -- configs/`):

- `configs/latest.json` — canonical latest full config snapshot (overwritten each release).
- `configs/archive/zupp-<versionName>.json` — versioned archive copy per release.

How to save it (run on the release build installed on the connected Pixel 10 over Wi-Fi adb):

```bash
./scripts/save-config.sh                 # auto-picks Wi-Fi adb serial
./scripts/save-config.sh --serial <serial>  # explicit adb serial (never commit serial/IP)
```

The script invokes Zupp's shell-only config export API: it sends the broadcast
`com.zupp.gestures.action.EXPORT_CONFIG` to `ConfigExportReceiver` (manifest-protected by
`android.permission.DUMP`, which adb shell holds), which runs `ConfigBackup.encode` and writes the
same typed JSON to `/sdcard/Android/data/com.zupp.gestures/files/zupp-config-export.json`; the
script then `adb pull`s, validates and deletes that file — no UI automation or root required.
Exports the **entire `zupp_prefs`** (gesture bindings, workspace pages/folders, dock,
groups/sections, wallpaper/logo/icon appearance toggles & sliders, app usage, recents, query
memory — all types incl. `Float` are supported by `ConfigBackupCodec`). It writes
`configs/latest.json` + `configs/archive/zupp-<versionName>.json`, cleans only its own temporary
export on the phone, and refuses files containing IPv4 addresses or serials.
Review with `git diff configs/` and `git add configs/` **before** `git commit` and `git tag`.

To restore a saved repo snapshot onto a device: push it to `/sdcard/Download/` (`adb push
configs/latest.json /sdcard/Download/zupp-restore.json`) and in Zupp go to Settings → Backup &
restore → Import configuration → Import → pick that file (Zupp restarts and reloads everything).

Note: repo `sagarsrc/zupp` is **public** — config snapshots contain installed app package lists
and Spotlight `query_choice_memory_v1` entries (never put secrets in them).

### Release commands

```bash
cp app/build/outputs/apk/release/app-release.apk /tmp/zupp-<version>.apk
./scripts/save-config.sh                 # updates configs/latest.json + configs/archive/
git add -A && git commit -m "... (v<version>)"
git tag -s -a v<version> -m "Zupp v<version>: ..."
git push origin main v<version>
GH_TOKEN=$(gh auth token -u sagarsrc) gh release create v<version> /tmp/zupp-<version>.apk \
  --repo sagarsrc/zupp --title "Zupp v<version>" --notes "..."
```

## Feature notes / gotchas

- **Groups pane** (`ui/home/AppLibraryPage.kt`): long-press card/background or `Edit` chip →
  iOS-style edit mode (jiggle, gray ×-circle remove, drag-reorder folders, hide built-in/delete
  custom, `Reset folders`, `＋ Section`). Folder modal: hold an app → edit (× removes to App Drawer
  only), tap in edit → Move dialog, hold-drag reorders. No `Other` folder; unclassified/removed apps
  stay in App Drawer only (`StockLayouts.SECTION_NONE = "__none__"`).
- **Exit edit mode**: prominent accent `Done` chip, tap empty Groups area, or Back
  (folder edit → close folder → exit Groups edit). Root background detector must be keyed on
  `editMode` so the handler restarts.
- **ANR rule**: never early-return from `awaitEachGesture` while a pointer is active (it spins the
  pointer dispatcher). Don't use `withTimeoutOrNull` inside `awaitPointerEventScope`.
- **Rotation gestures**: two-finger CW/CCW resolve before pinch/swipe in `GestureEngine.resolvePair`;
  defaults CW → Open recents, CCW → Open app drawer (migration `rotation_seeded_v1` never overwrites
  a user binding). Unbound gestures are skipped silently (no snackbar).
- **App Drawer Top apps**: always a full row of 4 — mixed LRU (2-day recency half-life) + frequency
  (14-day half-life, `0.65 × ln(1+count)`), seeded from `AppUsageRepository` on each launch, padded
  with dock apps then A–Z start (`AppRanking`).
- **Scroll hints**: big letter bubble + highlighted A–Z rail section while scrolling/scrubbing.
- **Folders close on leave**: workspace `FolderSheet` and Groups folder modal clear on app launch
  from folder and on `ON_STOP`.
- **Accessibility**: `ZuppAccessibilityService` powers lock/recents/notifications/quick settings.
  With `WRITE_SECURE_SETTINGS` granted (adb) Zupp auto-restores it on launcher resume and auto-pauses
  it before launching banking/payment apps (`BankingApps` package keywords) / on window-state change;
  without the grant it shows a home banner with one-tap Enable.
- **Shizuku** is not used by Zupp. Shizuku and any app that uses it (e.g. Panel/volume-control) get
  flagged by BHIM as "Rooting Apps Detection" — keep them off a banking-usable device.
- **Backup & restore**: Settings → Backup & restore → Save/Import configuration. Exports/imports
  the entire `zupp_prefs` SharedPreferences as typed JSON (`ConfigBackupCodec`, `zupp-backup` v1).
  Import restarts the launcher process so all repositories reload.
- **Documentation**: record meaningful changes under
  `docs/experiments/001-zupp-gesture-launcher/{findings,checkpoints}/` (see `/doc` skill).
