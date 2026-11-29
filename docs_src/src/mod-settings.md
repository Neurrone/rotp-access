# Mod Settings

The mod's settings are saved in `mods\rotp-access\settings.json` in the game folder. They are shared by every game and every player. Every change is saved at once. If the file is damaged, the mod sets it aside as `settings.broken.json` and starts from the defaults.

## The settings page (upcoming)

The settings will be a page inside the game's own settings, named "ROTP Access settings", reached from Settings on the main menu and from the in-game options. There is no hotkey for it. This page is not in this release yet; until it arrives, the defaults below apply.

## Announcements

For each kind of control (buttons, toggles, sliders, radio buttons, tabs, groups, text, dropdowns, text fields and containers), which parts of its description are spoken and in what order:

- Name
- Control type
- Value
- State
- Selected
- Availability
- Description
- Expanded or collapsed
- Position
- Usage hint

## Events

For each kind of event, whether it is spoken and whether it is added to the log buffer:

- Game notices
- Map alerts
- Turn summaries
- Action results
- Research news
- Space combat

## Key bindings (upcoming)

Every mod key will be rebindable from the settings page, which will refuse a key already used by another mod key or by a game hotkey.

## Saved with each game

Your bookmarks, map cursor, log and on/off state belong to each game. They are saved next to each save file, in a file ending `.rotpa.json`, and come back when you load it. In hot seat games each player has their own.
