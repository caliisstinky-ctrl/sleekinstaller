# Sleek Installer v1.0.0 QA

Research basis (public feature lists only, all code/art original): InstallerX Revived
(profiles, authorizers, safety gates, history, split selection, blacklist) and
Universal Installer guide (bottom-sheet details popup, install options, inspector,
extractor/app manager, downgrade/signature warnings). Phantom Violet throughout.

## New / redone
- Tabs: Home (status card) / Queue / Apps / Settings (Install·Privileged·Look·Safety·Profiles sub-tabs) / History.
- Universal-style bottom-sheet install popup: drag handle, icon+name, version/size/SDK/risk chips,
  warning banner (signature mismatch / downgrade / high risk / update), splits with All/None/Smart,
  authorizer picker, option chips, expandable Details, per-app profile save, uninstall-old-copy fix,
  progress bar, Open-app button on success, sticky Cancel/Queue/Install.
- Formats by content sniffing (not extension): APK, .apk.1, APKS/APKM/XAPK/APK+/ZIP with nested APKs, OBB.
  Duplicate part names deduped; 500-part / 4 GB expansion guards.
- Inspector: permissions, signer SHA-256 + match vs installed, package SHA-256, components,
  declared splits, size breakdown, signing schemes (v1 + signing block), native libs,
  16 KB ELF LOAD alignment, manifest string-pool extraction, debuggable/test-only flags.
- Risk scan expanded (debuggable, test-only, sig mismatch, downgrade, old SDK, unreadable signer);
  gates enforced on every path incl. popup: blacklist, block ≥70, block signature mismatch.
- Batch queue installs sequentially, waiting for each session result (180 s cap/job); duplicate-in-queue warning;
  queue persists across launches via persisted URI grants (restored jobs never auto-install).
- Apps tab: filter, user/system toggle, details, extract APK/APKS to Downloads/SleekInstaller (MediaStore),
  app-info, uninstall.
- Profiles: named save/apply/delete + per-app profiles; settings/history backup export/import (JSON via SAF).
- Root flags: -r -d -t -g, bypass-low-target (14+), --user all, --skip-verification, install location,
  installer-package presets (Play/F-Droid/Aurora) with package-name validation + shell quoting.
- Session: app package name + total size set, write progress %, 90 s stall watchdog, result in popup/History/notification.
- OBB: root mode places into /sdcard/Android/obb/<pkg>/ after success; session mode stages + honest scoped-storage note.
- Original vector launcher icon (violet orb + install arrow, pink micro-dot).

## Bugs fixed from v0.3.0
- Popup install bypassed blacklist / high-risk block → central validate() on all paths.
- Auto-install still showed confirm popup → auto path skips confirm; restored queue never auto-installs.
- Delete-after ran at session commit (before success) → receiver deletes only on STATUS_SUCCESS; root only on success.
- OBB copied even when install failed, to a nonstandard dir → after success only; root places in Android/obb.
- Batch fired all sessions simultaneously → sequential with per-job result wait.
- runSu read stdout then stderr (deadlock risk) → merged stream.
- Base-split selection order-dependent/wrong → base.apk first, else largest non-config split.
- ZIP duplicate entry names overwrote each other → deduped names.
- Popup reassigned the banner orb view (pulse target stolen) → local popup orb.
- Spinner text unreadable on glass → themed adapter; theme choice applies immediately.
- History unbounded → capped at 100; extractor `label-null.apk` filename fixed.

## Verified
- Clean build via build.sh (aapt2/javac/d8/zipalign/apksigner).
- Badging: com.sleekinstallerreborn.app versionCode 100, versionName 1.0.0, minSdk 26, targetSdk 34, label "Sleek Installer".
- apksigner verify: v2 + v3 true, 1 signer; cert SHA-256 2ef3884b… identical to v0.3.0 → installs over, keeps data/settings.
- zipalign -c: Verification successful.
- Permissions: REQUEST_INSTALL_PACKAGES, POST_NOTIFICATIONS, QUERY_ALL_PACKAGES. No INTERNET.
- Dex strings contain v1.0.0, gated-Shizuku copy, manifest inspector.
- APK: 66,027 bytes, SHA256 9b468dc44ebf95ffeba4bb15cfa4955aa026edb76112e3a48675bd13cda6e0c8.

## Honest gates
- Shizuku + Dhizuku: detected/explained only, APIs not bundled; Shizuku mode falls back to Session, never fakes silent install.
- Privileged flags (downgrade/grant/test/all-users/installer-source) only work in Root mode; Session ignores them (Android rule).
- No VirusTotal/upload scan, no URL downloader, no LAN share (offline-only, no INTERNET by design).
- Manifest view is string-pool extraction, not full AXML decode. Language picker saved, UI stays English.
- OBB placement without root is staged, not written into Android/obb (scoped storage).

## Untested on device
- Install-over v0.3.0, session/root flows, bottom-sheet layout, extractor MediaStore path, queue restore grants.
- First check: banner reads v1.0.0; pick a split bundle → bottom sheet with chips + warning logic; try Root mode install.
