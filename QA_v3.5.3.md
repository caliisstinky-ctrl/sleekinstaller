# Sleek Installer v3.5.3 QA

Audit of v3.5.2 against the user's Dec 30 asks; every gap found fixed.
Nothing was flashed anywhere.

## Gaps found in v3.5.2 and fixed
1. **Bottom sheets, not a single centered dialog** — install, ROM,
   menus and confirms were bottom sheets. All four now use one
   centered dialog helper (94%/92% width, dim behind, all-corner
   radius, no handle). Single-dialog guard unchanged.
2. **Poppins SemiBold for bold** — now Poppins Regular only, hierarchy
   by size/color; Medium/SemiBold font files removed; AlertDialog
   theme font set to Poppins Regular; OFL license asset actually
   packaged (build.sh now passes `-A assets`).
3. **Dead UI-style setting** — `ui_style` was read into an unused
   variable. Material = clean Sleek glass; Miuix-like = tighter 16dp
   corners/flat pills; Phantom Glass = translucent cards + stronger
   lavender stroke. Applies instantly.
4. **Duplicated settings** — Restore queue and Long-press queues
   appeared in two tabs each. Deduped to Queue tab only. Static audit:
   54 settings rows, 0 duplicate keys, every key read by real code.
   Settings search index completed (56 entries, correct destinations).
5. **Queue removal wording** — sheetTerminal removed the item before
   finishJob, so the success toast/notification never said "removed
   from queue". finishJob now owns removal.
6. **Silent terminal paths** — validate failures (queue + dialog),
   install-permission gate, stopped-system-installer gate and the
   90s session stall now toast + notify + record per-item result.
   Pre-flight guidance (signature/downgrade) records result + toast.
   "Already installing" no longer clobbers the result or re-enables
   buttons mid-install.
7. **Receiver** — ignored the history toggle (now respected) and
   always said "Installed" (now Updated/Reinstalled/Downgraded via
   the stored session verb).
8. **ROM browse button** — opened the generic package picker
   (`packagesOnly` was ignored). Now a zip-filtered picker with a
   status hint; ROM detection/safety gates unchanged.
9. **Status icon too small** — glyph was 15/24dp wide. Redrawn
   x 3..21 / y 2.8..21.4, system-icon fit, still unclipped.
10. **Wording** — settings/presentation text said bottom-sheet;
    now centered dialog throughout.

## Unchanged (verified in audit)
- Sleek dark-glass default theme, labeled Sleek, no other theme name
  in the default UI; Phantom Violet etc. remain picker options.
- Update vs Reinstall vs Downgrade vs Install (VersionCompare,
  name-only bumps = Update), banner + button + phase + done verbs.
- Queue: reorder, dedupe, clear-confirm, install-all from 1,
  auto-remove on success (default on), failure stays + Retry,
  batch retry-once, per-item results.
- Patched apps: never modified/re-signed; split pkg/version/signer
  validation; signature-mismatch guidance with uninstall-first;
  smart splits keep required kinds.
- ROM zip: device/age/incremental hard blocks, battery/space/
  backup/Magisk acks, final confirm, inactive-slot update_engine,
  never auto-reboots, never joins APK queue.
- Buttons: disabled states, single-sheet guard, installing guard.

## Tests
- RomUpdateTest 52/52, VersionCompareTest 37/37.
- Static settings audit (above). Emulator result in release report.
