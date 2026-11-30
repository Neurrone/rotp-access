package rotpa.module.empire;

import java.awt.Color;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import rotp.model.colony.Colony;
import rotp.model.empires.Empire;
import rotp.model.empires.SystemView;
import rotp.model.galaxy.Ship;
import rotp.model.galaxy.ShipFleet;
import rotp.model.galaxy.StarSystem;
import rotp.ui.main.MainUI;
import rotp.ui.map.SystemsUI;
import rotpa.contracts.ModLog;
import rotpa.core.loc.Loc;
import rotpa.core.map.ScannerCategory;
import rotpa.module.game.Reflect;
import rotpa.module.map.MapHosts;

/**
 * The Systems screen's alert markers by kind: which of the game's branches
 * drew the coloured cross on a star (SystemsUI's exploreAlertColor,
 * expandAlertColor, exploitAlertColor, exterminateAlertColor), recomputed in
 * the game's branch order for the current tab and display mode, and checked
 * against the game's own alertColor: a star is a member only when the game
 * draws its marker now. A star the game marks that the branches here do not
 * explain is logged and kept under "Other alerts".
 *
 * <p>Expand and Exploit draw differently by the display mode
 * (options().displayYear()): the game's turn display keeps the original
 * logic, its year display marks every scouted system (its comments say the
 * reverse; the code is followed).</p>
 */
final class SystemAlerts {
    private SystemAlerts() {
    }

    static final int EXPLORE = 0;
    static final int EXPAND = 1;
    static final int EXPLOIT = 2;
    static final int EXTERMINATE = 3;

    /** A kind of marker: its tab, its display mode (null: both; true: year), its order and its colour. */
    enum Kind {
        EXPLORE_EVENT_YOURS(EXPLORE, null, "explore.event_yours", MainUI.redAlertC),
        EXPLORE_EVENT_OTHER(EXPLORE, null, "explore.event_other", MainUI.yellowAlertC),
        EXPLORE_GUARDED(EXPLORE, null, "explore.guarded", MainUI.redAlertC),
        EXPLORE_IN_RANGE(EXPLORE, null, "explore.in_range", MainUI.greenAlertC),
        EXPLORE_ENEMY(EXPLORE, null, "explore.enemy", MainUI.redAlertC),
        EXPLORE_NON_ALLY(EXPLORE, null, "explore.non_ally", MainUI.yellowAlertC),
        EXPLORE_TECH(EXPLORE, null, "explore.tech", MainUI.yellowAlertC),

        EXPAND_EVENT(EXPAND, false, "event_yours", MainUI.redAlertC),
        EXPAND_GUARDED(EXPAND, false, "expand.guarded", MainUI.redAlertC),
        EXPAND_NOW(EXPAND, false, "expand.now", MainUI.greenAlertC),
        EXPAND_TECH(EXPAND, false, "expand.tech", MainUI.yellowAlertC),
        EXPAND_NO_PLANET(EXPAND, false, "no_planet", MainUI.purpleAlertC),
        EXPAND_Y_CAN(EXPAND, true, "expand.can_type", MainUI.greenAlertC),
        EXPAND_Y_NO_PLANET(EXPAND, true, "no_planet", MainUI.purpleAlertC),
        EXPAND_Y_CANNOT(EXPAND, true, "expand.cannot", MainUI.redAlertC),

        EXPLOIT_EVENT(EXPLOIT, false, "exploit.event", MainUI.redAlertC),
        EXPLOIT_REBELLION(EXPLOIT, false, "exploit.rebellion", MainUI.redAlertC),
        EXPLOIT_WASTE(EXPLOIT, false, "exploit.waste", MainUI.redAlertC),
        EXPLOIT_CAPACITY(EXPLOIT, false, "exploit.capacity", null), // its band's colour
        EXPLOIT_Y_ARTIFACTS(EXPLOIT, true, "exploit.artifacts", MainUI.blueAlertC),
        EXPLOIT_Y_POOR(EXPLOIT, true, "exploit.poor", MainUI.redAlertC),
        EXPLOIT_Y_RICH(EXPLOIT, true, "exploit.rich", MainUI.greenAlertC),
        EXPLOIT_Y_NORMAL(EXPLOIT, true, "exploit.normal", MainUI.yellowAlertC),
        EXPLOIT_Y_NO_PLANET(EXPLOIT, true, "no_planet", MainUI.purpleAlertC),

        EXT_ENEMY_COLONY(EXTERMINATE, null, "ext.enemy_colony", MainUI.yellowAlertC),
        EXT_ORBIT_YOURS(EXTERMINATE, null, "ext.orbit_yours", MainUI.redAlertC),
        EXT_ORBIT_ALLY(EXTERMINATE, null, "ext.orbit_ally", MainUI.yellowAlertC),
        EXT_ORBIT_OTHER(EXTERMINATE, null, "ext.orbit_other", MainUI.yellowAlertC),
        EXT_INCOMING_YOURS(EXTERMINATE, null, "ext.incoming_yours", MainUI.redAlertC),
        EXT_INCOMING_ALLY(EXTERMINATE, null, "ext.incoming_ally", MainUI.yellowAlertC),
        EXT_TROOPS(EXTERMINATE, null, "ext.troops", MainUI.yellowAlertC),
        EXT_DEFENSE(EXTERMINATE, null, "ext.defense", MainUI.greenAlertC),

        OTHER(-1, null, "other", null);

        final int tab;
        final Boolean year;
        final String key;
        final Color color;

        Kind(int tab, Boolean year, String key, Color color) {
            this.tab = tab;
            this.year = year;
            this.key = key;
            this.color = color;
        }

        boolean shownIn(int t, boolean yearMode) {
            return this == OTHER || (tab == t && (year == null || year == yearMode));
        }

        /** What the marker means, in words ("Colonizable planet type"). */
        String text() {
            return Loc.get("ui", "scan.sub.alert." + key);
        }
    }

    /** The game's display mode: true when years are shown (Expand and Exploit mark differently). */
    static boolean yearMode(SystemsUI ui) {
        return ui.options().displayYear();
    }

    // Mismatches already logged (tab, mode and system), so a repeated press does not flood the log.
    private static final Set<String> LOGGED = new HashSet<String>();

    /**
     * The kind of marker the game draws on this star for the tab shown, or
     * null when it draws none. A star the game marks against what the game's
     * branches say here is logged and returned as OTHER.
     */
    static Kind of(SystemsUI ui, int tab, SystemView sv) {
        Color drawn = ui.alertColor(sv);
        boolean year = yearMode(ui);
        Kind k;
        try {
            k = classify(ui, tab, year, sv);
        } catch (RuntimeException e) {
            ModLog.error("systems alert: classifying system " + sv.sysId + " failed", e);
            k = null;
        }
        Color expected = k == null ? null : k == Kind.EXPLOIT_CAPACITY ? capacityColor(sv) : k.color;
        if (java.util.Objects.equals(drawn, expected)) {
            return k;
        }
        String id = tab + "/" + year + "/" + sv.sysId + "/" + k + "/" + drawn;
        if (LOGGED.add(id)) {
            ModLog.error("systems alert mismatch on tab " + tab + (year ? " (year display)" : " (turn display)")
                    + " at system " + sv.sysId + " " + sv.name() + ": the game draws " + drawn + ", the mod expects "
                    + k + " (" + expected + ")", null);
        }
        return drawn == null ? null : Kind.OTHER;
    }

    // The game's branches, in its order (SystemsUI.*AlertColor).
    private static Kind classify(SystemsUI ui, int tab, boolean year, SystemView sv) {
        switch (tab) {
            case EXPLORE:
                return explore(ui, sv);
            case EXPAND:
                return year ? expandYear(sv) : expandTurn(ui, sv);
            case EXPLOIT:
                return year ? exploitYear(sv) : exploitTurn(ui, sv);
            case EXTERMINATE:
                return exterminate(sv);
            default:
                return null;
        }
    }

    /** The active random event's status at a scouted system (SystemsUI.randomEventStatus), or "". */
    static String eventStatus(SystemsUI ui, SystemView sv) {
        String s = Reflect.call(ui, "randomEventStatus", new Class<?>[] {SystemView.class}, sv);
        return s == null ? "" : s;
    }

    private static Kind explore(SystemsUI ui, SystemView sv) {
        Empire pl = Empire.thePlayer();
        if (!eventStatus(ui, sv).isEmpty()) {
            return sv.empire() == pl ? Kind.EXPLORE_EVENT_YOURS : Kind.EXPLORE_EVENT_OTHER;
        }
        if (sv.scouted()) {
            return null;
        }
        if (sv.isGuarded()) {
            return Kind.EXPLORE_GUARDED;
        }
        if (sv.distance() <= pl.scoutRange()) {
            if (!sv.isColonized() || pl.alliedWith(sv.empId())) {
                return Kind.EXPLORE_IN_RANGE;
            }
            return pl.atWarWith(sv.empId()) ? Kind.EXPLORE_ENEMY : Kind.EXPLORE_NON_ALLY;
        }
        return pl.rangeTechNeededToScout(sv.sysId) != null ? Kind.EXPLORE_TECH : null;
    }

    private static Kind expandTurn(SystemsUI ui, SystemView sv) {
        if (!sv.scouted()) {
            return null;
        }
        Empire pl = Empire.thePlayer();
        if (!eventStatus(ui, sv).isEmpty() && sv.empire() == pl) {
            return Kind.EXPAND_EVENT;
        }
        if (sv.isColonized()) {
            return null;
        }
        Float range = Reflect.get(ui, "colonyShipRange");
        Map<Integer, Integer> guarded = Reflect.get(ui, "expandGuardedSystems");
        Map<Integer, Integer> enRoute = Reflect.get(ui, "expandEnRouteSystems");
        float dist = sv.distance();
        float shipRange = range == null ? pl.colonyShipRange() : range;
        if (dist <= shipRange && pl.canColonize(sv.sysId)) {
            if (guarded != null && guarded.containsKey(sv.sysId)) {
                return Kind.EXPAND_GUARDED;
            }
            if (enRoute != null && enRoute.containsKey(sv.sysId)) {
                return null;
            }
            return Kind.EXPAND_NOW;
        }
        String rangeTech = pl.rangeTechNeededToReach(sv.sysId);
        String envTech = pl.environmentTechNeededToColonize(sv.sysId);
        if ((rangeTech != null && envTech != null) || (envTech != null && dist <= shipRange)
                || (rangeTech != null && pl.canColonize(sv.sysId))) {
            return Kind.EXPAND_TECH;
        }
        return sv.planet().isEnvironmentNone() ? Kind.EXPAND_NO_PLANET : null;
    }

    private static Kind expandYear(SystemView sv) {
        if (!sv.scouted()) {
            return null;
        }
        Colony c = sv.colony();
        if (c != null && c.empire().isPlayer()) {
            return null;
        }
        if (Empire.thePlayer().canColonize(sv.sysId)) {
            return Kind.EXPAND_Y_CAN;
        }
        return sv.planet().isEnvironmentNone() ? Kind.EXPAND_Y_NO_PLANET : Kind.EXPAND_Y_CANNOT;
    }

    private static Kind exploitTurn(SystemsUI ui, SystemView sv) {
        if (sv.empire() != Empire.thePlayer()) {
            return null;
        }
        if (!eventStatus(ui, sv).isEmpty()) {
            return Kind.EXPLOIT_EVENT;
        }
        Colony col = sv.system().colony();
        if (col.inRebellion()) {
            return Kind.EXPLOIT_REBELLION;
        }
        if (col.creatingWaste()) {
            return Kind.EXPLOIT_WASTE;
        }
        return capacityPct(sv) < 100 ? Kind.EXPLOIT_CAPACITY : null;
    }

    /** The colony's production capacity as the game rounds it for its marker. */
    static int capacityPct(SystemView sv) {
        Colony col = sv.system().colony();
        return col == null ? 100 : (int) (100 * col.currentProductionCapacity());
    }

    private static Color capacityColor(SystemView sv) {
        int pct = capacityPct(sv);
        return pct < 20 ? MainUI.redAlertC : pct < 40 ? MainUI.orangeAlertC : pct < 60 ? MainUI.yellowAlertC
                : pct < 80 ? MainUI.limeAlertC : pct < 100 ? MainUI.greenAlertC : null;
    }

    private static Kind exploitYear(SystemView sv) {
        if (!sv.scouted()) {
            return null;
        }
        if (sv.planet().isEnvironmentNone()) {
            return Kind.EXPLOIT_Y_NO_PLANET;
        }
        if (sv.planet().isArtifact()) {
            return Kind.EXPLOIT_Y_ARTIFACTS;
        }
        if (sv.planet().isLowResource()) {
            return Kind.EXPLOIT_Y_POOR;
        }
        if (sv.planet().isHighResource()) {
            return Kind.EXPLOIT_Y_RICH;
        }
        return sv.planet().isResourceNormal() ? Kind.EXPLOIT_Y_NORMAL : null;
    }

    private static Kind exterminate(SystemView sv) {
        Empire pl = Empire.thePlayer();
        if (sv.distance() > pl.scoutRange()) {
            return null;
        }
        Empire sysEmp = sv.empire();
        int sysEmpId = sv.empId();
        if (pl.atWarWith(sysEmpId)) {
            return Kind.EXT_ENEMY_COLONY;
        }
        for (ShipFleet fl : sv.orbitingFleets()) {
            if (fl.isPotentiallyArmed(pl) && pl.atWarWith(fl.empId())) {
                if (sysEmp == null) {
                    return Kind.EXT_ORBIT_OTHER;
                }
                if (sysEmp.isPlayer()) {
                    return Kind.EXT_ORBIT_YOURS;
                }
                return pl.alliedWith(sysEmpId) ? Kind.EXT_ORBIT_ALLY : Kind.EXT_ORBIT_OTHER;
            }
        }
        if (pl.knowShipETA() && pl.alliedWith(sysEmpId)) {
            for (Ship sh : pl.visibleShips()) {
                if (sh != null && sh.destSysId() == sv.sysId && pl.atWarWith(sh.empId())
                        && sh.isPotentiallyArmed(pl)) {
                    return sysEmp.isPlayer() ? Kind.EXT_INCOMING_YOURS : Kind.EXT_INCOMING_ALLY;
                }
            }
        }
        if (sysEmp != pl && pl.transportsInTransit(sv.system()) > 0) {
            return Kind.EXT_TROOPS;
        }
        if (sysEmp == null || !sysEmp.isPlayer()) {
            return null;
        }
        return sv.colony().defense().isCompleted() ? null : Kind.EXT_DEFENSE;
    }

    /**
     * The scanner's first category on the Systems screen: the tab shown,
     * named as the game labels it, one subcategory per kind of marker it
     * draws in the current display mode. Built afresh for each press.
     */
    static ScannerCategory category(SystemsUI ui, int tab, String tabId, java.util.function.Supplier<String> label) {
        Empire pl = Empire.thePlayer();
        boolean year = yearMode(ui);
        final Map<StarSystem, Kind> kinds = new HashMap<StarSystem, Kind>();
        final Map<StarSystem, Integer> pct = new HashMap<StarSystem, Integer>();
        rotp.model.galaxy.Galaxy g = rotp.model.game.GameSession.instance().galaxy();
        for (int i = 0; i < g.numStarSystems(); i++) {
            SystemView sv = pl.sv.view(i);
            Kind k = of(ui, tab, sv);
            if (k != null) {
                kinds.put(sv.system(), k);
                if (k == Kind.EXPLOIT_CAPACITY) {
                    pct.put(sv.system(), capacityPct(sv));
                }
            }
        }
        List<ScannerCategory.Sub> subs = new ArrayList<ScannerCategory.Sub>();
        int order = 0;
        for (final Kind k : Kind.values()) {
            if (!k.shownIn(tab, year)) {
                continue;
            }
            subs.add(new ScannerCategory.Sub("alert." + k.name(), k::text, k == Kind.OTHER ? 99 : order++,
                    e -> k == kinds.get(MapHosts.system(e))));
        }
        return new ScannerCategory("systems.tab." + tabId, label, subs, e -> {
            Integer p = pct.get(MapHosts.system(e));
            return p == null ? 0 : p; // below full capacity: lowest first, then nearest
        });
    }
}
