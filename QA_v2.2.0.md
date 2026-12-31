# Sleek Installer v2.2.0 QA — 2026-12-28
- Includes v2.1.0 fixes: root `pm install-multiple` (adb-only, caused
  "Unknown command") replaced with `pm install` (single) and
  `pm install-create -S total` → `install-write -S size SID name path`
  per split → `install-commit SID` (`install-abandon` + cleanup on
  failure). Parts staged to /data/local/tmp (SELinux/cache), chmod 644,
  removed after. Root failure falls back to system session
  (smart_auth toggle; batch too).
- Shell logic tested locally with stub `pm`: create/write/commit,
  abandon-on-write-failure, staging cleanup, single-install path.
- Install intent always Universal bottom sheet (presentation=Dialog
  default; Dialog auto / Background queue / Ignore also wired).
  Sheet 92% height, flexible scroll, sticky actions, dim behind.
- UI de-squished: GB storage format, larger card/button padding,
  bottom-bar clearance, recent-line spacing.
- Deep-research options applied: see RESEARCH_v2.2.md.
- Compile javac/d8/aapt2 OK; apksigner v2+v3 verified.
  com.sleekinstallerreborn.app 220 / 2.2.0, installs over v2.0.0,
  same keystore. Permissions unchanged, no INTERNET.
  SHA-256 1e7965690b7682a62be0449768167fe09866b982a4556c0ebcfc2fd709d86ec0
- Preview rendered mock (not on-device), viewed:
  workspace/your_files/sleek-installer-v2.2-preview.png
- Untested on Pixel: Moovit split root install, sheet on intent,
  find-packages scan, attach OBB, app-sheet root actions, biometric.
