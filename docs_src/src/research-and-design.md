# Research and Ship Design

## Research

The research screen, the game's `T` key on the map, has three sections.

- **Fields**: the six research fields, each a slider. `Left` and `Right` change its share, `Enter` locks it. Moving onto a field opens it in the game's view.
- **Tech tree**: the open field's technologies, tier by tier, as the game draws them. Each says whether it is learned, being researched, researchable with its cost, or out of reach. `Enter` starts research on a technology the game offers.
- **Summary**: the spending summary and the screen's buttons.

`Ctrl+Period` on any in-game screen gives each field's share, project and research points remaining.

## Research prompts

During a turn the game may ask you to choose your next research. The question is spoken, and the technologies on offer are a list, each with its cost and description. `Enter` chooses one and the turn goes on. The full information for each is its tooltip, in the [UI buffer](buffers.md).

When a technology is discovered, traded, stolen or recovered, its page is spoken and kept in the log. Its choices, such as which empire to frame for a theft, are buttons.

## Ship design

The design screen, the game's `D` key on the map, has three sections.

- **Slots**: the prototype and the six design slots, each with its copy and default-design controls.
- **Design**: the selected design, one row per part: hull size, image, tint, engine, computer, armour, shield, ECM, manoeuvre, four weapon banks with their counts, and three specials. Then its stats, as the screen draws them.
- **Buttons**: create, scrap, rename, clear and the auto-design actions.

On a part, `Left` and `Right` step through the choices, and `Enter` opens the game's picker for it. After every change the part's new value and the design's totals are read back: cost, space, speed and the others.

A design already in service is read only, as on screen, apart from its automation buttons, rename and scrap.

Creating a design asks for its name in a text field: type it and press `Enter`.
