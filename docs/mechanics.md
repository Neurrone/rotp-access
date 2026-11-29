# ROTP mechanics, and the planned accessible approach for each

This explains the game's mechanics for the owner, who has not played it. Each section names the accessible approach (detail in plan.md). The game is a remake of Master of Orion 1 (1993).

1. **Galaxy and exploration.** Stars are scattered in open space. Each star system has one planet: its environment (terran, ocean, jungle ... barren, toxic, radiated), size, and special minerals (ultra-poor ... ultra-rich, artifacts). Unexplored stars show only their colour. Scouts reveal them.
   *Access:* the map cursor glance follows the game's fog rules. The scanner has an "unexplored" category, and "colonizable now / later" categories.
2. **Colonies and the five spending sliders.** Each colony splits its production between Ship (builds the chosen design), Defense (missile bases and planetary shield), Industry (factories), Ecology (cleans waste, grows population, terraforms) and Research. The five always total 100%, and sliders can be locked. A governor can automate this.
   *Access:* the colony side panel is examined with Tab, and each slider is an adjustable control that speaks its percentage and the game's result text (e.g. "+3 factories", "clean").
3. **Empire economy.** A tax rate moves money into a reserve, which can be sent to individual colonies. Security (anti-spy) and spy costs are a percentage of total production.
   *Access:* sliders on the Planets screen. The reserve transfer is a dialog with an amount control.
4. **Research.** There are six fields: Computers, Construction, Force Fields, Planetology, Propulsion and Weapons. You split research between them with sliders. Each field researches one chosen tech at a time. When a tech finishes, the game asks you to pick the next from a list, and what is on offer differs between species.
   *Access:* the allocation screen is a list of six slider rows (current project, progress, turns left). The "choose next tech" prompt is a list where each tech carries its description in the review buffer.
5. **Ship design.** There are six design slots. A design has a hull size (small to huge) that sets its space, plus an engine (speed), computer (accuracy), armor, shield, ECM, maneuver, up to 4 weapon types with counts, and up to 3 specials (colony module, reserve fuel, ...). Scrapping a design scraps its ships.
   *Access:* each component is a row that opens a picker list. Running totals (space left, cost, speed) are re-spoken after each change.
6. **Fleets and movement.** Ships appear in orbit at the colony that built them. Rally points auto-forward new ships. You pick how many ships of each design to send, then a destination star within fuel range. Travel takes whole turns. Fleets in flight can be redirected. Nebulae slow ships. Stargates link two of your systems in one turn.
   *Access:* select a fleet on the map, Tab into its panel to set counts, then Send enters target mode. The cursor glance then says "in range, 3 turns" or "out of range". Enter commits.
7. **Colonization.** A colony ship arriving at a planet you can live on asks "colonize?", then you name the colony.
   *Access:* a yes/no prompt, then a name field (a real text field, so typing works as normal).
8. **Troop transports and invasion.** You launch part of a colony's population as troops to an enemy planet. They only land if no armed enemy ships hold the orbit. The ground battle is fought automatically (troops against defenders). Winning captures the planet's factories, and sometimes techs (plunder).
   *Access:* transports use the same target mode as fleets. The ground battle is a cutscene, narrated round by round with the result.
9. **Bombardment.** An armed fleet over an enemy planet asks whether to bomb it, and what to target.
   *Access:* a prompt with options, then a spoken results page.
10. **Space combat.** When hostile fleets, planets or monsters meet at a star, you choose to fight it yourself, auto-resolve, "smart" resolve, or retreat.
    Fighting it yourself happens on a 10 x 8 grid. All ships of one design form one "stack" with a count. Stacks act in initiative order. On its turn a stack can move up to its combat speed in squares, fire each weapon at a target in range, use specials (teleport, cloak, ...), or retreat. A defended planet is also a stack. Missiles travel over several rounds. The battle ends after a set number of rounds or when one side is gone.
    *Access:* a grid cursor, and each cell speaks its occupant. When your stack's turn comes, its moves and ready weapons are spoken. Enter does the default action (move here / fire all), and Tab lists every action. Each action, and each AI turn, is narrated as "what changed": damage, losses and retreats.
11. **Diplomacy.** Each empire has a relation level and treaties: peace, non-aggression pact, alliance, trade treaty, tech exchange, offer aid, threaten, declare war, joint war. AIs send messages that need a reply, and incidents (spying, border violations) shift relations.
    *Access:* incoming messages are a spoken remark plus a numbered reply list. Player-initiated diplomacy works through the same menus. The races screen is tabs of lists.
12. **Espionage.** You set the number of spies per empire and their mission: hide, espionage or sabotage. Successful espionage lets you choose a tech to steal (and optionally frame another empire). Sabotage hits factories or missile bases, or incites rebellion.
    *Access:* sliders and choice rows on the intelligence tab. The mid-turn choices are list prompts.
13. **Galactic council.** Meets periodically once enough of the galaxy is known. Two leading candidates are voted on, with votes weighted by population. A winner wins the game, and you may accept or reject the ruling (rejecting means a final war).
    *Access:* the voter list is read, then your vote is a list of choices. The result and the ruling choice follow.
14. **News and random events.** GNN broadcasts report rankings and events (plague, supernova, comet, rebellion, monsters appearing, ...).
    *Access:* spoken, and kept in the event log.
15. **Monsters and Orion.** Monsters roam the map. The Orion system is guarded by a very strong ship protecting powerful tech.
    *Access:* monsters are map entities with their own scanner category.
16. **Turn flow.** Pressing Next Turn runs the turn. Along the way the game stops for each decision above (combat, colonize, bombard, diplomacy, research choice, council, espionage). Alerts such as "transports destroyed" appear on the map.
    *Access:* every pause is announced and answerable. Everything that happened goes into a reviewable event log, plus a turn summary.
17. **Management screens.** These are bulk views of the same things: Planets (a sortable colony table, multi-colony sliders), Fleets (filters and mass orders), Systems (map with Explore/Expand/Exploit/Exterminate views), History (turn replay), Races (status, diplomacy, intelligence, military).
    *Access:* tables with column headers, filter lists, and the map cursor reused where the screen is a map.
18. **Setup and options.** Species (with a custom-species editor), galaxy shape/size/difficulty/opponents, and about 75 option pages.
    *Access:* one generic engine reads every option the game defines (name, value, description, next/previous). That covers all option pages at once.
