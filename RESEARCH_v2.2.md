# Deep research — InstallerX Revived + Universal Installer (2026-12-28)
Sources: InstallerX Revived docs (app-settings, profiles, quick-start),
GitHub releases/docs; Universal Installer Play listing + feature docs
(pass-with-high-score/universal-installer). Organization/patterns only;
all Sleek code/art original, nothing copied.

## InstallerX Revived organization
- 3 tabs: Home (default-installer status card, authorization status,
  profile count, device info), Profiles (per-source rules), Settings.
- Authorizers: Root / Shizuku / Dhizuku / None / Custom; Smart
  authorization tries enabled fallbacks in order.
- Profile presentation: Dialog, Dialog Auto, Notification,
  Notification Auto, Ignore; auto-approve session (trusted only);
  toast behavior.
- Profile installer settings: block signature mismatch / unknown
  signature, install reason, package source, install requester,
  installer package, target user, manual DexOpt, auto-delete,
  display details (SDK/size/module), file path + initiator visibility.
- Install flags: test, all users, downgrade, grant perms, bypass low
  target SDK, update ownership. Split/batch: best-split default,
  select-all-splits / select-all-APKs options.
- Theme: Material 3 Expressive vs Miuix (HyperOS), dynamic color,
  blur, floating bottom bar, predictive back, colorful dialog
  (icon-color tint), colorful live progress, icon source
  (package vs system icon pack), hide app icon + dial code/QS tile.
- Dialog settings: extended menu (permissions + install flags),
  smart suggestions, dismiss-cancels, auto/long-press background
  install, tap icon to share, path/initiator (Miuix).
- Notification settings: standard / Live Activity / Super Island,
  tap-to-dialog, auto-clear success.
- Authorizer tweaks, biometric auth (off/always/profile), install
  requester exposure, Xposed detection + LSPosed shortcut, OEM
  metadata, preset installation sources, blacklist by package +
  shared UID (exemptions, smart-suggestion one-time allow),
  default-installer lock from Home card, uninstaller (keep data,
  all users, delete system app, biometric), network modes
  (full/smart/low-storage streaming, HTTP policy, update channel),
  signature analysis (cert summary, schemes, warnings), history
  (100, toggle, indicators), backup/restore (replace, validated),
  laboratory features, version comparison + SDK single/multi-line,
  dialog display (only differences vs always, expand temp settings).

## Universal Installer organization
- Material 3, tabs around Install / Manage / History / Settings.
- Preview bottom sheet before commit: name/icon/version/package/
  size/min+target SDK/ABIs/languages/permissions/OBB+split count,
  Details + menu on sheet.
- Pick modes: Find automatic (storage scan), Browse packages,
  Browse all files. URL downloader (multi-connection, pause/resume,
  download history) — needs INTERNET; Sleek keeps no-INTERNET, skipped.
- OBB: bundle-embedded auto-copy, standalone attach in sheet,
  foreground worker + notification, write fallbacks
  direct → Shizuku → SAF grant.
- Security: 0-100 safety score, VirusTotal hash lookup/upload
  (network + API key; Sleek offline heuristic + SHA copy instead),
  permission inspector, pre-install validation.
- Shizuku/root power: silent install/uninstall, replace/downgrade/
  grant/test/bypass-low-target/all-users, install-source spoofing
  presets (Play/Aurora/F-Droid/Amazon/Samsung/Huawei/Xiaomi/custom).
- Manage: user/system list, name/package/version/size/first-install/
  last-used, sort name/size/installed/last-used asc+desc, batch
  select long-press, filter FAB sheet, action sheet (open, app info,
  share APK, force stop, disable/enable, clear cache, storage
  breakdown, group by installer, uninstall), extractor/backup.
- Storage card (free/total, warn 75/90%), progress notifications,
  install/uninstall history with reasons, LAN HTTP server (skipped:
  network surface), settings grouped Installation/Backend/etc.

## Applied in Sleek v2.2.0 (working, honest gates kept)
Root engine fix (pm install / install-create+write+commit, staging,
smart fallback toggle), presentation modes, biometric gate, history
toggle, battery-opt button, flags (dont-kill/instant/force-queryable/
update-ownership), DexOpt, install reason + package source, target
user, ADB-verify root toggle, installer presets x8, extended menu /
expand-details / diff-only / smart suggestions toggles + actionable
suggestions, version comparison + Xposed detection in sheet,
block-unknown-signature, Find-packages Downloads scan, attach
standalone OBB, app action sheet (open/share/force-stop/disable/
clear-cache…), sort direction + filter chips, device/profile home
card, default-installer tap menu, GB storage, spacing/sheet height.
Not faked: Shizuku/Dhizuku APIs, notification/Live-Activity install,
URL download/VirusTotal/LAN (no INTERNET), icon-pack parsing,
default-installer locking, shared-UID blacklist exemptions.
