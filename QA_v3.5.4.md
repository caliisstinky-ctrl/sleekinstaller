# Sleek Installer v3.5.4 QA

Cali: "queue still shows what you just installed, needs better UI,
organization, clean up and perfect install screen, popup and layout."

## Queue removal — root causes found and fixed
1. **Late system-dialog success was lost.** The 90s session watchdog
   declared a timeout; if Android then confirmed the install, the
   receiver only wrote history/notification — the queue entry stayed.
   Now InstallReceiver itself strips the installed URI from the
   persisted queue on real success and leaves a tombstone;
   MainActivity reconciles the in-memory queue on resume and on
   opening Queue. Same path covers process death mid-install.
2. **Identity-only removal.** finishJob used queue.remove(job object);
   sheet/restored/duplicate entries can be different objects for the
   same file. Removal now matches identity, URI, SHA, or
   package+versionCode, and removes every matching entry.
3. **Async prefs.** queue_uris was saved with apply(); a process kill
   could resurrect installed items on restore. Now commit(), and the
   receiver commits its removal too.
4. **Removal was toggleable.** Installed packages now always leave
   the queue (setting removed; failures still stay with Retry).
   finishJob refreshes the UI on every tab, not just Home/Queue.
5. Watchdog timeout is no longer a fake failure: it says Android is
   still waiting and that a later install leaves the queue itself.

## UI / organization / popup
- Queue: compact header (count + kind summary), Install all, Pick /
  Duplicates / Clear row; cards are now icon + name/version +
  package/size + kind line + result, with ⋮ menu (reorder, details,
  copy, profile, blacklist, remove) and Remove / Review-&-install
  actions. Split parts are tucked behind a "Parts (N)" expander.
- Home: "Up next in queue" preview (top 3) when anything is queued.
- Status line now shows on Queue as well as Home.
- Install popup: tighter padding/icon/meta cells, single packages
  show one "Single package" line instead of a split checklist,
  options are a clean 2x2 chip grid (was 4 cramped chips), shorter
  dialog for single packages, no button elevation shadows.
- After success the popup actions become Open / Done in place
  (no extra full-width buttons jumping the layout); failure keeps
  Retry / Queue / Close.
- Clean Sleek dark-glass theme + Poppins Regular unchanged as default.

## Direct ROM update — verified without flashing
- Detection/probe/preflight/update_engine path audited end to end.
- Breaks fixed: probe read a denied su as "update_engine missing"
  (now unknown unless the probe actually ran); flash/cancel now use
  the resolved update_engine_client path from the probe, not a bare
  name PATH may not resolve; staged zip gets system ownership for
  the engine; UPDATED_NEED_REBOOT marker wins over a nonzero client
  exit; bare "su" not on app PATH (emulator) — su path
  resolved from /system/xbin/su etc.; ZIP64 end records + central-entry extra field parsed, so
  >4 GiB payload zips still take the direct A/B route.
- Synthetic payload zip opened in the emulator: detection, device
  verdict, pre-flight gating and root probe verified from the UI
  hierarchy. Nothing flashed, no update_engine run.

## Tests
- RomUpdateTest 58/58 (incl. ZIP64), VersionCompareTest 37/37.
- Signer identical to v3.5.3, installs-over, no INTERNET.
- Emulator result in release report. Nothing flashed.
