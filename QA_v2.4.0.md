# Sleek Installer v2.4.0 QA
- Double-open root cause: same uri in intent data + EXTRA_STREAM + ClipData, no in-flight dedupe, singleTop stacking. Fixed: LinkedHashSet dedupe, 3s intent debounce, analyzing set, queue dedupe by uri+sha, singleTask, fresh-create-only intent handling, single-sheet guard + 900ms sheet debounce, install-click guard.
- Split injection: actual file lengths for session total/per-part -S, original sanitized unique split names, staged /data/local/tmp 755/644 with in-shell size verify, per-write exit check, abandon on write/commit failure, detailed part/session errors. Session API: unique write names, byte-count verify, abandon on error.
- Progress: Universal-style in-sheet phases (analyzing/preparing/staging/session/writing part n/total/commit/verify/installed/failed), determinate bar. No stock-installer intent route; session asks USER_ACTION_NOT_REQUIRED (OS may still confirm ineligible installs — cannot be bypassed without privilege/root).
- UI: Phantom Violet AMOLED pure black, serif headings, mono body, lowercase, hairline violet rules, square corners, no pills/fat cards/orb, docked hairline bottom bar.
- Stub-pm shell test: install-create -S 23, install-write base 8 + split 15 with size verify, commit — pass. Failure path abandons (verified first run).
- Build: versionCode 240, apksigner v2+v3 verified, no INTERNET. Untested on Pixel.
