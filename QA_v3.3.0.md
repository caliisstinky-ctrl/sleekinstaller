# Sleek Installer v3.3.0 QA
- UI spacing pass (User screenshot v3.2.0: boxes too close/childish): screen margins 20->24dp, card gap 8->16dp, card padding 18->22dp comfortable, flat cards (radius capped 16dp, hairline stroke, elevation 0), nested glass stroke removed (subtle fill, radius <=14), buttons radius 14/elevation 0, hero orb 54->44/title 28->26, status margin-bottom 16, settings rows 58->66dp, section top padding 22, choice value chip shrunk (no 150dp pill), sub-tab gaps 8dp, bottom bar margins 16/padding 6/item 62dp, content bottom padding 110->136dp so bar never overlaps last card, sheets padding 24, install metadata cells 64dp/6dp gaps.
- v3.2.1 URI fix retained: copySource fallback chain + MANAGE_EXTERNAL_STORAGE etc (verified in source/manifest).
- Build: versionCode 330, versionName 3.3.0, apksigner v2+v3 verified, same package/key installs-over.
- Preview: portrait mock, not device screenshot.
- Untested on Pixel; believe his next screenshot over this report.
