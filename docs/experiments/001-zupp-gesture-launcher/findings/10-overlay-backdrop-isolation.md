---
title: "Overlay backdrop isolation"
experiment: 001-zupp-gesture-launcher
created: "2026-12-27 21:01 UTC"
---

Spotlight and the App Drawer painted translucent scrims over a live Home workspace, so Home icons, the dock, and the gear could show through.

`AppRoot.kt` now owns the backdrop separately from `HomeScreen.kt`. While either overlay is visible, Home content is not composed; the opacity settings still blend with the dimmed system wallpaper (when enabled) or the plain black backdrop. The drawer transition keeps Home hidden through the slide-out, including an interrupted entrance.

Debug unit tests (170) and lint passed. Installed the release build on the Pixel 10 over Wi-Fi adb and visually confirmed that Spotlight with the keyboard and the App Drawer reveal only the wallpaper behind their own controls. Home returned on dismissal.
