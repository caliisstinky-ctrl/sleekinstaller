# Sleek Installer v3.6.0 QA — Sleek glass redo + XAPK
By Cali. Installs over v3.5.8, same package/signer (2ef3884b…), versionCode 360, no INTERNET.

## Design redo (Sleek, exact tokens)
- One-time migration to Sleek theme + Phantom Glass, accent Preset, glass on,
  floating dock on. Other themes/settings remain available and wired.
- True-black page with pink/violet aura glows, translucent violet glass cards
  (24dp, lavender hairline), pink→violet pill primaries, Poppins Regular,
  fox mark, floating pill dock. Label is "Sleek" in UI.
- Home/Queue/Apps/Settings/History + centered install sheet all inherit it.

## XAPK install support
- XAPK `manifest.json` is authoritative: `split_apks` exact file list + base
  id, `expansions` treated as OBBs. Incomplete bundle = clear error naming
  listed vs unpacked parts, nothing half-installed.
- Bundle unpack via random-access ZipFile (stored entries + entry comments,
  e.g. APKPure XAPKs, large bases), per-part size verified, free-space
  precheck, live "unpacking XAPK · part · size" phase.
- Base from manifest wins base ranking; Smart split selection unchanged
  (arm64 + density + language); Session multi-part + Root pm session
  install all selected parts together.
- Sheet/details label the bundle kind (XAPK/APKS/APKM/APKX/Bundle).
- SEND/VIEW intent filters add x-xapk/apks/apkm/bundle MIME types.

## Verify
- Build clean, v2/v3 signature, signer identical to v3.5.8, installs-over.
- JVM tests: VersionCompare 37/37, RomUpdate 58/58.
- TextNow XAPK manifest checked: base + config.arm64_v8a + config.xxhdpi,
  package com.enflick.android.TextNow 26.8.0.0 (15410).
- Dex contains v3.6.0, sleek_glass_v360, unpacking/manifest markers.
- Not device-tested: update via Hub, open the TextNow .xapk — sheet should
  say XAPK • 3 parts, base required, both config splits selected; Install
  in Root or Session. Screenshot any failure phase text.
