# Sleek Installer v3.4.1 QA — urgent button / patched-app fix

Build: package com.sleekinstallerreborn.app, versionCode 341, versionName
3.4.1, apksigner v2+v3 verified, signer cert SHA-256
2ef3884b42e09f0e09df17ca602d9fea90fc5272a0166ddba770bf3e7db0a2a9
(identical to v3.3.0/v3.4.0 — installs over). APK
your_files/sleek-installer-v3.4.1.apk.

## Root causes found (buttons "don't work")
1. Install button disabled itself on tap and was never re-enabled on
   success, failure, timeout, permission-missing, system-installer-stopped,
   or already-installing paths. Disabled buttons also looked identical to
   enabled ones (same gradient), so they looked tappable but were dead.
2. Sheet debounce silently swallowed taps: dismissing the install sheet and
   tapping Install/Review again within 900ms did nothing, no message.
3. Queue-restore race: on launch, restored queue files were analyzed with
   no sheet; opening the same APK from a file manager during that analysis
   hit "already opening" and the install sheet never appeared. Restore also
   yanked the UI to the Queue tab on every completion.
4. Menus (found packages, choices) were not scrollable — rows past screen
   height were unreachable.
5. Browse-packages MIME restriction greyed out .apks/.apkm/.xapk in many
   pickers (no registered type).
6. Settings choices/toggles rebuilt the whole screen and lost scroll
   position; Apps tab built up to 150 icon cards on the UI thread (freeze).
7. Hung `su` prompt blocked Root installs forever (no timeout).
8. Batch install counted "Success: created install session" as success even
   when commit failed; a batch exception left batchRunning stuck on.
9. Home Ready card was one giant tap target opening a menu; Queue "Install"
   actually opened the review sheet. Confusing, felt broken.
10. Analyze cache dirs were never cleaned (big patched APKs filled storage);
    validation errors from Queue only toasted off-screen.

## Root causes found (patched apps break)
1. Signature mismatch (Morphe over Play original) was attempted anyway and
   failed cryptically; Root failure then fell back to Session and failed a
   second time. After uninstalling the old copy, the sheet still showed the
   stale mismatch. Now: preflight guidance dialog (uninstall first, data
   loss stated, never modify/re-sign), no double-failure fallback, installed
   state refreshed on resume and before every install, sheet auto-refreshes
   after uninstall.
2. Smart split selection deselected every density split when none matched
   the device exactly and every language split except en/device — missing
   required splits. It also only knew `split_config.*` names, so
   `config.arm64_v8a.apk`-style bundles kept wrong-ABI splits. Now: config
   token parsed from all common namings, best-density kept, last language
   split kept, feature/base splits always kept, base checkbox locked.
3. A single patched APK embedding .apk assets was treated as a bundle and
   the outer APK dropped. Now root AndroidManifest wins unless bundle
   markers (toc.pb/info.json/manifest.json) are present.
4. No part consistency checks: mixed original+patched splits, wrong
   package/version splits went straight to the session and failed raw.
   Now each part's package/version/signer is read at analyze time and
   mismatches are refused with a plain explanation before installing.
   File bytes are never modified, stripped, or re-signed; splits are
   written to the session exactly as extracted.
5. Receiver dropped the failure message and package name could be null, so
   the sheet hung 90s with dead buttons. Now message + pending package are
   stored, failures map to plain guidance (signature/missing split/
   downgrade/ABI/storage/parse/verification), confirm-launch failure is
   recorded instead of hanging.
6. Downloads fallback could root-copy a same-named different file; copied
   size is now verified against MediaStore size and refused on mismatch.

## UI simplification (Sleek dark glass, tokens unchanged)
Home = Ready / Install a package / Recent. Sheet metadata 8 cells → 4,
permissions = count + sensitive count (full list in Details). Queue cards
drop full SHA/risk clutter (Details keeps them). Disabled/pressed button
states visible. Spec updated: sleek-design/installer-kitsune-spec.md §9
(content labeled Sleek throughout).

## Button audit
69 setOnClickListener + 7 long-press + 4 checked-change handlers; every
Button/ToggleButton/CheckBox/Switch/choice/toggle/EditText save path has a
handler (static audit). Gated states: Install/Queue disabled only while an
install is actually running, re-enabled on every terminal path; base split
checkbox locked on; batch button disabled while batch runs.

## Emulator test
PENDING — see final report / screenshots sleek-installer-v341-*.png.
