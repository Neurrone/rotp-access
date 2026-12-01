# Review buffers

The mod keeps what it speaks in review buffers, so you can read it again line by line. The buffer keys work everywhere, even over the key help.

- `Ctrl+Left` / `Ctrl+Right`: previous / next buffer
- `Ctrl+Up` / `Ctrl+Down`: previous / next line in the current buffer
- `Ctrl+Home` / `Ctrl+End`: first / last line in the current buffer

At the first or last line, `Ctrl+Up` or `Ctrl+Down` reads that line again and plays the game's "invalid click" sound, so you know you are at the end.

Lines run oldest to newest, so in the log `Ctrl+Up` goes back in time and `Ctrl+End` is the latest event.

When focus moves to another control, the UI buffer becomes the current buffer again, back at its first line.

## The buffers

- **UI**: every detail of what you are on, in the order it is read: its name and value, its description, its tooltip (for an option, the game's guide, while the game's Guide is on), then its usage hints, one per line. With "Read tooltips automatically" and "Read usage hints automatically" on (the default), the tooltip and then the hints are also read after the item when you move onto it.
- **Combat**: the play-by-play of the current battle, each round starting with its "Turn" line. It exists only during a battle; outside one it is skipped.
- **Log**: what happened this game, turn by turn: the game's notices and prompts, map alerts, turn summaries, research news and the results of your own orders.

The log is saved beside each save file and comes back when you load it, so you can review earlier turns after a reload. It keeps the most recent turns.
