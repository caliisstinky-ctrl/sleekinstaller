# Sleek Installer v3.6.2 QA — category UI polish
By Cali. Installs over v3.6.1, same package/signer (2ef3884b…), versionCode 362, permissions unchanged, no INTERNET.

## Categories (the ask)
- One shared category tile everywhere: icon chip, name, plain description,
  real count, selected = pink-violet gradient, unselected = glass.
- Settings: hidden horizontal chip scroll replaced by a visible 2-column
  grid — Authorizer / Install options / Appearance / Safety / Queue /
  Profiles, each with what is inside + setting count from the search index.
  Search stays above it; Clear search appears when a query is active;
  duplicate Customize-look button removed (Appearance covers it).
- Apps: All / User / System / Disabled counted tiles. Full list cached once;
  category + search filter in place (instant, scroll kept). Disabled now
  includes system-disabled apps (old chip hid them). Duplicate/conflicting
  Show-system toggle removed. Search has Clear + keyboard Search action.
  Result header shows category + match count; empty state explains next step.
- History: All / Installed / Failed / Extracted / Other tiles with counts,
  status-dot rows, long-press copies an entry, Clear asks first.
- Home: Packages / Downloads / All files / Queue category tiles (queue count).

## Other polish
- Version chip/About fixed: code still said v3.6.0 under a 3.6.1 manifest.
- App rows: User/System/Disabled badge, split count, 1-line label/package,
  action buttons 2x2 instead of 4 squeezed into one row, Uninstall pink.
- Hero title/subtitle ellipsize instead of pushing the version chip;
  bottom-bar queue badge reserves its space (bar no longer jumps height).

## Verify
- Build clean, v2/v3 signature, signer identical to v3.6.1, permissions
  identical, installs-over.
- JVM tests: VersionCompare 37/37, RomUpdate 58/58.
- Dex contains v3.6.2 + category/empty-state markers.
- Not device-tested: update via Hub, check Settings grid, Apps category
  counts + Disabled, History filters, Home tiles. Screenshot any overlap.
