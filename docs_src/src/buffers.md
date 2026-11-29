# Review buffers

The mod keeps what it speaks in review buffers, so you can read it again line by line. The buffer keys work everywhere, even over the key help.

- `Ctrl+Left` / `Ctrl+Right`: previous / next buffer
- `Ctrl+Up` / `Ctrl+Down`: previous / next line in the current buffer
- `Ctrl+Home` / `Ctrl+End`: first / last line in the current buffer

Lines run oldest to newest, so in the log `Ctrl+Up` goes back in time and `Ctrl+End` is the latest event.

When focus moves to another control, the UI buffer becomes the current buffer again, back at its first line.

## The buffers

- **UI**: every detail of what you are on: its name, value, description, its tooltip (for an option, the game's full guide), and its usage hint. With "Read tooltips" on (the default), the tooltip is also read after the item when you move onto it.
- **Combat**: the play-by-play of the current battle, each round starting with its "Turn" line. It exists only during a battle; outside one it is skipped.
- **Log**: what happened this game, turn by turn: the game's notices and prompts, map alerts, turn summaries, research news and the results of your own orders.

The log is saved beside each save file and comes back when you load it, so you can review earlier turns after a reload. It keeps the most recent turns.
