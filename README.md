# Sleek Installer v3.0.0
By Cali. Installs over v2.5.0 (same package/signer). Premium UI redo: InstallerX Revived organization Sleekified. (same package/signer).
Design/organization researched from InstallerX Revived + Universal Installer public docs/feature lists
(see RESEARCH_v2.md); all code/art original, Phantom Violet, pink micro-accent only.
Default: Material-style large title, status + storage cards, browse packages/all pick modes,
floating pill bottom bar, Universal bottom-sheet preview (metadata grid, safety bar, ⋮ menu,
splits All/None/Smart, authorizer, option chips, Cancel/Queue/Install, long-press Install queues).
Long-press menus: queue, apps, status/customize, sheet icon. Settings search + sub-tabs
Install/Privileged/Look/Safety/Profiles, UI style Material/Miuix-like/Phantom Glass,
theme/accent/corners/density/font/glass/haptics/colorful dialog — all wired, no dead controls.
Formats APK/APKS/APKM/XAPK/APK+/ZIP (content-sniffed) + OBB, batch queue, app manager sort/extract,
inspector, profiles/per-app, backup, offline risk gates. Session + Root; Shizuku/Dhizuku gated honestly.
No INTERNET permission. Build: ./build.sh → build/sleek-installer-v3.0.0.apk
QA: QA_v3.0.0.md • Preview: build/sleek-installer-v3.0-preview.png (mock, untested on Pixel)

## Setup / build

Credit: Cali.

Requirements: JDK 17+, `zip`, and the Android SDK with platform
`android-34` and build-tools `34.0.0`. Point the scripts at your SDK with
`ANDROID_HOME` (or `ANDROID_SDK_ROOT`); `JAVA_HOME` is optional if `javac`
is on your `PATH`.

```sh
export ANDROID_HOME="$HOME/Android/Sdk"   # adjust to your SDK location
./setup.sh --check   # verify JDK + Android SDK only
./setup.sh           # verify, then build via build.sh / Gradle if present
```

If the executable bit was not preserved when this repo was pushed/uploaded,
run `chmod +x setup.sh build.sh` first, or invoke them as `bash setup.sh`.

> Note: binary font files are not included in this source copy. Before
> building, place `poppins_regular.ttf`, `poppins_medium.ttf`, and
> `poppins_semibold.ttf` in `res/font/` (Poppins, OFL — see
> `assets/Poppins-OFL.txt`), or the `R.font.*` references will not link.

The build is debug-signed with a locally generated debug keystore
(`debug.keystore`, git-ignored — never commit a real signing key). The
resulting APK is written under `build/` (or
`app/build/outputs/apk/debug/` for the manual/Gradle layout).
