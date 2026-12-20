---
title: "Android 17 build stack"
experiment: 001-zupp-gesture-launcher
created: "2026-12-20"
---

# Android 17 build stack

- Android 17 = API 37. The installed SDK has `platforms/android-37.0` and `android-37.2`.
  Compose 1.13.1 requires compiling against 37.1+, so `app/build.gradle.kts` uses:
  `compileSdk = 37` + `compileSdkMinor = 2` (AGP 9.5.3 syntax). `targetSdk = 37`, `minSdk = 31`.
- Gradle 9.9.4 is pre-cached at
  `~/.gradle/wrapper/dists/gradle-9.9.4-bin/cz5288b31tb0e8cpplasp7z5l/gradle-9.9.4/bin/gradle`.
- JDK 21 at `/opt/homebrew/opt/openjdk@21` (`JAVA_HOME` is not set globally; must export).
- `ANDROID_HOME` must be exported as `~/Library/Android/sdk`.
- Stack: AGP 9.5.3, Kotlin 2.5.0 (compose plugin only — AGP 9 built-in Kotlin), Compose BOM
  2026.12.00 (UI 1.13.1, Material3 1.5.0), activity-compose 1.13.1, lifecycle 2.11.1,
  core-ktx 1.20.0, coroutines 1.9.0, material-icons-extended 1.7.8.
- Baseline minimal project + theme + contracts built green in 28s.

## Swarm finding
- Paseo `claude/claude-opus-5-5` agents failed immediately: "OAuth session expired and could
  not be refreshed". `codex/gpt-6.3-astra` with `modeId: full-access` works and runs in the
  current workspace.
- 18 swarm roles launched; 11 respawned on Codex after the Claude auth failure.
