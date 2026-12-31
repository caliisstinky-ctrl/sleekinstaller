# Sleek Installer v2.0.0 QA — 2026-12-28
- Compile: javac/d8/aapt2 OK (deprecation notes only). apksigner v2+v3 verified.
- Package com.sleekinstallerreborn.app versionCode 200 versionName 2.0.0 — installs over v1.0.0 (100), same keystore/package.
- Permissions: REQUEST_INSTALL_PACKAGES, POST_NOTIFICATIONS, QUERY_ALL_PACKAGES. No INTERNET.
- Preview rendered mock (not on-device): workspace/your_files/sleek-installer-v2-preview.png, viewed/iterated.
- Dead controls removed: Language choice, animated banner. Shizuku/Dhizuku honestly gated (API not bundled, falls back Session).
- New wired: UI style/theme/accent/corners/density/font, floating bar+labels, glass, haptics,
  colorful dialog, dialog path/initiator, dismiss-cancels, long-press queue, icon tap copy,
  settings search, customize menu (long-press bar/status), queue/app long-press menus,
  apps sort name/size/date + icons, storage card, browse packages/all pick modes,
  sheet metadata grid + safety bar + ⋮ menu, long-press Install queues.
- Untested on Pixel: floating bar overlap, sheet height, colorful tint, long-press menus, sort performance.
