# Sleek Installer v3.5.7 QA — root verification auto-retry
By Cali. Installs over v3.5.6, same package/signer (2ef3884b…), versionCode 357, no INTERNET.

## Root cause (Vincent screenshot Jan 1, 2027 4:48 PM PST)
Installing Sleek Hub v0.4.1 in Root mode failed:
`INSTALL_FAILED_VERIFICATION_FAILURE: Install not allowed for file:///data/app/vmdl….tmp`
`pm install` as root STILL runs the Play Protect package verifier. Hub is
flagged "hostile downloader", so verification hard-blocks it. Root mode only
skipped verification if Settings → Package verification was manually OFF
(default ON) — nothing told the user that, and the error help just said
"check Play Protect settings".

## Fix
Root install now auto-retries ONLY on a verification failure (user already
chose Root + tapped Install):
1. Normal flags (verified first, unchanged for clean apps).
2. Retry with `--skip-verification`.
3. Retry with verifier settings paused for that one install
   (`package_verifier_enable=0`, `verifier_verify_adb_installs=0`),
   originals saved and restored via shell `trap … EXIT` on every exit
   path — never left off. Null originals are deleted back to default.
Splits get the same treatment (whole session re-created per attempt).
Other failures (signature/downgrade/splits/storage) return immediately.
Error help + toggle description updated to say this.

## Immediate workaround on v3.5.6
Settings → Install options → Package verification OFF → Root → Retry.
(Or install v3.5.7 and just Retry.)

## Verify
- Builds clean, v2/v3 signature, signer identical to v3.5.6, installs-over.
- Dex contains retry + verifier-pause/restore strings.
- Trap-restore shell logic tested with mock `settings`: get → put 0/0 →
  exit 3 → both restored (delete when original was null).
- Not device-tested: Vincent installs v3.5.7, opens Hub v0.4.1 APK,
  Root → Install → should land (watch phase text for the retry line).
