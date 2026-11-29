# Mod Settings

The mod's settings are saved in `mods\rotp-access\settings.json` in the game folder. They are shared by every game and every player. Every change is saved at once. If the file is damaged, the mod sets it aside as `settings.broken.json` and starts from the defaults.

## The settings page

The settings are a page inside the game's own settings, named "ROTP Access settings". There is no hotkey for it. To reach it:

- On the main menu, choose Settings, then the "ROTP Access" button, right after "User Interface".
- During a game, press O (the game's options), then the "ROTP Access" button, right after "User Interface".
- In a hot seat match, the game shows a display page instead of its settings; the button is at the end of that page.

The page has these entries:

- Read tooltips automatically: whether the focused item's tooltip is read after it: an option's full guide (its default and what each value means), a technology's details, and so on. It is on at first. The tooltip is always in the UI buffer.
- Read usage hints automatically: whether the focused item's usage hint (what its other clicks do) is read after it, after its tooltip. The hints are always in the UI buffer, one per line.
- Announcement parts: for each part (name, value, position and so on), whether it is spoken anywhere, and whether it is followed by a comma.
- Readouts: one page per kind of control, to reorder its parts and switch each one on or off for that kind only.
- Events: for each kind of event, whether it is spoken and whether it is kept in the log buffer.
- Keys: one page per place the keys work (menus and lists, the galaxy map, combat and so on), with every mod key.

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

## Key bindings

Every mod key can be changed on the Keys pages. Press Enter on a key, then press the new key with its modifiers; Escape cancels. A key already used by another mod key where both work, or by one of the game's own hotkeys there, is refused with the reason, and you can press another. Delete puts one key back to its default. "Reset to defaults", on the Keys page, puts every key back.

## Saved with each game

Your bookmarks, map cursor, log and on/off state belong to each game. They are saved next to each save file, in a file ending `.rotpa.json`, and come back when you load it. In hot seat games each player has their own.
