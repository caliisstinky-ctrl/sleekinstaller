# Sleek Installer v3.5.2
By Cali. Installs over v3.5.1 (same package/signer, versionCode 352). v3.5.2: direct ROM zip updates — open a Resurrection Remix (or other) ROM .zip and update the phone from it (A/B payload via update_engine to the inactive slot, recovery staging + OpenRecoveryScript for TWRP, fastboot zips staged honestly; wrong-device hard block, battery/backup/Magisk pre-flight, final confirm, live log, never auto-reboots; ROM zips never join the APK queue). Plus monochrome fox status-bar/notification icon (24dp safe zone) and queue results: success auto-removes (default on), failure stays with reason + Retry, toasts + notifications for both, per-item result on the queue card. See QA_v3.5.2.md.
Design/organization researched from InstallerX Revived + Universal Installer public docs/feature lists
(see RESEARCH_v2.md); all code/art original, Phantom Violet, pink micro-accent only.
Default: Material-style large title, status + storage cards, browse packages/all pick modes,
floating pill bottom bar, Universal bottom-sheet preview (metadata grid, safety bar, ⋮ menu,
splits All/None/Smart, authorizer, option chips, Cancel/Queue/Install, long-press Install queues).
Long-press menus: queue, apps, status/customize, sheet icon. Settings search + sub-tabs
Install/Privileged/Look/Safety/Profiles, UI style Material/Miuix-like/Phantom Glass,
theme/accent/corners/density/font/glass/haptics/colorful dialog — all wired, no dead controls.
Formats APK/APKS/APKM/XAPK/APK+/ZIP (content-sniffed) + OBB + ROM/update ZIP, batch queue, app manager sort/extract,
inspector, profiles/per-app, backup, offline risk gates. Session + Root; Shizuku/Dhizuku gated honestly.
No INTERNET permission. Build: ./build.sh → ~/workspace/your_files/sleek-installer-v3.5.2.apk
QA: QA_v3.5.2.md • Renders: ~/workspace/your_files/sleek-installer-v352-rom-sheet-render.png,
~/workspace/your_files/sleek-installer-v352-status-icon-render.png (renders, not device screenshots)
