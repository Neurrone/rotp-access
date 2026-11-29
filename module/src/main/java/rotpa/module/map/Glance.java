package rotpa.module.map;

import java.util.ArrayList;
import java.util.List;

import rotp.model.colony.Colony;
import rotp.model.empires.Empire;
import rotp.model.empires.SystemView;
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
        List<Thing> things = sorted(index.in(east, north, size));
        MapFrame f = index.frame();
        float[] box = GameMap.box(f, east, north, size);
        boolean nebula = GameMap.nebulaIn(box[0], box[1], box[2], box[3]);
        List<String> parts = new ArrayList<String>();
        if (size <= 1) {
            for (Thing t : things) {
                parts.add(line(t));
            }
        } else {
            summary(things, parts);
        }
        if (nebula) {
            parts.add(Loc.get("ui", "map.glance.nebula"));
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
                return nebulaName();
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

    /** A thing's short name, for lists (scanner, sweep, picker). */
    static String name(Thing t) {
        switch (t.kind()) {
            case SYSTEM:
                return systemName((StarSystem) t.ref());
            case FLEET:
                return fleetTitle((ShipFleet) t.ref()) + ", " + ships(shipCount((ShipFleet) t.ref()));
            case TRANSPORT:
                return transportTitle((Transport) t.ref());
            case MONSTER:
                return ((SpaceMonster) t.ref()).name();
            default:
                return nebulaName();
        }
    }

    static String nebulaName() {
        return Loc.get("ui", "map.nebula");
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

    /** The system's flags, each by its colour name ("flag Red"). */
    static List<String> flags(StarSystem sys) {
        List<String> out = new ArrayList<String>();
        Empire pl = GameMap.player();
        if (pl.sv.flagColorId(sys.id) <= 0) {
            return out;
        }
        SystemView v = pl.sv.view(sys.id);
        int count = Math.max(1, rotp.model.game.GameSession.instance().options().selectedFlagColorCount());
        for (int i = 1; i <= count; i++) {
            if (!v.hasFlag(i)) {
                continue;
            }
            String colour = flagColourName(v.getFlagColorName(i));
            out.add(Loc.get("ui", "map.flag", "colour", colour));
        }
        return out;
    }

    // The game's flag image names ("LtBlue") to its label keys (FLAG_COLOR_LTBLUE).
    static String flagColourName(String imageName) {
        return GameText.t("FLAG_COLOR_" + imageName.toUpperCase());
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

    /** The fleet as the fleet panel's header shows it: title, ships, status, destination and ETA where known. */
    static String fleet(ShipFleet fl) {
        List<String> parts = new ArrayList<String>();
        parts.add(fleetTitle(fl));
        parts.add(ships(shipCount(fl)));
        parts.addAll(fleetStatus(fl));
        // Ally / Enemy only where the fleet panel draws it: a fleet under way.
        String relation = relation(fl);
        if (relation != null) {
            parts.add(relation);
        }
        return String.join(", ", parts);
    }

    // FleetGraphicPane's Ally / Enemy line: drawn for another empire's fleet under way only.
    private static String relation(ShipFleet fl) {
        Empire pl = GameMap.player();
        boolean underWay = fl.launched() || (fl.isDeployed() && !pl.knowETA(fl));
        if (!underWay || fl.empire().isPlayer() || fl.empire().isMonster()) {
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

    /** Status lines of the fleet panel (FleetPanel's header), plus the ETA where the game gives one. */
    static List<String> fleetStatus(ShipFleet fl) {
        Empire pl = GameMap.player();
        List<String> parts = new ArrayList<String>();
        boolean know = pl.knowETA(fl);
        if (fl.launched() || (fl.isDeployed() && !know)) {
            parts.add(GameText.t(fl.retreating() ? "MAIN_FLEET_RETREATING" : "MAIN_FLEET_IN_TRANSIT"));
            if (know && fl.hasDestination()) {
                parts.add(destination(fl.destSysId()));
                parts.add(eta(fl.travelTurnsRemainingAdjusted()));
            } else if (!know) {
                // The fleet panel's red line (FleetPanel: !knowETA).
                parts.add(GameText.t("MAIN_FLEET_ETA_UNKNOWN"));
            }
        } else if (fl.isDeployed()) {
            parts.add(GameText.t(fl.retreating() && fl.empire().isPlayer() ? "MAIN_FLEET_RETREATING"
                    : "MAIN_FLEET_DEPLOYED"));
            parts.add(destination(fl.destSysId()));
            StarSystem dest = fl.destination();
            if (dest != null) {
                parts.add(eta(fl.travelTurnsAdjusted(dest)));
            }
        } else {
            parts.add(GameText.t("MAIN_FLEET_IN_ORBIT"));
        }
        return parts;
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
            String dest = place(tr.destSysId());
            parts.add(GameText.t("MAIN_TRANSPORTS_SHOW_DEST",
                    dest == null ? GameText.t("MAIN_UNSCOUTED") : dest,
                    String.valueOf(tr.travelTurnsRemainingAdjusted())));
        } else {
            parts.add(GameText.t("MAIN_FLEET_IN_TRANSIT"));
        }
        return String.join(", ", parts);
    }

    static String monster(SpaceMonster m) {
        Empire pl = GameMap.player();
        List<String> parts = new ArrayList<String>();
        parts.add(m.name());
        if (m.inTransit()) {
            parts.add(GameText.t("MAIN_FLEET_IN_TRANSIT"));
            if (pl.knowETA(m) && m.destSysId() >= 0) {
                parts.add(destination(m.destSysId()));
                parts.add(eta(m.travelTurnsRemainingAdjusted()));
            }
        } else {
            parts.add(GameText.t("MAIN_FLEET_IN_ORBIT"));
        }
        return String.join(", ", parts);
    }
}
