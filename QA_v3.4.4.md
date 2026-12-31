# Sleek Installer v3.4.4 QA — button/patched-app proof + icon family

Build: package com.sleekinstallerreborn.app, versionCode 344, versionName
3.4.4, signer cert SHA-256
2ef3884b42e09f0e09df17ca602d9fea90fc5272a0166ddba770bf3e7db0a2a9
(identical to v3.4.1 — installs over; verified on server emulator
sleek-mini API33 x86_64: adb install -r over v3.4.1 = Success).
APK your_files/sleek-installer-v3.4.4.apk. Full button table:
workspace/sleek-audit-hand1/BUTTON_AUDIT.md.

## Fixes over v3.4.1 (v3.4.2–v3.4.4, emulator-found marked *)
5. * Missing REQUEST_DELETE_PACKAGES: "Uninstall old copy" silently did
   nothing (UninstallerActivity rejected the intent; logcat proof). Added.
6. * Guidance AlertDialogs were stock gray — SleekDialog dark-violet theme.
7. * Re-opening a replaced file at the same URI showed the stale queued
   job/parts. File-manager opens now re-analyze; same SHA reuses the job,
   different SHA replaces it.
1. Batch "Install all queued" stuck-disabled race: UI rebuild was queued
   before batchRunning cleared in finally. Now cleared on UI thread first
   (success + exception paths).
2. Dead toggle wired: "Show only differences (updates)" now collapses the
   sheet metadata grid to Version old→new + Parts on updates.
3. Split selector "None" renamed "Base only" (base was always kept).
4. About text no longer claims untested.

## Icon family (all matched to Installer)
True black, #120A24 disc, violet fox ears + pink inners, pink/violet split
glyph, lavender/white diamond accent. Before/after sheet:
your_files/sleek-icons-before-after.png.
- Magisk shield+diamond — sleek-magisk-v0.4.2.apk
- Mail envelope+diamond seal — sleek-mail-v0.4.3.apk
- Board keys, pink accent key — sleekboard-v0.17.2.apk
- Launcher diamond (adaptive→plain drawable so ears aren't mask-cropped)
  — sleek-launcher-minimal-v7.3.1.apk
- Images picture/mountains/sun (was a copy of Mail's envelope)
  — sleek-images-v0.1.1.apk
All same signer as previous version (apksigner SHA-256 compared), new icon
verified inside each APK (aapt2 xmltree). No "Kitsune" text in any shipped
source — Sleek throughout; theme name is Sleek.

## Emulator proof (sleek-mini API33 x86_64, portrait screenshots)
- Installs-over v3.4.1→v3.4.2→v3.4.3→v3.4.4, same signer, Success each.
- Home/Queue/Apps/Settings/History tabs tapped; Settings sub-tabs render.
- Patched (different-key) APK over installed original: sheet warns,
  Install → guidance dialog, Cancel → Install again reopens guidance
  (button alive), Uninstall old copy → system dialog → sheet auto-refreshes
  to New install → Install → system confirm → ✓ Installed, Open/Done/
  Install again re-enabled.
- Split .apks: Smart checked base+x86_64+en+xxhdpi, unchecked
  arm64/fr/mdpi; installed exactly those splits (pm path verified).
  A deliberately broken split (hasCode, no dex) failed with plain message
  + Retry install re-enabled, not a dead sheet.
- Screenshots your_files/sleek-installer-v34{2,3,4}-*.png.
Test packages (workspace/sleek-audit-hand1/testpkgs/): original app,
Morphe-style re-signed patched copy (different key), split .apks bundle
(base + x86_64/arm64/en/fr/xxhdpi/mdpi config splits, one signer).
