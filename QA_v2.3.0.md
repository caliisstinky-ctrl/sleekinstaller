# Sleek Installer v2.3.0 QA
- versionCode 230 / 2.3.0, same package com.sleekinstallerreborn.app + same debug keystore = installs over v2.2.0
- apksigner v2+v3 verified; no INTERNET (REQUEST_INSTALL_PACKAGES/POST_NOTIFICATIONS/QUERY_ALL_PACKAGES only)
- Sheet: full-width MATCH_PARENT, 88% height (was 92%), 20dp padding, 28dp top radius, dim 0.62
- Root cause Smart clip: Android Button default minWidth. Fixed setMinWidth(0)/setMinimumWidth(0) on chips, menu, actions, small/btn, toggles; chips 36dp, Smart primary
- Metadata/safety/warning moved inside ScrollView; header compact; sticky Cancel/Queue/Install 56dp outside scroll
- Metadata grid: equal weight cells, 4dp gutters, 58dp min height, 12dp padding
- Home de-squish: root top padding 28, card margins 8, button minHeight 54
- Preview: single phone portrait 540x1170, viewed — All/None/Smart fully inside margins, grid aligned, no clipping
- Untested on Pixel: sheet height/scroll, chip tap targets, Moovit split install
