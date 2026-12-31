# Sleek Installer v3.5.2 QA

Three asks in one build: (1) direct Resurrection Remix OS update via a
new ROM zip, (2) notification/status-bar icon fit, (3) queue item goes
away on success + failure/success toasts and notifications + clear
per-item result, failure stays with Retry. APK install flow otherwise
untouched; VersionCompare logic untouched (37/37 still pass).

## 1. ROM zip update

### Detection (`RomUpdate.java`, pure logic, no Android deps)
`analyze()` sniffs zip entries + small text entries
(`payload_properties.txt`, `META-INF/com/android/metadata`,
`updater-script`, `build.prop`) and classifies:
- **A/B payload OTA** — `payload.bin` (+ properties/metadata/care_map)
- **Recovery-flashable ROM** — `update-binary` + `updater-script` +
  system image/metadata/boot image
- **Fastboot image zip** — flash script + partition images
- **Not a ROM** — APK, bundle, **Magisk module** (`module.prop`/`#MAGISK`)
  and **GApps zip** explicitly classify NOT_ROM and keep the old flow.

Parsed: ROM name (Resurrection Remix/LineageOS/crDroid/PixelOS/Evolution
from props or filename, never invented), display/version, Android +
security patch, build date (`post-timestamp`/`ro.build.date.utc`),
fingerprint, incremental, asserted devices (metadata `pre-device`,
fingerprint, build.prop, updater-script asserts incl. multi-device),
incremental-OTA pre-build, GApps/vanilla hints, payload headers.
Verdicts: device match / **mismatch** / unknown; newer / older / same /
unknown by build date (identical fingerprint = same; never guessed
from a version string).

ROM zips get their own sheet and **never join the APK queue** (not
saved/restored either). Home gained an "Update system — ROM zip" card;
opening a ROM zip from Files/Downloads/browse lands in the same sheet.

### Safety gates (all must pass before any root command)
- Wrong-device zip: hard block banner; flash button stays disabled
  unless the explicit "ADVANCED OVERRIDE" checkbox is ticked AND the
  final confirm (exact zip + device + current → new build) is accepted.
- Unknown device / older build / vanilla-or-no-GApps: required ack each.
- Incremental OTA over a different pre-build: hard block, no override
  (recovery route blocked too — it cannot apply either).
- Payload zip without complete `payload_properties.txt`: direct route
  blocked, recovery staging offered instead.
- Battery ≥ 30% (BatteryManager, rechecked at confirm), free space ≥
  zip + 300 MB headroom, backup ack, Magisk/root-removal ack.
- Final confirm dialog restates zip, type, asserted device, this
  phone + slot, current → new build, battery. No auto-reboot ever.

### Routes
- **A/B payload (preferred):** read-only root probe first (slot,
  `update_engine_client`, TWRP folder, Magisk). On confirm: payload
  offset/size computed from the zip central directory (payload must be
  STORED), zip staged to `/data/ota_package/sleek-update.zip` (the
  directory update_engine may read; size verified), then streamed
  `update_engine_client --update --follow --payload=file://… --offset
  --size --headers=<payload_properties>` with a live selectable log.
  Writes the inactive slot only. Cancel asks update_engine to cancel
  (never kills it mid-write) after a warning confirm. Success shows
  Magisk "Install to Inactive Slot" guidance + Open Magisk button and
  a separate confirmed "Reboot to finish". Failure keeps the staged
  zip, shows the log, running slot untouched.
- **Recovery zip (best-effort):** stage to
  `/sdcard/Download/SleekROM/`, write `/cache/recovery/openrecoveryscript`
  if a TWRP folder is detected, then confirmed reboot to recovery with
  exact tap instructions. RR/Lineage recovery has no script API Sleek
  can drive, so without TWRP the final pick in recovery is manual —
  the sheet says so before rebooting.
- **Fastboot zip:** no direct route from inside Android; stage to
  Download and say so. Sleek does not fake image flashing.

### How User uses it
1. Install v3.5.2 over v3.5.1 (same signer — expect Update).
2. Charge to ≥30% (plug in), back up anything that matters, keep the
   old RR zip + current boot/init_boot images somewhere safe.
3. Home → "Browse ROM zip" (or open the zip from Downloads/Files).
4. Read the sheet: device match, newer/older, current → new build.
   Grant the read-only probe's su prompt; check the probe verdict
   (update_engine_client present? Magisk found?).
5. Tick every pre-flight item, tap "Update now", read the final
   confirm, tap "Yes — start". Keep Sleek open, phone plugged in;
   watch the log (Copy log if it fails).
6. On success: **before rebooting**, Magisk → Install → Install to
   Inactive Slot (after OTA) if you want root kept. Then "Reboot to
   finish". First boot takes minutes.
7. Rollback: until the new build boots cleanly the old build is on
   the other slot (A/B fallback / slot switch in fastboot if needed).
   After the next successful update that safety net is overwritten —
   keep the old zip + boot images.

Caveats: analyze copies the whole ROM zip into Sleek's cache to hash
and stage it (deleted when the sheet closes), so a 2 GB zip needs
~2 GB free before staging another copy — the space gate checks this.
Payload route is the standard update_engine mechanism (same engine
recovery sideload uses) but is **not yet proven on User's exact RR
build**; first run is the proof, log shows everything. If
`update_engine_client` is missing from the ROM, the probe says so and
recovery staging is the fallback.

## 2. Status-bar / notification icon
New `res/drawable/ic_stat_fox.xml`: 24dp monochrome white silhouette
of the launcher fox (same ear/face proportions), glyph inside
x 4.5–19.5 / y 4–20 (≥4dp padding safe zone), eyes/nose as even-odd
cutouts. Used for every notification (install results, ROM outcomes)
in both MainActivity and InstallReceiver — the stock
`stat_sys_download_done` is gone. Proof render (status-bar mock, 8×
safe-zone grid, light tint):
`your_files/sleek-installer-v352-status-icon-render.png` (render, not
a screenshot).

## 3. Queue results, toasts, notifications
Audit found: auto-remove default was already ON
(`queue_remove_success=true`, Settings → Queue) for sheet + batch,
but non-sheet installs didn't remove, root failure had no
notification, there were no success/failure toasts, session results
could double-notify (receiver channel `install` id 42 vs activity
channel `installs` random id), and queue cards showed no per-item
result or Retry.
Fixes (`finishJob`/`markResult` central path):
- Every real install attempt (sheet, queue, auto, batch; Root and
  Session) ends with: per-item result stored on the job and shown on
  its queue card (green ✓ / pink ✗), a toast (long on failure),
  and a notification (fox icon, unified `installs` channel,
  per-package id — receiver and activity replace each other).
- Success + auto-remove on (default): item leaves the queue
  immediately, toast/notification say "removed from queue".
  Setting off: item stays with its ✓ result.
- Failure (incl. batch skips: validation, signature): item stays,
  card shows the exact reason, button becomes "Retry — …".
- Batch: per-item toast/notification/result as each finishes, plus a
  final summary toast. Gate failures (permission, system installer
  stopped, validate) record the result + toast without pretending an
  install ran.

## Tests / build / verification
- `tests/RomUpdateTest.java` — 52/52: classification (payload,
  recovery, fastboot, Magisk module ≠ ROM, GApps ≠ ROM, APK/bundle
  ≠ ROM), metadata/build.prop/assert/fingerprint parsing, device
  verdicts (raven zip on oriole = mismatch), age verdicts,
  incremental detection, GApps hints, payload headers, and
  payload-offset parsing against a real synthetic zip.
- `tests/VersionCompareTest.java` — 37/37 unchanged.
- v3.5.2, versionCode 352, package `com.sleekinstallerreborn.app`,
  signer cert SHA-256 identical to v3.5.1
  (2ef3884b…a2a9) — installs over, data/settings kept.
  No INTERNET permission. `apksigner verify` OK (v2+v3).
- Emulator: NOT run — no local KVM and server SSH denied from this agent
  (same as v3.5.1), so sleek-mini could not be used without risking
  another session's emulator. Nothing was flashed anywhere.
  Visual proof is labeled renders (exact tokens/strings; ✦/✓/→ show
  as tofu in the render font only — Android falls back on-device):
  `your_files/sleek-installer-v352-rom-sheet-render.png`,
  `your_files/sleek-installer-v352-status-icon-render.png`.
- On-device verdict still User's: install over 3.5.1, open a ROM
  zip and check the sheet/probe before flashing anything; queue an
  APK, install it (toast + notification + item gone), fail one on
  purpose (stays with Retry + reason).
