# Sleek Installer v2 research — InstallerX Revived + Universal Installer
Date: 2026-12-28. Original code/art; patterns only, nothing copied.

## InstallerX Revived (public docs/release notes)
Sources: https://wxxsfxyzm.github.io/InstallerX-Revived-Website/guide/app-settings.html
https://github.com/wxxsfxyzm/InstallerX-Revived/tree/main/docs
- Two UI engines: Material 3 Expressive and Miuix (HyperOS-like); dynamic theming/manual colors,
  blur, floating bottom bar, predictive back, colorful dialog (extract icon colors),
  colorful live-notification progress, icon source preference, hide launcher icon.
- Home status card; lock as default installer from status card.
- Global installer settings grouped: Dialog (extended menu, smart suggestions, dismiss cancels,
  auto background install, long-press background install, tap icon share, show file path/initiator),
  Notifications (standard / Live Activity / Super Island).
- Authorizers Root/Shizuku/Dhizuku/system; profiles (mode, authorizer, installer/requester,
  target user, DexOpt, auto-delete, split selection, blacklist, signature gates).
- Formats APK/APKS/APKM/XAPK/ZIP/batch; duplicate detection; long-press install/copy details + haptics;
  batch selection restore; blacklist + signature mismatch/unknown gates; permission preview.
- Uninstaller settings; Xposed detection; OEM metadata.

## Universal Installer (Play listing / feature mirrors)
Sources: https://play.google.com/store/apps/details?id=app.pwhs.universalinstaller
- Material 3; bottom-sheet package preview before commit: name/icon/version/package/size,
  min/target SDK, ABIs, languages, permissions, OBB count, split count; Details button / dialog menu.
- Three pick modes: Find automatic, Browse packages, Browse all files.
- Storage card on Install screen (free/total, warn 75/90%); progress notifications.
- Modes system/Shizuku/Root; safety score 0-100 + VirusTotal; permission inspector;
  backup/extractor; app manager sort name/size/installed/last-used + filter sheet (FAB, long-press FAB top);
  OBB auto-copy strategies; URL downloader (needs INTERNET — Sleek stays offline, not copied).

## Applied to Sleek v2 (original implementation)
- Clean Material-style default: large title, status card, storage card, pick-mode cards,
  floating pill bottom bar (labels toggle), list-row settings with icon chips + search.
- UI style choice Material / Miuix-like / Phantom Glass; accent, corner, density, font scale,
  glass, haptics, colorful dialog (icon color), dialog path/initiator, dismiss behavior.
- Universal bottom sheet: handle, icon (long-press copy/share), name/package, ⋮ menu,
  metadata grid (version/size/SDK/ABI/languages/splits/OBB), safety bar, warning,
  splits All/None/Smart, authorizer, option chips, details, sticky Cancel/Queue/Install,
  long-press Install = queue/background.
- Long-press menus: queue cards, app rows, home status (customize), sheet icon.
- Apps sort name/size/installed; settings search; no dead controls
  (removed dead Language choice; Shizuku/Dhizuku remain honestly gated, no fake silent).
- Kept engine: session/root, splits smart-select, OBB, profiles/per-app, blacklist,
  signature/risk gates, extractor, backup, history, no INTERNET.
