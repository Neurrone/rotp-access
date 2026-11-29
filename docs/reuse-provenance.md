# Reuse provenance

Files copied from other repositories, and the commit they came from. Copied, not linked: each copy is ours to change.

| Source | Commit | Copied to | Changes |
|---|---|---|---|
| `../snd-access` `contracts/` | `5a544ff` | `contracts/` (package `rotpa.contracts`) | `SndLog` → `ModLog`. Dispatcher rewritten for the Swing EDT pump, key events, paint and queued game events (the transient-text queue is gone). TextFilter rewritten for ROTP's HTML markup. |
| `../snd-access` `core/` | `5a544ff` | `core/` (package `rotpa.core`) | Key chords match modifiers exactly (owner ruling on game-key overrides). Tests use ROTP markup. |
| `../snd-access` `host/` | `5a544ff` | `host/` (package `rotpa.host`) | New hook table (`RotpaAgent`, `Advices`); EDT timer pump and KeyboardFocusManager dispatcher in `Host`; libGDX wake and advice classes removed. JNA comes from the game jar. |
| `../snd-access` `devrepl/` | `5a544ff` | `devrepl/` | Imports for ROTP packages. |
| `../snd-access` `module/.../HelpScreen.java`, `Locales`, `Buffers`, `ModVersion`, `DevDriver`, `settings/ModSettings` | `5a544ff` | `module/` | Adapted to Swing/AWT and ROTP. |
| `../snd-access` `deploy.ps1` | `5a544ff` | `deploy.ps1` | Rewritten for launch4j: patches `<exe>.l4j.ini` (marked block, idempotent, BOM-free, `%EXEDIR%` paths), backup or no-ini marker, `-Uninstall`, the jar launcher `rotp-access.cmd`, runs from a release or the repo. |
| `../snd-access` `build_release.ps1` | `5a544ff` | `build_release.ps1` | Zip named `RotpAccess-v<modVersion>.zip`; adds the install/uninstall `.cmd`s, deploy.ps1, the player guide and changelog; checks the module jar's version stamp, the changelog section and the zip's contents. No mdbook docs. |
| `../snd-access` `create-release.ps1` | `5a544ff` | `create-release.ps1` | Uploads the zip only (no installer yet); checks modVersion against the tag. |
