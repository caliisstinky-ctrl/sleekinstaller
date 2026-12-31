# Sleek Installer v3.5.6 QA — default-handler takeover
By Cali. Installs over v3.5.5, same package/signer (2ef3884b…), versionCode 356, no INTERNET.

## Root causes
- Extension intent filter required host="*" on content/file schemes and used single
  pathPattern ".*\\.apk" (Android pathPattern needs one pattern per dot-count),
  so wrong-mime APKs/splits/zips often never matched Sleek.
- No priority on filters; system installer held the "Always" preferred activity
  and nothing in-app showed that or fixed it. Takeover was buried in Settings.

## Fixes
- Filters: priority 100 mime-based (package-archive, bundle, x-apk, apks/apkm/xapk,
  zip, octet-stream) content/file; priority 90 extension-based */* content/file with
  0–4 dot-count pathPatterns per extension, no host; http/https BROWSABLE extension
  filter; INSTALL_PACKAGE kept; SEND/SEND_MULTIPLE unchanged.
- Home banner when Sleek is not the resolved default handler (resolveActivity
  MATCH_DEFAULT_ONLY probe; resolver = no default), one tap to takeover.
- Settings → Default installer shows "APKs currently open in: …" + takeover button.
- Root takeover: clear-preferred-activities on system installer pkgs + pm disable
  --user 0 ONLY its VIEW-handler components (discovered via queryIntentActivities).
  System installer stays installed; session/uninstall confirmations keep working
  (unlike full stop-system, still available). Verified by re-resolving default;
  failure is reported, never claimed. Restore re-enables handler components too.
- No-root path unchanged: clear defaults in App info → open APK → Sleek → Always.
- Shizuku: still detected-only (API not bundled), never faked.

## Verify
- Build signed v2/v3, signer identical to v3.5.5, 50 pathPatterns in manifest.
- Emulator: see report (install-over, resolve/query handler checks).
- Pixel verdict pending: tap Make Sleek default, grant su, open APK from Files.
