# QA v0.1.0
- Clean aapt2/javac/d8/zipalign/apksigner build; v2+v3 verified; badging com.sleekinstallerreborn.app v0.1.0 code1.
- Settings audit: mode, auto/confirm/delete-after, smart splits, location, replace/downgrade/test/grant/bypass/all-users/verification/installer-pkg (root flags), theme apply, animations, notifications, profiles, scan/block/blacklist wired. Language saved, localization gated honestly. Shizuku/Dhizuku gated honestly.
- No INTERNET permission. Root only explicit tap/install. No background su.
- Untested on Pixel: session confirm, root pm, split bundles, OBB, delete-after provider behavior.
