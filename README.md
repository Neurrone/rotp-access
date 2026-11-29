# ROTP Access

ROTP Access makes Remnants of the Precursors (Fusion) playable by blind players with a screen reader. It is a Java agent that runs inside the game: every screen speaks through the running screen reader (via Prism), the galaxy map and the combat grid get a keyboard cursor, and every control and order is reachable without the mouse.

## Players

Download the release zip, extract it into the game folder (the one with the rotp-Fusion EXE) and run `rotp-access-install.cmd`. The [player guide](docs/player/guide.md) covers installing, the keys, the screens, settings, uninstalling and known limitations. Changes are in [CHANGELOG.md](CHANGELOG.md).

## Developers

- [CLAUDE.md](CLAUDE.md): the build and dev loop, the deploy facts and the conventions.
- [docs/plan.md](docs/plan.md): architecture and phases; [docs/keymap.md](docs/keymap.md): every key; [docs/decisions.md](docs/decisions.md): the owner's rulings.
- `run-dev.ps1` runs the game from `devgame\` with the dev server; `deploy.ps1 -GameDir <game folder>` installs a local build into a real game folder; `build_release.ps1` builds the release zip; `create-release.ps1 v<version>` publishes it.

Prism (third_party/prism) is MPL-2.0; its licenses and those of its dependencies ship with the mod.
