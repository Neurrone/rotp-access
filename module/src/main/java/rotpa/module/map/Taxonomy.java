package rotpa.module.map;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

import rotp.model.empires.Empire;
import rotp.model.empires.SystemInfo;
import rotp.model.galaxy.Ship;
import rotp.model.galaxy.ShipFleet;
import rotp.model.galaxy.StarSystem;
import rotp.model.galaxy.Transport;
import rotpa.core.loc.Loc;
import rotpa.core.map.MapEntity;
import rotpa.core.map.ScannerCategory;
import rotpa.module.game.FlagChoice;

/**
 * The scanner's categories over the map's things (plan section 4), built
 * fresh for each press from the player's live view: systems (yours, allied,
 * unowned explored, unexplored, colonizable now and later, special, Orion,
 * then one subcategory per other known empire, always last), fleets (yours,
 * yours idle, allied, enemy, others, monsters, heading for your systems),
 * transports, threatened systems, nebulae, flagged systems.
 */
final class Taxonomy {
    private Taxonomy() {
    }

    static final String SYSTEMS = "systems";
    static final String FLEETS = "fleets";
    static final String VALID = "valid";

    /** Every category; the scanner skips the empty ones. */
    static List<ScannerCategory> build() {
        return build(null);
    }

    /**
     * Every category; while targeting, "valid destinations" comes first,
     * sorted by the order's travel turns (then nearest first).
     */
    static List<ScannerCategory> build(final Targeting targeting) {
        final Empire pl = GameMap.player();
        final SystemInfo sv = pl.sv;
        List<ScannerCategory> out = new ArrayList<ScannerCategory>();
        if (targeting != null) {
            List<ScannerCategory.Sub> valid = new ArrayList<ScannerCategory.Sub>();
            valid.add(sub("valid", 0, sys(targeting::valid)));
            out.add(new ScannerCategory(VALID, () -> Loc.get("ui", "scan.cat.valid"), valid,
                    e -> kind(e) == Thing.Kind.SYSTEM ? targeting.sortKey((StarSystem) ((Thing) e).ref())
                            : Double.NaN));
        }

        List<ScannerCategory.Sub> systems = new ArrayList<ScannerCategory.Sub>();
        systems.add(sub("yours", 0, sys(s -> sv.empId(s.id) == pl.id)));
        systems.add(sub("allied", 1, sys(s -> {
            int e = sv.empId(s.id);
            return e != Empire.NULL_ID && e != pl.id && pl.alliedWith(e);
        })));
        systems.add(sub("unowned", 2, sys(s -> sv.isScouted(s.id) && !sv.isColonized(s.id))));
        systems.add(sub("unexplored", 3, sys(s -> !sv.isScouted(s.id))));
        systems.add(sub("colonizable_now", 4, sys(s -> colonizable(pl, s) && sv.inShipRange(s.id))));
        systems.add(sub("colonizable_later", 5, sys(s -> sv.isScouted(s.id) && !sv.isColonized(s.id)
                && !s.planet().type().isAsteroids() && !(colonizable(pl, s) && sv.inShipRange(s.id)))));
        systems.add(sub("special", 6, sys(s -> sv.isScouted(s.id) && (sv.isArtifact(s.id)
                || sv.isRich(s.id) || sv.isUltraRich(s.id)))));
        systems.add(sub("orion", 7, sys(s -> sv.isOrionArtifact(s.id))));
        systems.addAll(MapHosts.systemSubs()); // a host's own (the Fleets screen's rally points)
        int order = 100;
        for (final Empire emp : otherEmpires(pl)) {
            final int id = emp.id;
            systems.add(new ScannerCategory.Sub("empire." + id, () -> emp.raceName(), order++,
                    sys(s -> sv.empId(s.id) == id)));
        }
        out.add(ScannerCategory.of(SYSTEMS, () -> Loc.get("ui", "scan.cat.systems"), systems));

        List<ScannerCategory.Sub> fleets = new ArrayList<ScannerCategory.Sub>();
        fleets.add(sub("fleets.yours", 0, fleet(f -> f.empId() == pl.id)));
        final Set<ShipFleet> idle = new HashSet<ShipFleet>(pl.orderedIdleFleets());
        fleets.add(sub("fleets.idle", 1, fleet(idle::contains)));
        fleets.add(sub("fleets.allied", 2, fleet(f -> f.empId() != pl.id && pl.alliedWith(f.empId()))));
        fleets.add(sub("fleets.enemy", 3, fleet(f -> f.empId() != pl.id && pl.atWarWith(f.empId()))));
        fleets.add(sub("fleets.other", 4, fleet(f -> f.empId() != pl.id && !pl.alliedWith(f.empId())
                && !pl.atWarWith(f.empId()))));
        fleets.add(sub("fleets.monsters", 5, e -> kind(e) == Thing.Kind.MONSTER));
        fleets.add(sub("fleets.incoming", 6, e -> incoming(pl, e)));
        out.add(ScannerCategory.of(FLEETS, () -> Loc.get("ui", "scan.cat.fleets"), fleets));

        List<ScannerCategory.Sub> transports = new ArrayList<ScannerCategory.Sub>();
        transports.add(sub("transports.yours", 0, e -> kind(e) == Thing.Kind.TRANSPORT
                && ((Transport) ((Thing) e).ref()).empId() == pl.id));
        transports.add(sub("transports.others", 1, e -> kind(e) == Thing.Kind.TRANSPORT
                && ((Transport) ((Thing) e).ref()).empId() != pl.id));
        out.add(ScannerCategory.of("transports", () -> Loc.get("ui", "scan.cat.transports"), transports));

        final Set<StarSystem> threatened = new HashSet<StarSystem>(pl.orderedUnderAttackSystems(true, true));
        List<ScannerCategory.Sub> threats = new ArrayList<ScannerCategory.Sub>();
        threats.add(sub("threatened", 0, sys(threatened::contains)));
        out.add(ScannerCategory.of("threatened", () -> Loc.get("ui", "scan.cat.threatened"), threats));

        List<ScannerCategory.Sub> nebulae = new ArrayList<ScannerCategory.Sub>();
        nebulae.add(sub("nebulae", 0, e -> kind(e) == Thing.Kind.NEBULA));
        out.add(ScannerCategory.of("nebulae", () -> Loc.get("ui", "scan.cat.nebulae"), nebulae));

        out.add(ScannerCategory.of("flagged", () -> Loc.get("ui", "scan.cat.flagged"), flagged()));
        return out;
    }

    /**
     * Flagged systems (owner ruling 2026-12-01): one subcategory per flag in
     * use ("Flag 1": its flag 1 set, any colour), then one per colour on each
     * flag ("Flag 1: White"); with one flag in use, "Flag" and "Flag: White".
     * The scanner skips the empty ones.
     */
    private static List<ScannerCategory.Sub> flagged() {
        final int count = FlagChoice.count();
        List<ScannerCategory.Sub> flagged = new ArrayList<ScannerCategory.Sub>();
        int order = 0;
        for (int n = 1; n <= count; n++) {
            final int flag = n;
            flagged.add(new ScannerCategory.Sub("flagged." + n, () -> flagName(flag, count), order++,
                    sys(s -> FlagChoice.colourId(s.id, flag) > 0)));
        }
        for (int n = 1; n <= count; n++) {
            final int flag = n;
            for (int c = 1; c < FlagChoice.colourCount(); c++) {
                final int colour = c;
                flagged.add(new ScannerCategory.Sub("flagged." + n + "." + c,
                        () -> Loc.get("ui", "scan.sub.flag_colour", "flag", flagName(flag, count),
                                "colour", FlagChoice.colour(colour)),
                        order++, sys(s -> FlagChoice.colourId(s.id, flag) == colour)));
            }
        }
        return flagged;
    }

    private static String flagName(int flag, int count) {
        return count <= 1 ? Loc.get("ui", "flag.label") : Loc.get("ui", "scan.sub.flag_n", "n", flag);
    }

    /** The empires the player knows of other than the player, by id. */
    static List<Empire> otherEmpires(Empire pl) {
        List<Empire> out = new ArrayList<Empire>();
        for (Empire e : GameMap.galaxy().empires()) {
            if (e == null || e == pl || e.isMonster()) {
                continue;
            }
            // Contacted, or a colony of theirs scouted (the map labels it, "Human Homeworld",
            // before any contact): their systems are listed either way.
            boolean known = pl.hasContacted(e.id);
            for (int i = 0; !known && i < GameMap.galaxy().numStarSystems(); i++) {
                known = pl.sv.empId(i) == e.id;
            }
            if (known) {
                out.add(e);
            }
        }
        return out;
    }

    static boolean colonizable(Empire pl, StarSystem s) {
        SystemInfo sv = pl.sv;
        return sv.isScouted(s.id) && !sv.isColonized(s.id) && !s.planet().type().isAsteroids()
                && pl.canColonize(s.planet().type());
    }

    /** Another empire's fleet or a monster heading for one of the player's systems, where the game shows it. */
    static boolean incoming(Empire pl, MapEntity e) {
        Thing.Kind k = kind(e);
        if (k != Thing.Kind.FLEET && k != Thing.Kind.MONSTER && k != Thing.Kind.TRANSPORT) {
            return false;
        }
        Ship sh = (Ship) ((Thing) e).ref();
        if (sh.empId() == pl.id || !sh.inTransit() || !pl.knowETA(sh)) {
            return false;
        }
        int dest = sh.destSysId();
        return dest >= 0 && pl.sv.empId(dest) == pl.id;
    }

    static Thing.Kind kind(MapEntity e) {
        return e instanceof Thing ? ((Thing) e).kind() : null;
    }

    private static ScannerCategory.Sub sub(final String id, int order, Predicate<MapEntity> filter) {
        return new ScannerCategory.Sub(id, () -> Loc.get("ui", "scan.sub." + id), order, filter);
    }

    private static Predicate<MapEntity> sys(final Predicate<StarSystem> p) {
        return e -> kind(e) == Thing.Kind.SYSTEM && p.test((StarSystem) ((Thing) e).ref());
    }

    private static Predicate<MapEntity> fleet(final Predicate<ShipFleet> p) {
        return e -> kind(e) == Thing.Kind.FLEET && p.test((ShipFleet) ((Thing) e).ref());
    }
}
