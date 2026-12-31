# Sleek Installer v3.5.0 QA
- Poppins Regular/Medium/SemiBold bundled (OFL), applied app-wide incl sheets/menus.
- Reorganized: status strip Home-only, Ready stat cells (Queued/History/Permission),
  20dp margins, 28 title. Figma frames spec'd in sleek-design/installer-kitsune-spec.md
  (Figma MCP Starter limit still hit, frames not yet inserted — honest).
- Update flow: kind New/Update/Reinstall/Downgrade by versionCode. Sheet banner
  "✦ Update • old (code) → new (code) • newer", data-stays note, Version old→new,
  button Update/Reinstall/Downgrade, phase updating…, success ✓ Updated.
  Same-version no longer mislabeled Update.
- Queue: kind summary, ↑↓ reorder, remove duplicates, clear confirm,
  install-all from 1, auto-remove successes (setting), batch retry-once (setting).
- Settings: new Queue subtab (remove-after-success, confirm-clear, retry,
  restore, long-press queue), search index updated, Reset all settings.
  All toggle/choice keys audited wired (no dead toggles found).
- Emulator (server sleek-mini, TCG): v3.5.0 installs, Home verified via UI dump +
  screenshot, Sleek Mail 0.5.4 installed then 0.5.5 opened: update sheet proven
  (screenshot), system "Do you want to update this app?" dialog reached.
  Final system-dialog tap completion flaky under TCG — on-device verdict User's.
- Emulator killed after test, tmp APKs cleaned.
