# Sleek Installer v3.5.8 QA — stuck-on-Installing delay fix
By Cali. Installs over v3.5.7, same package/signer (2ef3884b…), versionCode 358, no INTERNET.
Also fixes the stale in-app version label (v3.5.7 build still said v3.5.6).

## Root causes (Vincent, Jan 1, 2027 7:51 PM PST: "gets stuck on installing for a while before it works")
1. **Verified-first Root installs (main delay).** Package verification defaulted ON,
   so every Root install first sat in the Play Protect scan. Flagged/unknown apps
   (all Sleek apps) then failed verification and retried — the scan wait plus a
   second (sometimes third) full install.
2. **Retries re-copied everything.** Each attempt re-staged all parts to
   /data/local/tmp, so a verification retry copied the whole APK again.
3. **DexOpt blocked success.** With DexOpt on, `cmd package compile -m speed`
   ran before the success screen — a finished install looked stuck for minutes.
4. **Silent phase line.** Root output was buffered until the process ended, so
   the sheet sat on one static "Installing…" line with no sign of progress.

## Fix
- Root installs now `--skip-verification` on the first try by default
  (one-time migration `fast_root_v358` flips existing installs too; the user
  already chose Root and tapped Install, and the offline risk/signature
  warnings still show before that). Settings → Install options → Package
  verification ON restores verified-first. Session installs unchanged
  (Android still verifies/confirms there).
- Verification failure still auto-retries (skip-verification, then verifier
  paused for that one install and restored via trap) — now reusing the
  already-staged copies instead of re-copying. Stage is cleaned in the same
  su call on success, and by rootInstallSync after a final failure.
- DexOpt runs in the background after success is reported (history + status
  when done), never holding the Installing sheet.
- Live phase streaming from the root shell (staging/writing/committing
  markers) plus a 1s elapsed ticker on the phase line, so a slow Android
  install visibly counts instead of looking frozen.
- Session/batch result polling 1000ms → 250ms; auto-install sheet delay
  700ms → 250ms.

## Verify
- Builds clean, v2/v3 signature, signer identical to v3.5.7, installs-over.
- Dex contains v3.5.8, fast_root_v358 migration, live-install markers.
- Not device-tested: Vincent updates via Hub, Root-installs an APK — should
  land in seconds with a ticking phase line, no verification retry pause.
  If it still sits, the elapsed counter + phase text say where (staging vs
  installing with Android) — screenshot that.
