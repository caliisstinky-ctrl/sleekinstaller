# Sleek Installer Reborn v0.3.0 QA

## UI upgrade (original, inspired by user reference image)
- Deep-violet vertical gradient page background (replaces flat solid).
- Glass cards: translucent violet gradient fills, fine violet-white outlines, 26dp corners.
- Pill actions everywhere: primary violet gradient pills, secondary glass pills (buttons, tabs, popup chips, Cancel/Queue/Install).
- Orb-glow banner: custom-drawn radial-gradient orb with highlight + fine ring, gentle pulse synced to animated banner gradient; eyebrow pill shows visible `v0.3.0`.
- Status line is a glass card; spinners/edit fields are glass pills/cards; switch/checkbox/progress tinted violet.
- Install popup matches: deep-violet glass sheet, fine outline, `✦ INSTALL • v0.3.0` eyebrow pill, glass icon tile, mini orb, pill chips/actions, sticky Cancel/Queue/Install retained.

## Verified
- Clean build via build.sh (aapt2/javac/d8/zipalign/apksigner).
- Badging: `com.sleekinstallerreborn.app` versionCode 3, versionName 0.3.0, minSdk 26, targetSdk 34.
- apksigner verify: v2 + v3 true, 1 signer (same debug key, installs over v0.2.0).
- Dex strings contain visible `v0.3.0` / banner / popup eyebrow.
- Permissions unchanged: REQUEST_INSTALL_PACKAGES, POST_NOTIFICATIONS, QUERY_ALL_PACKAGES. No INTERNET.
- APK: 41,377 bytes, SHA256 c43dbf0ef14e5a990f1e06714867331777d1c5b72306e0674c5d043dfbfa8d4b.
- Previews (portrait design mocks, not device screenshots): previews/home-v0.3.0.png, previews/popup-v0.3.0.png.

## Untested on device
- Install-over, orb animation smoothness, popup layout on real ROM, root/session install flows, gesture insets.
- First check: banner eyebrow reads v0.3.0 with glowing orb; pick a package and popup matches.
