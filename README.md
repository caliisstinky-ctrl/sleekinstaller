# Sleek Installer v3.5.3
By Cali. Installs over v3.5.2 (same package/signer, versionCode 353). v3.5.3 audit finish against the Dec 30 asks: single centered dialog for install/ROM/menus/confirms (no bottom sheets, no duplicates), clean Sleek dark-glass theme by default, Poppins Regular only (dialogs included, OFL packaged), update/reinstall/downgrade flows distinct, queue auto-removes on success with toast + notification on every terminal path (validate/gates/timeout included), failure stays with reason + Retry, settings deduped (54 rows, 0 duplicates, 0 dead — UI style Material/Miuix-like/Phantom Glass now actually changes surfaces), settings search index completed, status-bar fox icon enlarged to system-icon fit, ROM-zip browse is zip-filtered, receiver respects history toggle and reports Updated/Reinstalled correctly. Direct Resurrection Remix ROM-zip update unchanged and safe-gated; nothing flashed in testing. See QA_v3.5.3.md.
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
No INTERNET permission. Build: ./setup.sh (checks JDK 17+ / Android SDK 34), add Poppins Regular as res/font/poppins_regular.ttf (OFL, license in assets/; font binary not in repo), then ./build.sh → ./sleek-installer-v3.5.3.apk
QA: QA_v3.5.3.md
