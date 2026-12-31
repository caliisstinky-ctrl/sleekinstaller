# Sleek Installer v3.2.0 QA

## Feature: default installer — stop / keep / restore system installer
- Research: Android has no RoleManager installer role and no public API to force a third-party APK handler default. Preferred activity ("Always") is user-chosen; clearing rival defaults re-prompts. System installer UI is `com.google.android.packageinstaller` (GMS) / `com.android.packageinstaller` (AOSP), plus OEM handlers discovered via APK VIEW intent query (system apps with packageinstaller in name).
- Settings → Authorizer → "Default installer — Sleek first" card: live mode/authorizer/per-package enabled state, searchable ("default system installer disable keep restore").
- Keep system: saves mode, guided menu — clear system installer defaults (App info), default apps settings, unknown-apps permission, then open APK → Sleek → Always.
- Stop system (root, reversible, kept): confirm sheet warns Session/uninstall confirmations break; root runs clear-preferred-activities + `pm disable-user --user 0`; verifies root uid=0 AND disabled state before claiming success; switches Authorizer to Root; logs to History + `sys_installer_log`.
- Restore system (root): confirm sheet; `pm install-existing --user 0` + `pm enable --user 0`; verifies enabled before claiming success; logs.
- No system installer found: honest status, nothing stopped; restore still tries known packages.
- Session guard: if system installer stopped, Session installs fail fast with Root/Restore guidance instead of hanging 90s.
- Home card tap now routes to these options.
- Recovery text in-app: `pm enable --user 0 com.google.android.packageinstaller` (or com.android.packageinstaller).

## Build verification
- versionCode 320 / versionName 3.2.0, package com.sleekinstallerreborn.app (unchanged)
- Same signer cert SHA-256 2ef3884b…0a2a9 as v3.1.0 → installs-over, settings kept
- apksigner v2+v3 verified; no INTERNET; permissions unchanged (REQUEST_INSTALL_PACKAGES, POST_NOTIFICATIONS, QUERY_ALL_PACKAGES)
- Dex strings verified: disable-user / install-existing / clear-preferred-activities / Keep/Stop/Restore / sys_installer_mode
- Manifest INSTALL_PACKAGE + package-archive intent filters intact (aapt2 xmltree)
- APK 98,795 bytes, sha256 3e6bc7f06e071620cec1e876cc5dd6e6a190b168dd36b03fa29b38c7eb77d333

## Honest limits
- Untested on Cali's Pixel (system installer reportedly already gone there — card should show none-found / Sleek-only).
- Disabling system installer breaks Session confirmation + uninstall UI until restored; Root authorizer required while stopped.
- "Always" default cannot be forced without system/LSPosed hooks; not faked.
