# Sleek Installer v3.6.1
By Cali. Installs over v3.6.0 (same package/signer, versionCode 361). v3.6.1: verification-block ladder final rung — verifier paused + no --skip-verification flag. v3.6.0: v3.6.0: Sleek glass design redo (aura + translucent violet glass, Poppins, floating dock) + XAPK manifest-authoritative split/OBB install. See QA_v3.6.0.md. v3.5.6: default-handler takeover — fixed intent filters (priority, per-dot-count pathPatterns, no host on content/file, http/https extension filter), Home banner + Settings status showing who APKs open in, root takeover disabling only the system installer APK-open screen (session/uninstall confirms keep working, Restore re-enables), Keep-system Always flow kept. See QA_v3.5.6.md. v3.5.5: queue removal on success fixed for real — receiver-side removal on late system-dialog confirm/process death, match by URI/SHA/package+version (not just object identity), committed prefs, installed packages always leave the queue; queue UI reorganized (compact cards, ⋮ menu, parts expander), Home queue preview, install popup cleaned (single-package line, 2x2 option chips, Open/Done after success). Direct ROM update verified without flashing (detection/probe/preflight/update_engine path; ZIP64, su-path, resolved engine path). See QA_v3.5.5.md.
Design/organization researched from InstallerX Revived + Universal Installer public docs/feature lists
(see RESEARCH_v2.md); all code/art original, Phantom Violet, pink micro-accent only.
Default: Material-style large title, status + storage cards, browse packages/all pick modes,
floating pill bottom bar, Universal centered-dialog preview (metadata grid, safety bar, ⋮ menu,
splits All/None/Smart, authorizer, option chips, Cancel/Queue/Install, long-press Install queues).
Long-press menus: queue, apps, status/customize, sheet icon. Settings search + sub-tabs
Install/Privileged/Look/Safety/Profiles, UI style Material/Miuix-like/Phantom Glass,
theme/accent/corners/density/font/glass/haptics/colorful dialog — all wired, no dead controls.
Formats APK/APKS/APKM/XAPK/APK+/ZIP (content-sniffed) + OBB + ROM/update ZIP, batch queue, app manager sort/extract,
inspector, profiles/per-app, backup, offline risk gates. Session + Root; Shizuku/Dhizuku gated honestly.
No INTERNET permission. Build: ./build.sh → ~/workspace/your_files/sleek-installer-v3.6.1.apk
QA: QA_v3.6.0.md • Renders: ~/workspace/your_files/sleek-installer-v352-rom-sheet-render.png,
~/workspace/your_files/sleek-installer-v352-status-icon-render.png (renders, not device screenshots)
