# QA v0.2.0 popup priority
- Compact centered Dialog 92% width, transparent window, violet gradient sheet, icon/name/package/version/size/SDK header ellipsized.
- Scrollable middle capped 52% screen height: splits checkboxes (middle-ellipsis), authorizer spinner, options chips (downgrade/grant/test/delete wired to prefs), permissions capped 3 lines.
- Sticky Cancel/Queue/Install row 52dp always visible below scroll area.
- States: progress bar + Installing, root Success/Error, session Waiting-for-system, error paths hide progress. Install disables during run, Cancel becomes Close.
- Auto-popup on pick/open (unless auto-install), queue card Install opens popup, Queue button keeps/adds job.
- Build verified v2+v3, badging v0.2.0 code2, installs over v0.1.0 same key/package.
- Untested on Pixel: dialog sizing on small screens, icon load for odd archives, session success callback into popup (result also via notification/history/status).
