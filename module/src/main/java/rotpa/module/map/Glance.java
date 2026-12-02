package rotpa.module.map;

import java.util.ArrayList;
import java.util.List;

import rotp.model.colony.Colony;
import rotp.model.empires.Empire;
import rotp.model.galaxy.Ship;
import rotp.model.galaxy.ShipFleet;
import rotp.model.galaxy.SpaceMonster;
import rotp.model.galaxy.StarSystem;
import rotp.model.galaxy.Transport;
import rotp.model.planet.PlanetType;
import rotpa.core.loc.Loc;
import rotpa.core.map.MapEntity;
import rotpa.core.map.MapFrame;
import rotpa.core.map.MapIndex;
import rotpa.module.game.GameText;

/**
 * What the map says about a cell and the things in it, read from the game
 * as the player's empire knows it (fog of war: the player's system views,
 * the ships the player sees, destinations only where the game shows them).
 * The game's own words wherever the game has them (its side panel and fleet
 * panel labels); the mod's Loc only for the joints.
 */
final class Glance {
    private Glance() {
    }

    static final int SUMMARY_NAMES = 5;

    /** The cell glance: its things, own first, then the nebula; an empty cell is its coordinates. */
    static String cell(MapIndex index, int east, int north, int size) {
        return cell(index, east, north, size, null);
    }

    /** The cell glance with more parts (targeting's travel turns, a range word) before its coordinates. */
    static String cell(MapIndex index, int east, int north, int size, List<String> extra) {
        return cell(index, east, north, size, extra, null);
    }

    /**
     * As above; bands: a range band to say after an object's line, keyed by
     * the object (owner ruling 2026-12-01: in a cell whose objects fall in
     * different bands, the first object's and each differing one's); may be
     * null.
     */
    static String cell(MapIndex index, int east, int north, int size, List<String> extra,
            java.util.Map<Object, String> bands) {
        List<Thing> things = sorted(index.in(east, north, size));
        MapFrame f = index.frame();
        List<String> parts = new ArrayList<String>();
        if (size <= 1) {
            for (Thing t : things) {
                String band = bands == null ? null : bands.get(t.ref());
                parts.add(band == null ? line(t) : Loc.get("ui", "map.object_band", "line", line(t), "band", band));
            }
        } else {
            summary(things, parts);
        }
        if (extra != null) {
            parts.addAll(extra);
        }
        // The cell's coordinates always come last (owner ruling 2026-11-29),
        // alone on an empty cell.
        parts.add(coords(east, north));
        return String.join(". ", parts);
    }

    /** Things in reading order: the star, then fleets (the player's first), transports, monsters. */
    static List<Thing> sorted(List<MapEntity> entities) {
        List<Thing> out = new ArrayList<Thing>();
        for (Thing.Kind k : new Thing.Kind[] {Thing.Kind.SYSTEM, Thing.Kind.FLEET, Thing.Kind.TRANSPORT,
                Thing.Kind.MONSTER}) {
            for (int pass = 0; pass < 2; pass++) {
                for (MapEntity e : entities) {
                    Thing t = (Thing) e;
                    if (t.kind() != k) {
                        continue;
                    }
                    boolean own = owner(t) == GameMap.player().id;
                    if ((pass == 0) == own) {
                        out.add(t);
                    }
                }
            }
        }
        return out;
    }

    static int owner(Thing t) {
        switch (t.kind()) {
            case FLEET:
            case TRANSPORT:
            case MONSTER:
                return ((Ship) t.ref()).empId();
            case SYSTEM:
                return GameMap.player().sv.empId(((StarSystem) t.ref()).id);
            default:
                return Empire.NULL_ID;
        }
    }

    private static void summary(List<Thing> things, List<String> parts) {
        List<String> systems = new ArrayList<String>();
        int ownFleets = 0;
        int otherFleets = 0;
        int transports = 0;
        int monsters = 0;
        int pl = GameMap.player().id;
        for (Thing t : things) {
            switch (t.kind()) {
                case SYSTEM:
                    systems.add(name(t));
                    break;
                case FLEET:
                    if (owner(t) == pl) {
                        ownFleets++;
                    } else {
                        otherFleets++;
                    }
                    break;
                case TRANSPORT:
                    transports++;
                    break;
                case MONSTER:
                    monsters++;
                    break;
                default:
                    break;
            }
        }
        if (!systems.isEmpty()) {
            String names = String.join(", ", systems.subList(0, Math.min(SUMMARY_NAMES, systems.size())));
            if (systems.size() > SUMMARY_NAMES) {
                names = Loc.get("ui", "map.summary.more", "names", names, "count", systems.size() - SUMMARY_NAMES);
            }
            parts.add(Loc.plural("ui", "map.summary.systems", systems.size(), "names", names));
        }
        if (ownFleets > 0) {
            parts.add(Loc.plural("ui", "map.summary.own_fleets", ownFleets));
        }
        if (otherFleets > 0) {
            parts.add(Loc.plural("ui", "map.summary.other_fleets", otherFleets));
        }
        if (transports > 0) {
            parts.add(Loc.plural("ui", "map.summary.transports", transports));
        }
        if (monsters > 0) {
            parts.add(Loc.plural("ui", "map.summary.monsters", monsters));
        }
    }

    /** "3, -2": the cell's coordinates, east then north of the original homeworld. */
    static String coords(int east, int north) {
        return Loc.get("ui", "map.coords", "east", east, "north", north);
    }

    // ---- one thing ----

    /** A thing in full, as the glance says it. */
    static String line(Thing t) {
        String extra = MapHosts.extra(t.ref());
        if (extra == null && t.kind() == Thing.Kind.SYSTEM && MapHosts.shown() == null) {
            extra = starLabels((StarSystem) t.ref());
        }
        String base = baseLine(t);
        if (t.ref() != null && t.ref() == GalaxyMap.selectionObject()) {
            // The thing the game has selected (its side panel's subject; the map draws its box).
            base = Loc.get("ui", "map.selected", "line", base);
        }
        return extra == null || extra.isEmpty() ? base : base + ". " + extra;
    }

    private static String baseLine(Thing t) {
        switch (t.kind()) {
            case SYSTEM:
                return system((StarSystem) t.ref());
            case FLEET:
                return fleet((ShipFleet) t.ref());
            case TRANSPORT:
                return transport((Transport) t.ref());
            case MONSTER:
                return monster((SpaceMonster) t.ref());
            default:
                return nebulaName((rotp.model.galaxy.Nebula) t.ref());
        }
    }

    /**
     * What the main map writes under a colonized star in its "Data" star display
     * (StarSystem.drawName): the factories and bases of its "P: F: B:" box (the
     * population is already in the line), or the game's "No Data"; then the
     * player's shipyard project. Null where the map writes only the name.
     */
    static String starLabels(StarSystem sys) {
        rotp.ui.main.MainUI main = GameMap.mainUI();
        Empire pl = GameMap.player();
        int id = sys.id;
        if (main == null || !pl.sv.isColonized(id) || main.showSystemName(sys) || !main.showSystemData(sys)) {
            return null;
        }
        List<String> parts = new ArrayList<String>();
        int pop = pl.sv.isSpied(id) ? pl.sv.population(id) : 0;
        if (pop == 0) {
            parts.add(GameText.t("MAIN_SYSTEM_DETAIL_NO_DATA"));
        } else {
            parts.add(Loc.get("ui", "map.glance.population", "label", GameText.t("MAIN_COLONY_FACTORIES"),
                    "value", pl.sv.factories(id)));
            if (pl.sv.bases(id) > 0) {
                parts.add(Loc.get("ui", "map.glance.population", "label", GameText.t("MAIN_COLONY_BASES"),
                        "value", pl.sv.bases(id)));
            }
        }
        Colony c = sys.colony();
        if (c != null && c.empire() == pl && !main.map().showGridCircular()) {
            String project = c.shipyardProject();
            if (project != null && !project.isEmpty()) {
                parts.add(Loc.get("ui", "map.glance.labelled",
                        "label", GameText.t("MAIN_COLONY_SHIPYARD_CONSTRUCTION"), "value", project));
            }
        }
        return String.join(", ", parts);
    }

    /**
     * A thing as the scanner reads it: ships with their status and where
     * they are or go ("Alkari Fleet: 3 Fighters, Enemy, In orbit at Mirak
     * (2, 1)", "..., 3 turns to Sol (0, 0)"), anything else by its name.
     */
    static String scanName(Thing t) {
        switch (t.kind()) {
            case FLEET:
                return fleetAway((ShipFleet) t.ref());
            case TRANSPORT:
                return transport((Transport) t.ref());
            case MONSTER:
                return monster((SpaceMonster) t.ref());
            default:
                return name(t);
        }
    }

    /** A thing's short name, for lists (scanner, sweep, picker). */
    static String name(Thing t) {
        switch (t.kind()) {
            case SYSTEM:
                return systemName((StarSystem) t.ref());
            case FLEET:
                return fleetName((ShipFleet) t.ref());
            case TRANSPORT:
                return transportTitle((Transport) t.ref());
            case MONSTER:
                return ((SpaceMonster) t.ref()).name();
            default:
                return nebulaName((rotp.model.galaxy.Nebula) t.ref());
        }
    }

    /**
     * A nebula by the name the map draws on it (Nebula.name(), owner ruling
     * 2026-12-01): the game's "<star> Nebula" for the star it is named after
     * when the player knows that star's name, else its "NGC 64" with
     * "Nebula" after it ("NGC 64 Nebula"); a nebula the game gives no name
     * is "Nebula".
     */
    static String nebulaName(rotp.model.galaxy.Nebula n) {
        String drawn = n == null ? null : rotpa.module.game.Reflect.call(n, "name");
        if (drawn == null || drawn.isEmpty()) {
            return Loc.get("ui", "map.nebula");
        }
        Integer sysId = rotpa.module.game.Reflect.get(n, "sysId");
        boolean starNamed = sysId != null && sysId >= 0 && !GameMap.player().sv.knownName(sysId).isEmpty();
        return starNamed ? drawn : Loc.get("ui", "map.nebula.named", "name", drawn); // NEBULA_NAME already ends "Nebula"
    }

    // ---- systems ----

    /** The name the map labels the star with, or its colour for a star the player has no name for. */
    static String systemName(StarSystem sys) {
        Empire pl = GameMap.player();
        String name = pl.sv.knownName(sys.id);
        if (name == null || name.isEmpty()) {
            return Loc.get("ui", "map.star.unnamed", "colour", colour(sys));
        }
        return name;
    }

    static String colour(StarSystem sys) {
        return Loc.get("ui", "map.star.colour." + sys.starType().key());
    }

    /** The star as the side panel would describe it, in one line. */
    static String system(StarSystem sys) {
        Empire pl = GameMap.player();
        int id = sys.id;
        List<String> parts = new ArrayList<String>();
        String name = pl.sv.knownName(id);
        boolean scouted = pl.sv.isScouted(id);
        boolean named = name != null && !name.isEmpty();
        if (!scouted) {
            String star = Loc.get("ui", "map.star.unexplored", "colour", colour(sys));
            parts.add(named ? Loc.get("ui", "map.star.named", "name", name, "star", star) : star);
        } else {
            parts.add(named ? name : Loc.get("ui", "map.star.unnamed", "colour", colour(sys)));
        }
        if (pl.sv.isColonized(id) || scouted) {
            parts.add(pl.sv.descriptiveName(id));
        }
        if (pl.sv.isColonized(id)) {
            String pop = population(sys);
            if (pop != null) {
                parts.add(pop);
            }
        }
        if (scouted) {
            PlanetType pt = sys.planet().type();
            if (!pt.isAsteroids()) {
                String type = GameText.t(pt.key());
                if (!pl.sv.isColonized(id) && pl.canColonize(pt)) {
                    type = Loc.get("ui", "map.planet.colonizable", "type", type);
                }
                parts.add(type);
            }
            String size = planetSize(sys);
            if (size != null) {
                parts.add(size);
            }
            parts.addAll(traits(sys));
        } else if (pl.sv.isGuarded(id)) {
            parts.add(GameText.t("SYSTEMS_UNSCOUTED_GUARDED"));
        }
        parts.addAll(flags(sys));
        if (pl.sv.isColonized(id) && pl.sv.hasStargate(id)) {
            parts.add(Loc.get("ui", "map.stargate"));
        }
        return String.join(", ", parts);
    }

    /**
     * The side panel's picture pane (SystemGraphicPane, SystemPanel.drawPlanetInfo)
     * for an explored system, top-down as drawn, after the name and the heading of
     * the pane below it: treaty status, planet type, environment, resources and
     * artifacts, the event, the size (or "Pop 50/100" where the pane shows the
     * population), the incoming and outgoing transports, other empires' factories.
     * An unexplored system's pane is the cell's line.
     */
    static String panelLine(StarSystem sys, boolean showPopulation) {
        return panelLine(sys, showPopulation, true);
    }

    /** As above; heading: with the heading of the pane under the picture ("Mrrshan World"), where one is drawn. */
    static String panelLine(StarSystem sys, boolean showPopulation, boolean heading) {
        Empire pl = GameMap.player();
        int id = sys.id;
        if (!pl.sv.isScouted(id)) {
            return system(sys);
        }
        List<String> parts = new ArrayList<String>();
        String name = pl.sv.knownName(id);
        parts.add(name != null && !name.isEmpty() ? name : Loc.get("ui", "map.star.unnamed", "colour", colour(sys)));
        if (heading) {
            parts.add(pl.sv.descriptiveName(id));
        }
        int empId = pl.sv.empId(id);
        if (pl.sv.isColonized(id) && empId != pl.id) {
            if (pl.alliedWith(empId)) {
                parts.add(GameText.t("MAIN_FLEET_ALLY"));
            } else if (pl.atWarWith(empId)) {
                parts.add(GameText.t("MAIN_FLEET_ENEMY"));
            }
        }
        PlanetType pt = sys.planet().type();
        if (!pt.isAsteroids()) {
            String type = GameText.t(pt.key());
            if (!pl.sv.isColonized(id) && pl.canColonize(pt)) {
                type = Loc.get("ui", "map.planet.colonizable", "type", type);
            }
            parts.add(type);
        }
        if (pl.isEnvironmentHostile(sys)) {
            parts.add(GameText.t("PLANET_HOSTILE"));
        } else if (pl.isEnvironmentFertile(sys)) {
            parts.add(GameText.t("PLANET_FERTILE"));
        } else if (pl.isEnvironmentGaia(sys)) {
            parts.add(GameText.t("PLANET_GAIA"));
        }
        String res = resources(sys);
        if (!res.isEmpty()) {
            parts.add(res);
        }
        if (sys.hasEvent()) {
            parts.add(GameText.t(sys.eventKey()));
        }
        rotp.model.planet.Planet planet = sys.planet();
        if (showPopulation) {
            if (planet.maxSize() > 0) {
                int size = pl.sv.currentSize(id);
                int pop = pl.sv.population(id);
                if (pl.sv.isColonized(id) && pl.sv.colony(id).inRebellion()) {
                    parts.add(GameText.t("MAIN_PLANET_REBELLION"));
                } else if (size == pop) {
                    parts.add(GameText.t("MAIN_PLANET_POP", String.valueOf(pop)));
                } else {
                    parts.add(GameText.t("MAIN_PLANET_POP_SIZE", String.valueOf(pop), String.valueOf(size)));
                }
            }
        } else {
            String size = planetSize(sys);
            if (size != null) {
                parts.add(size);
            }
        }
        if (sys.canShowIncomingTransports()) {
            Colony c = sys.colony();
            if (c != null) {
                if (sys.empire() != pl) {
                    parts.add(GameText.t("MAIN_TRANSPORT_INCOMING_TROOP",
                            String.valueOf(c.playerPopApproachingSystem())));
                } else {
                    int sent = (int) c.inTransport();
                    int friend = c.playerPopApproachingSystem();
                    int enemy = c.enemyPopApproachingPlayerSystem();
                    if (friend > 0) {
                        String s = GameText.t("MAIN_TRANSPORT_INCOMING_POP", String.valueOf(friend));
                        if (sent > 0) {
                            s += GameText.t("MAIN_TRANSPORT_OUTGOING_POP", String.valueOf(-sent));
                        }
                        parts.add(s);
                    } else if (sent > 0) {
                        parts.add(GameText.t("MAIN_TRANSPORT_INCOMING_POP", String.valueOf(-sent)));
                    }
                    if (enemy > 0) {
                        parts.add(GameText.t("MAIN_TRANSPORT_INCOMING_TROOP", String.valueOf(enemy)));
                    }
                }
            }
        }
        if (sys.empire() == pl) {
            for (int e = 0; e < GameMap.galaxy().numEmpires(); e++) {
                if (planet.alienFactories(e) > 0) {
                    Empire emp = GameMap.galaxy().empire(e);
                    parts.add(emp.replaceTokens(GameText.t("MAIN_COLONY_ALIEN_FACTORIES",
                            String.valueOf(planet.alienFactories(e))), "alien"));
                }
            }
        }
        if (pl.sv.isColonized(id) && pl.sv.hasStargate(id)) {
            parts.add(Loc.get("ui", "map.stargate"));
        }
        parts.addAll(flags(sys));
        return String.join(", ", parts);
    }

    // SystemPanel.drawSystemResources: resources, artifacts, or both as "Artifacts + Rich".
    private static String resources(StarSystem sys) {
        rotp.model.planet.Planet planet = sys.planet();
        String res = "";
        if (planet.isResourceUltraPoor()) {
            res = GameText.t("PLANET_ULTRA_POOR");
        } else if (planet.isResourcePoor()) {
            res = GameText.t("PLANET_POOR");
        } else if (planet.isResourceUltraRich()) {
            res = GameText.t("PLANET_ULTRA_RICH");
        } else if (planet.isResourceRich()) {
            res = GameText.t("PLANET_RICH");
        }
        if (planet.isArtifact()) {
            String art = GameText.t(planet.isOrionArtifact() ? "PLANET_VESTIGES" : "PLANET_ARTIFACTS");
            res = res.isEmpty() ? art : art + " + " + res;
        }
        return res;
    }

    /** The planet size line of the system panel (SystemPanel.drawSystemSize). */
    static String planetSize(StarSystem sys) {
        Empire pl = GameMap.player();
        int id = sys.id;
        rotp.model.planet.Planet planet = sys.planet();
        if (planet.type().isAsteroids() || planet.maxSize() <= 0) {
            return null;
        }
        boolean ignoreWaste = planet.isColonized() && planet.empire().ignoresPlanetEnvironment();
        int size = planet.empire() != pl ? pl.sv.currentSize(id)
                : ignoreWaste ? (int) planet.currentSize() : (int) planet.sizeAfterWaste();
        if (pl.sv.isColonized(id) && pl.sv.colony(id) != null && pl.sv.colony(id).inRebellion()) {
            return GameText.t("MAIN_PLANET_REBELLION");
        }
        if (planet.currentSize() == planet.ultimateMaxSize()
                || (pl.sv.isColonized(id) && pl.sv.empire(id) != null && pl.sv.empire(id).isAI())) {
            return GameText.t("MAIN_PLANET_SIZE", String.valueOf(size));
        }
        return GameText.t("MAIN_PLANET_SIZE+", String.valueOf(size));
    }

    /** The colony's population as the game shows it to the player: own colonies always, others when spied. */
    static String population(StarSystem sys) {
        Empire pl = GameMap.player();
        int id = sys.id;
        String label = GameText.t("MAIN_COLONY_POPULATION");
        if (pl.sv.empId(id) == pl.id) {
            Colony c = sys.colony();
            if (c == null) {
                return null;
            }
            return Loc.get("ui", "map.glance.population", "label", label, "value", c.displayPopulation());
        }
        if (pl.sv.isSpied(id)) {
            return Loc.get("ui", "map.glance.population", "label", label, "value", pl.sv.population(id));
        }
        return null;
    }

    /** Resources, artifacts and environment, in the game's planet words (SystemPanel, scouting report). */
    static List<String> traits(StarSystem sys) {
        Empire pl = GameMap.player();
        int id = sys.id;
        List<String> out = new ArrayList<String>();
        if (pl.sv.isUltraPoor(id)) {
            out.add(GameText.t("PLANET_ULTRA_POOR"));
        } else if (pl.sv.isPoor(id)) {
            out.add(GameText.t("PLANET_POOR"));
        } else if (pl.sv.isRich(id)) {
            out.add(GameText.t("PLANET_RICH"));
        } else if (pl.sv.isUltraRich(id)) {
            out.add(GameText.t("PLANET_ULTRA_RICH"));
        }
        if (pl.sv.isOrionArtifact(id)) {
            out.add(GameText.t("PLANET_ORION"));
        } else if (pl.sv.isArtifact(id)) {
            out.add(GameText.t("PLANET_ARTIFACTS"));
        }
        if (pl.isEnvironmentHostile(sys)) {
            out.add(GameText.t("PLANET_HOSTILE"));
        } else if (pl.isEnvironmentFertile(sys)) {
            out.add(GameText.t("PLANET_FERTILE"));
        } else if (pl.isEnvironmentGaia(sys)) {
            out.add(GameText.t("PLANET_GAIA"));
        }
        return out;
    }

    /** The system's flags in use ("Flag: White", "Flags: White, none, Blue"), or nothing. */
    static List<String> flags(StarSystem sys) {
        String r = rotpa.module.game.FlagChoice.reading(sys.id);
        return r == null ? new ArrayList<String>() : java.util.Collections.singletonList(r);
    }

    // ---- ships ----

    static boolean contact(Ship sh) {
        Empire pl = GameMap.player();
        return sh.empId() == pl.id || pl.hasContacted(sh.empId());
    }

    /** The fleet panel's title: "Alkari Fleet", or "Unknown Fleet" before contact. */
    static String fleetTitle(ShipFleet fl) {
        if (fl instanceof SpaceMonster) {
            return ((SpaceMonster) fl).name();
        }
        if (!contact(fl)) {
            return GameText.t("MAIN_FLEET_TITLE_UNKNOWN");
        }
        return fl.empire().replaceTokens(GameText.t("MAIN_FLEET_TITLE"), "fleet");
    }

    /** Ships the player can count: all of their own; of others, the visible ones. */
    static int shipCount(ShipFleet fl) {
        Empire pl = GameMap.player();
        if (fl.empId() == pl.id) {
            return fl.numShips();
        }
        int n = 0;
        for (int c : fl.visibleShips(pl.id)) {
            n += Math.max(0, c);
        }
        return n;
    }

    static String ships(int n) {
        return Loc.plural("ui", "map.ships", n);
    }

    /**
     * The fleet named with what it holds, as its panel draws the stacks
     * (FleetPanel: visibleShips, one stack per design, cloaked designs
     * unseen; design names only after contact, else the hull size): "Human
     * Fleet: Colony Ship", "Human Fleet: 2 Destroyers", "Human Fleet: 2
     * Fighters, Destroyer" (owner, 2026-12-02).
     */
    static String fleetName(ShipFleet fl) {
        return fl instanceof SpaceMonster ? fleetTitle(fl)
                : fleetName(fl, fl.visibleShips(GameMap.player().id));
    }

    /** The fleet named with these counts per design (ships it sent off): "Human Fleet: Fighter". */
    static String fleetName(ShipFleet fl, int[] counts) {
        String ships = composition(fl, counts);
        return ships.isEmpty() ? fleetTitle(fl)
                : Loc.get("ui", "map.fleet.named", "fleet", fleetTitle(fl), "ships", ships);
    }

    /** The fleet's visible stacks in the panel's order: "2 Fighters, Destroyer". */
    static String composition(ShipFleet fl) {
        if (fl instanceof SpaceMonster) {
            return "";
        }
        return composition(fl, fl.visibleShips(GameMap.player().id));
    }

    // The stacks of these counts per design, by the fleet's designs.
    private static String composition(ShipFleet fl, int[] visible) {
        Empire pl = GameMap.player();
        boolean contact = fl.empire().isPlayer() || fl.empire().isMonster() || pl.hasContacted(fl.empId());
        List<String> out = new ArrayList<String>();
        for (int i = 0; i < visible.length; i++) {
            if (visible[i] <= 0) {
                continue;
            }
            rotp.model.ships.ShipDesign d = fl.design(i);
            if (d == null) {
                continue;
            }
            out.add(contact ? stack(d.name(), visible[i])
                    : Loc.plural("ui", "map.fleet.hull." + Math.max(0, Math.min(3, d.size())), visible[i]));
        }
        return String.join(", ", out);
    }

    // "Destroyer", "2 Destroyers": the design's own name, made plural as English does.
    private static String stack(String name, int n) {
        return n == 1 ? name : Loc.get("ui", "map.fleet.stack", "count", n, "name", plural(name));
    }

    static String plural(String name) {
        if (name == null || name.isEmpty()) {
            return name;
        }
        String lower = name.toLowerCase(java.util.Locale.ROOT);
        char last = lower.charAt(lower.length() - 1);
        if (!Character.isLetter(last)) {
            return name; // "Wasp 2": a name, not a noun
        }
        if (lower.endsWith("s") || lower.endsWith("x") || lower.endsWith("z") || lower.endsWith("ch")
                || lower.endsWith("sh")) {
            return name + "es";
        }
        if (last == 'y' && lower.length() > 1 && "aeiou".indexOf(lower.charAt(lower.length() - 2)) < 0) {
            return name.substring(0, name.length() - 1) + "ies";
        }
        return name + "s";
    }

    /**
     * The fleet as a cell reads it: its name and ships, Ally / Enemy, then
     * where it goes where the game shows it ("3 turns to Sol (0, 0)"), else
     * "In transit"; or "In orbit".
     */
    static String fleet(ShipFleet fl) {
        return fleet(fl, false);
    }

    /** The same with the star it orbits named ("In orbit at Mirak (2, 1)"): the scanner, the log. */
    static String fleetAway(ShipFleet fl) {
        return fleet(fl, true);
    }

    private static String fleet(ShipFleet fl, boolean where) {
        List<String> parts = new ArrayList<String>();
        parts.add(fleetName(fl));
        // The map draws a fleet known to be unarmed as a scout's small triangle,
        // without exhaust trails (owner, 2026-12-02).
        if (unarmed(fl)) {
            parts.add(Loc.get("ui", "map.fleet.unarmed"));
        }
        // Ally / Enemy for every other empire's fleet (owner ruling 2026-11-29:
        // affiliation read uniformly, though the panel draws it only under way).
        String relation = relation(fl);
        if (relation != null) {
            parts.add(relation);
        }
        parts.addAll(fleetStatus(fl, where));
        return String.join(", ", parts);
    }

    /**
     * Drawn as unarmed (ShipFleet.draw: the scout image): yours when no ship
     * is armed; another empire's only when every design in it has been
     * scanned and found unarmed (isPotentiallyArmed). Monsters are not.
     */
    static boolean unarmed(ShipFleet fl) {
        return !(fl instanceof SpaceMonster) && !fl.isPotentiallyArmed(GameMap.player());
    }

    // FleetGraphicPane's Ally / Enemy words, for any other empire's fleet.
    static String relation(ShipFleet fl) {
        Empire pl = GameMap.player();
        if (fl.empire().isPlayer() || fl.empire().isMonster()) {
            return null;
        }
        if (pl.alliedWith(fl.empId())) {
            return GameText.t("MAIN_FLEET_ALLY");
        }
        return pl.atWarWith(fl.empId()) ? GameText.t("MAIN_FLEET_ENEMY") : null;
    }

    /**
     * The fleet panel's picture pane (FleetGraphicPane) as drawn: its title,
     * then its status lines top-down (Ally/Enemy, In transit, to; or
     * Deployed, from, to; or In orbit, by).
     */
    static String fleetPanelLine(ShipFleet fl) {
        Empire pl = GameMap.player();
        List<String> parts = new ArrayList<String>();
        parts.add(fleetTitle(fl));
        if (fl.launched() || (fl.isDeployed() && !pl.knowETA(fl))) {
            String relation = relation(fl);
            if (relation != null) {
                parts.add(relation);
            }
            parts.add(GameText.t(fl.retreating() ? "MAIN_FLEET_RETREATING" : "MAIN_FLEET_IN_TRANSIT"));
            if (pl.knowETA(fl) && fl.hasDestination()) {
                parts.add(destination(fl.destSysId()));
            }
        } else if (fl.isDeployed()) {
            parts.add(GameText.t(fl.retreating() && fl.empire().isPlayer() ? "MAIN_FLEET_RETREATING"
                    : "MAIN_FLEET_DEPLOYED"));
            if (fl.system() != null) {
                parts.add(GameText.t("MAIN_FLEET_ORIGIN", pl.sv.knownName(fl.system().id)));
            }
            parts.add(destination(fl.destSysId()));
        } else {
            parts.add(GameText.t("MAIN_FLEET_IN_ORBIT"));
            if (fl.system() != null) {
                parts.add(GameText.t("MAIN_FLEET_LOCATION", pl.sv.knownName(fl.system().id)));
            }
        }
        return String.join(", ", parts);
    }

    /**
     * Where the fleet is and goes, where the game shows it: under way "3
     * turns to Sol (0, 0)" (after "Retreating" when it is), "In transit"
     * when the destination is hidden (owner, 2026-12-02: no "Scanners cannot
     * determine destination"); ordered out "Deployed, 3 turns to Sol (0,
     * 0)"; "In orbit", or with where "In orbit at Mirak (2, 1)".
     */
    static List<String> fleetStatus(ShipFleet fl, boolean where) {
        Empire pl = GameMap.player();
        List<String> parts = new ArrayList<String>();
        boolean know = pl.knowETA(fl);
        if (fl.launched() || (fl.isDeployed() && !know)) {
            if (know && fl.hasDestination()) {
                if (fl.retreating()) {
                    parts.add(GameText.t("MAIN_FLEET_RETREATING"));
                }
                parts.add(turnsTo(fl.travelTurnsRemainingAdjusted(), fl.destSysId()));
            } else if (fl.retreating()) {
                parts.add(GameText.t("MAIN_FLEET_RETREATING"));
            } else if (!fl.inTransit()) {
                // Leaving a star, destination hidden: the cell holds the star, so say it moves.
                parts.add(GameText.t("MAIN_FLEET_IN_TRANSIT"));
            }
            // Between stars with a hidden destination: nothing; being there says it moves
            // (owner, 2026-12-02: "In transit" there is noise).
        } else if (fl.isDeployed()) {
            parts.add(GameText.t(fl.retreating() && fl.empire().isPlayer() ? "MAIN_FLEET_RETREATING"
                    : "MAIN_FLEET_DEPLOYED"));
            StarSystem dest = fl.destination();
            if (dest != null) {
                parts.add(turnsTo(fl.travelTurnsAdjusted(dest), dest.id));
            }
        } else {
            StarSystem at = fl.system();
            String place = where && at != null ? place(at.id) : null;
            parts.add(place == null ? GameText.t("MAIN_FLEET_IN_ORBIT")
                    : Loc.get("ui", "map.fleet.orbit_at", "orbit", GameText.t("MAIN_FLEET_IN_ORBIT"), "place", place));
        }
        return parts;
    }

    /** "3 turns to Sol (0, 0)" (owner, 2026-12-02): under way, where to and how long, in one. */
    static String turnsTo(int turns, int sysId) {
        String place = place(sysId);
        return Loc.plural("ui", "map.turns_to", Math.max(0, turns), "place",
                place == null ? GameText.t("MAIN_UNSCOUTED") : place);
    }

    /**
     * "to <the destination as its cell names it> (x, y)" (owner ruling
     * 2026-11-29): its known name, else "unexplored red star" (or "red star"
     * when scouted without a name), always with its coordinates; the game's
     * own "to %1".
     */
    static String destination(int sysId) {
        String place = place(sysId);
        return place == null ? GameText.t("MAIN_FLEET_DEST_UNSCOUTED") : GameText.t("MAIN_FLEET_DESTINATION", place);
    }

    /** A system named as its cell names it, with its coordinates: "unexplored red star (3, 4)". */
    static String place(int sysId) {
        Empire pl = GameMap.player();
        StarSystem sys = GameMap.galaxy().system(sysId);
        if (sys == null) {
            return null;
        }
        String name = pl.sv.knownName(sysId);
        String star = name != null && !name.isEmpty() ? name
                : Loc.get("ui", pl.sv.isScouted(sysId) ? "map.star.unnamed" : "map.star.unexplored",
                        "colour", colour(sys));
        MapFrame f = GameMap.frame();
        return Loc.get("ui", "map.place.at", "place", star,
                "coords", coords(GameMap.cellEast(f, sys.x()), GameMap.cellNorth(f, sys.y())));
    }

    static String eta(int turns) {
        return Loc.plural("ui", "map.eta", Math.max(0, turns));
    }

    static String transportTitle(Transport tr) {
        if (!contact(tr)) {
            return GameText.t("MAIN_FLEET_TITLE_UNKNOWN");
        }
        return tr.empire().replaceTokens(GameText.t("MAIN_TRANSPORTS_EMPIRE"), "empire");
    }

    /** The transport panel: who, how many, where to and when, where the game shows it. */
    static String transport(Transport tr) {
        Empire pl = GameMap.player();
        List<String> parts = new ArrayList<String>();
        parts.add(transportTitle(tr));
        parts.add(GameText.t("MAIN_TRANSPORTS_COUNT", String.valueOf(tr.launchSize())));
        if (pl.knowETA(tr) && tr.destination() != null) {
            parts.add(turnsTo(tr.travelTurnsRemainingAdjusted(), tr.destSysId()));
        }
        return String.join(", ", parts);
    }

    static String monster(SpaceMonster m) {
        Empire pl = GameMap.player();
        List<String> parts = new ArrayList<String>();
        parts.add(m.name());
        if (m.inTransit()) {
            if (pl.knowETA(m) && m.destSysId() >= 0) {
                parts.add(turnsTo(m.travelTurnsRemainingAdjusted(), m.destSysId()));
            }
        } else {
            parts.add(GameText.t("MAIN_FLEET_IN_ORBIT"));
        }
        return String.join(", ", parts);
    }

    /**
     * A scanner scope with its item: "Systems, yours. Sol, ...". A
     * subcategory named as its category ("Valid destinations") is said once
     * (owner ruling 2026-11-29).
     */
    static String scope(String category, String sub, String item) {
        if (sub == null || sub.trim().isEmpty() || sub.trim().equalsIgnoreCase(category == null ? "" : category.trim())) {
            return Loc.get("ui", "scan.scope.single", "category", category, "item", item);
        }
        return Loc.get("ui", "scan.scope", "category", category, "sub", sub, "item", item);
    }
}
