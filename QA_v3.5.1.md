# Sleek Installer v3.5.1 QA

## The screenshot report ("Reinstall instead of updating")
Opening sleek-installer-v3.5.0.apk with 3.5.0 (350) already installed
showed "Reinstall • 3.5.0 (350) → 3.5.0 (350) • same version". That
label was CORRECT for that exact file — identical name and code is a
reinstall, and renaming it Update would be lying. What was actually
wrong around it:
1. Real gap: an app that bumps only its version NAME (1.2 → 1.3, same
   versionCode — common) also said Reinstall. Fixed (below).
2. The sheet said "same version" three times (banner, subtitle, yellow
   warning) plus old→new again in the metadata grid. Deduped.
3. Installing this v3.5.1 (351) over 3.5.0 (350) says Update, as before.

## Install-kind logic (pure helper + tests)
`src/.../VersionCompare.java` (no Android deps) +
`tests/VersionCompareTest.java` — 37/37 checks pass:
```
javac -encoding UTF-8 -d /tmp/vct \
  src/com/sleekinstallerreborn/app/VersionCompare.java \
  tests/VersionCompareTest.java
java -cp /tmp/vct com.sleekinstallerreborn.app.VersionCompareTest
```
| Case | Kind | Button |
|---|---|---|
| Not installed | New install | Install |
| versionCode higher (any name) | Update | Update |
| versionCode lower (any name) | Downgrade | Downgrade |
| Code equal, name newer (1.2→1.3, 1.9→1.10, rc→release) | Update | Update |
| Code equal, name older | Downgrade (label only) | Downgrade |
| Code equal, same/unparseable name (3.5.0→3.5.0, 3.5→3.5.0, v1.2→1.2, +build diff) | Reinstall | Reinstall |
| Code unreadable/zero | Name decides | as above |

Decisions, documented in code:
- Code differing always wins over name (Android's own rule).
- Name-older/code-equal is labeled Downgrade for honesty, but Android
  allows same-code installs, so it is NOT blocked and needs no Root;
  the sheet says "Android allows this, data stays." The internal
  `downgrade` flag stays strictly code-based (what Android enforces),
  so preflight/smart-suggestion behavior is unchanged there.
- Unparseable names never guess an Update/Downgrade → Reinstall.
- longVersionCode (major<<32|minor) compared as full long; displayed
  unpacked, e.g. `5 (major 1)` instead of 4294967297.

## Stale-state / bundle fixes
- onResume now refreshes the open sheet's job even if it is not in the
  queue (uninstall-dialog return), and detects version-name changes.
- validate() refreshes installed state first (sheet tap, batch, queue
  all validate against current installed copy, not analyze-time).
- Details text refreshes before rendering.
- basePart() ranks candidates (majority package, no splitName, not a
  config split, base.apk name, largest) instead of "first part with
  no splitName" — a config split whose archive parse failed could
  previously feed the sheet its versionCode as the base.
- readPackageInfo falls back to per-part pkg/name/code/signer if the
  archive re-parse fails, so kind still computes.

## UI organization (Figma spec updated; MCP Starter limit still hit)
Tried Figma connector again Dec 30: connected, but get_metadata on
"Sleek Design System" returns the Starter MCP limit error. Spec in
~/workspace/sleek-design/installer-kitsune-spec.md (v3.5.1 section);
code implements it. Tokens unchanged (#000, #120A24, radius 24,
#FF6BCE→#A86BFF, #E8B7FF, Poppins Regular/SemiBold emphasis).
- Sheet: one banner owns the transition; one short "data stays" note;
  no yellow same-version warning; metadata grid = Version (new) /
  Size / Minimum-target SDK / Parts (no repeated old→new, no repeated
  Installed cell); nested cells radius 20 per spec; source shown as
  file name, not full content URI; Authorizer/Options section spacing;
  phase line hidden until installing (no idle "ready"); success button
  "Install again" (was verb-of-now-reinstalled-copy).
- Home: queued count only in stat cell (dropped from Ready subtitle);
  patched-app + open-from-file-manager notes merged into one.
- Queue: kind summary lists only non-zero categories; card body =
  package • size • file, kind line colored on its own line, signature
  warning its own line (version no longer repeated in body).
- History: Copy/Clear hidden when empty; About trimmed.
- Settings: Authorizer paragraph deduped against the choice note.
- All features/settings/queue fixes from v3.5.0 kept; no toggles removed.

## Build / verification
- v3.5.1, versionCode 351, package com.sleekinstallerreborn.app.
- Signer cert SHA-256 identical to v3.5.0
  (2ef3884b…a2a9) — installs over, data/settings kept.
- Unit tests 37/37. APK built via ./build.sh, apksigner verify OK (v2+v3).
- Emulator: NOT run this time — no local emulator/KVM on this machine
  and server SSH was denied from this agent, so sleek-mini could not be
  checked/used without risking another session's emulator. Visual
  proof is a labeled render (exact tokens/Poppins/strings), not a
  device screenshot: your_files/sleek-installer-v351-sheet-render.png
- On-device verdict still User's: install over 3.5.0 (expect
  Update banner), then open the 3.5.1 file again (expect single
  Reinstall banner, no yellow warning).
