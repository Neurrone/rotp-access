# Research and Ship Design

## Research

The research screen, the game's `T` key on the map, has these sections.

- **Fields** (where focus starts, on the open field): the six field bars: each one's research bubble (how far the project has come, or its discovery chance), what it is researching, and its level effects. They are radio buttons, the open one "selected": `Enter` opens a field; one is open at a time, as in the game.
- **Tech tree**: the open field's technologies as a grid of tier columns, as the game draws them. Arriving in the tree says the field's name first ("Weapons, Tier 2, Ion Cannon, 3300 RP, selected"). `Left` and `Right` move between columns (Free, Tier 1, Tier 2...), whose heading is said as you enter; `Up` and `Down` move through a column's technologies. The project being researched says "selected"; a learned one says "learned"; one the game greys out (not on your species' tree, or in a tier you cannot research yet) says "unavailable"; the others give their cost; then the description. A tier not available yet holds the game's "Not Available Yet" note.
- **Changing research**: the game lets you switch a field's project only on the turn it was chosen (after a discovery, the choice "can be changed on the Technology screen before advancing to the next turn"). On that turn the field's other researchable technologies are buttons ("Neutron Pellet Gun, button, 1700 RP"), as the game draws its "Click to Research this Technology" on them, and `Enter` on one makes it the project. On any other turn they are not buttons, and `Enter` only repeats what the technology is. `Backslash` (the game's right click), `G`, `H` or `I` opens the game's info panel for it: the field's levels, the project's details and this technology's; `Escape` closes it.
- **Research Points**: the right-hand panel. Empire Tech Spending: what your colonies spend on research, the research points it gives, and the check box that diverts excess colony spending to research. Allocate Research Points: its note, the six fields' sliders with their level and research points, and Equalize Allocations. `Left` and `Right` change a field's share, `Enter` locks or unlocks it.
- **Buttons**: show free techs, more techs, help and exit.

`Ctrl+Period` on any in-game screen gives each field's share, project and research points remaining.

## Research prompts

During a turn the game may ask you to choose your next research. The question is spoken, and the technologies on offer are a list, each with its cost and description, between the question and the game's note that the choice can be changed later. `Enter` chooses one and the turn goes on. The game shows a technology's full information only through its On-demand Advisor; while the advisor is on, it is read as you move.

When a technology is discovered, traded, stolen or recovered, its page is spoken and kept in the log. Its choices, such as which empire to frame for a theft, are buttons.

## Ship design

The design screen, the game's `D` key on the map, has these sections.

- **Slots**: the prototype and the six design slots, each with its copy and default-design controls.
- **The design's name** ("Scout"): hull size, image and tint while it is being built, then range, speed, cost, used and available space.
- **Combat Stats**: hit points, missile and beam defence, attack level, combat speed.
- **Engines**: the panel's description, the engine type ("Type, dropdown, Retros"), then its figures.
- **Components**: computer, armour, shield, ECM and manoeuvre, each with its whole row: "Maneuver, Class 1, Combat Speed 1, Space 1.9, Power 2.0, Cost 0.7". An empty part says only its description.
- **Weapons**: the four banks, each with its whole row ("Weapons 1, Nuclear Bomb, Count 3, Damage 3-12, Range 1, Space 140.3, Power 30.0, Cost 20.2, Ground Attacks Only"), then its count.
- **Special Devices**: the three slots, each with its row ("Special Devices 1, Reserve Fuel Tanks, Space 20.0, Power 0.0, Cost 2.0, Extends Ship Range by 3 light-years").

The ship image is a dropdown of its six pictures ("Ship image, dropdown, 3 of 6"); the tint is a list of the game's colour squares: `Enter` opens it, `Enter` on a colour picks it.
- **Buttons**: create, scrap, rename, clear and the auto-design actions.

On a part, `Left` and `Right` step through the choices (the game's mouse wheel on it), and `Enter` opens the game's picker for it. After every change the part's new value and the design's totals are read back: cost, space, speed and the others.

A design already in service is read only, as on screen, apart from its automation buttons, rename and scrap. Each automation button (Auto Scout, Auto Colonize, Auto Attack) is a toggle: `Enter` switches it, `Delete` switches it on with the governor's ship count, `Backslash` switches the governor's own automation. While it is on, its ship count follows as a slider ("Auto Scout ships, slider, 3 ships, own count"), then the governor's count.

Creating a design asks for its name in a text field: type it and press `Enter`.
