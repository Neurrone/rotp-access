# Combat

## The combat prompt

When a battle starts during a turn, the game asks what to do. The prompt says what is fighting where: the forces on each side and the planet. Its choices are buttons, among them:

- enter the battle yourself (tactical combat)
- auto-resolve or smart-resolve it
- retreat all your ships
- the fleet information, which cycles what the information lines show

Holding `Shift` or `Ctrl` with `Enter` on a choice keeps the game's meaning for those keys, such as sparing or targeting harmless colonies.

## The battle grid

The grid is 10 squares wide and 8 high. Squares are said as coordinates "(x, y)", with (0, 0) at the bottom left.

The battle opens with "Battle at" the system and "Turn 1". Each new round is announced as "Turn" and its number.

When one of your ships' turns starts, the cursor moves to it and its square is read, starting with "Acting", with its moves and weapons left.

The screen has three sections, moved between with `Tab`:

- the grid
- the acting ship's actions, only on your ship's turn
- the battle bar: the game's buttons along the bottom, such as Auto-Play, Retreat All and Done

## Grid keys

- Arrows: move the cursor one square. Each square says what is there: ship, count, hit points and shields, asteroids or the planet, and what the acting ship could do there, such as "move here, 2 squares" or which weapons can fire.
- `Shift+Arrow`: the next occupied square in that direction
- `Enter`: while targeting, confirm the target. Otherwise, the default action at the cursor: move here or fire all.
- `Space`: preview at the cursor: path length, which weapons reach, and the target's shields and hit points. Only what the game draws; no hit chance.
- `Slash`: describe the acting ship
- `Ctrl+Slash`: move the cursor to the acting ship
- `Shift+C`: the cursor's square

## Combat scanner

- `Ctrl+PageUp` / `Ctrl+PageDown`: category: your ships, enemy, missiles, planet
- `Alt+PageUp` / `Alt+PageDown`: item
- `Alt+Home`: move the cursor to the item

## Actions and targeting

The acting ship's actions list only what it can do now: move, teleport, fire all, each weapon, each special device, retreat and done.

Choosing move, teleport or a weapon starts targeting. The grid's label becomes the instruction, for example "Select target for Beam Laser" or "Select square to move to". Each square says whether it is a valid target. `Enter` confirms; `Escape` goes back to the actions.

## Narration

Every ship's turn, yours and the enemy's, is narrated: moves, shots, missiles, damage, retreats and ships destroyed. Each ship is named by the square it stood on when it acted, for example "Silicoid Marble at (2, 4): moved to (1, 4)".

Everything is kept in the [Combat buffer](buffers.md) while the battle lasts, each round starting with its "Turn" line.

## Results

When the battle ends, the results page is read and Exit returns to the turn.
