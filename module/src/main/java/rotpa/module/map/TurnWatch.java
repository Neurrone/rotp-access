package rotpa.module.map;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import rotp.model.empires.Empire;
import rotp.model.galaxy.Galaxy;
import rotp.model.galaxy.Ship;
import rotp.model.galaxy.ShipFleet;
import rotp.model.galaxy.SpaceMonster;
import rotp.model.galaxy.StarSystem;
import rotp.model.game.GameSession;
import rotpa.contracts.ModLog;
import rotpa.core.buffers.EventLog;
import rotpa.core.loc.Loc;
import rotpa.module.game.GameText;
import rotpa.module.settings.Events;

/**
 * The turn as the player hears it: "turn processing" when the game starts
 * one, then the turn summary when control returns (plan 6.3, what the game
 * does not announce): a diff of what the player's empire saw at the end of
 * its turn against what it sees now. Newly seen fleets heading for the
 * player's systems with their ETA, the player's fleets that arrived, systems
 * that changed hands where visible, systems that came into or left ship
 * range, colonies newly under threat or no longer. The summary is spoken as
 * one line; each item is kept in the log as its own.
 *
 * <p>The baseline is taken while the player's turn is on (refreshed at most
 * every second, and never while the turn thread runs, which mutates the
 * model), so it is what the player last saw.</p>
 *
 * <p>Hot seat and play by email (plan 3.5): each seat has its own baseline,
 * taken while that seat plans, and its summary is said when its planning
 * opens again on a later turn (after the hand-off and its reports), diffed
 * against what that seat's empire sees now. The shared turn runs under the
 * hot-seat cover, so "turn processing" is not said (the cover says it).</p>
 */
final class TurnWatch {
    private static final long REFRESH_MS = 1000;

    private final EventLog events;
    private Snapshot before;
    private long takenAt;
    private boolean running;
    private Object game;
    // Hot seat: each seat's baseline and the turn it was taken on, by empire id.
    private final Map<Integer, Snapshot> seats = new HashMap<Integer, Snapshot>();
    private final Map<Integer, Integer> seatTurns = new HashMap<Integer, Integer>();

    TurnWatch(EventLog events) {
        this.events = events;
    }

    void tick() {
        Galaxy g = GameMap.galaxy();
        if (g != game) {
            game = g;
            before = null;
            seats.clear();
            seatTurns.clear();
            running = GameSession.performingTurn();
        }
        if (GameSession.instance().isHotSeat()) {
            seatTick(g);
            return;
        }
        boolean now = GameSession.performingTurn();
        // Whatever is logged goes under the turn the game is on as it is logged,
        // the turn the game's own pages name: a turn's early prompts (colony
        // ships that arrived, scouting) come before its clock advances, so
        // under the turn just ended, the rest under the new one (owner,
        // 2026-12-02). Nothing logged, no header.
        head(g.currentTurn());
        if (now && !running) {
            running = true;
            // Spoken, not kept: the log holds the turn's events, not its banner.
            events.announce(Events.TURN, Loc.get("ui", "turn.processing"), true);
            return;
        }
        if (!now && running) {
            running = false;
            summarize();
            return;
        }
        if (!now) {
            long t = System.currentTimeMillis();
            if (before == null || t - takenAt >= REFRESH_MS) {
                try {
                    before = Snapshot.take();
                    takenAt = t;
                } catch (RuntimeException e) {
                    ModLog.error("turn watch: snapshot failed", e);
                }
            }
        }
    }

    // A seat's planning: its baseline refreshed while it plans; the summary
    // when it plans again on a later turn. Only while that seat may plan
    // (HotSeatController.canEdit: no cover, no turn or report replay running,
    // the match not closed): after "Return to menu" a play-by-email game
    // stays loaded on the last viewer, who must not hear the turn resolved
    // for the others.
    private void seatTick(Galaxy g) {
        rotp.multiplayer.hotseat.HotSeatController c = GameSession.instance().hotSeatController();
        int seat = GameMap.player().id;
        if (GameSession.performingTurn() || c == null || !c.canEdit(seat)) {
            return;
        }
        int turn = g.currentTurn();
        Snapshot was = seats.get(seat);
        Integer at = seatTurns.get(seat);
        long t = System.currentTimeMillis();
        if (was != null && at != null && at < turn) {
            before = was;
            headed = Integer.MIN_VALUE; // each seat has its own log, so its own header
            summarize();
            seats.put(seat, before);
            seatTurns.put(seat, turn);
            return;
        }
        if (was == null || seat != lastSeat || t - takenAt >= REFRESH_MS) {
            try {
                seats.put(seat, Snapshot.take());
                seatTurns.put(seat, turn);
                takenAt = t;
                lastSeat = seat;
            } catch (RuntimeException e) {
                ModLog.error("turn watch: snapshot failed", e);
            }
        }
    }

    private int lastSeat = Integer.MIN_VALUE;

    private void summarize() {
        Snapshot after;
        try {
            after = Snapshot.take();
        } catch (RuntimeException e) {
            ModLog.error("turn watch: snapshot after the turn failed", e);
            events.announce(Events.TURN, turnText(), false); // spoken, not logged: the turn line alone tells nothing
            return;
        }
        List<String> items = before == null ? new ArrayList<String>() : diff(before, after);
        before = after;
        takenAt = System.currentTimeMillis();
        String head = turnText();
        if (items.isEmpty()) {
            // Spoken at the turn change, not kept: the event log holds events only (owner, 2026-12-01).
            events.announce(Events.TURN, head, false); // the turn alone: "No events" was noise (owner, 2026-12-01)
            return;
        }
        events.announce(Events.TURN, Loc.plural("ui", "turn.summary", items.size(), "turn", head,
                "items", String.join(". ", items)), false);
        // The turn's header line heads its events in the log (a quiet turn keeps nothing).
        head(GameMap.galaxy().currentTurn());
        for (String item : items) {
            events.keep(Events.TURN, item);
        }
    }

    // The turn whose header was last set (pending or already logged).
    private int headed = Integer.MIN_VALUE;

    // "Turn 7:" before the next line the log keeps, once per turn.
    private void head(int turn) {
        if (turn == headed) {
            return;
        }
        headed = turn;
        events.headNext(Loc.get("ui", "turn.log.head", "turn", GameText.t("MAIN_TURN_DISPLAY", String.valueOf(turn))));
    }

    private static String turnText() {
        Galaxy g = GameMap.galaxy();
        return Loc.get("ui", "glance.turn", "turn", GameText.t("MAIN_TURN_DISPLAY", String.valueOf(g.currentTurn())),
                "year", GameText.t("MAIN_YEAR_DISPLAY", String.valueOf(g.currentYear())));
    }

    // ---- the diff ----

    static List<String> diff(Snapshot a, Snapshot b) {
        List<String> out = new ArrayList<String>();
        Empire pl = GameMap.player();
        Galaxy g = GameMap.galaxy();
        // Newly heading for the player's systems.
        for (Map.Entry<Object, String> e : b.incoming.entrySet()) {
            if (!a.incoming.containsKey(e.getKey())) {
                // Where it is first, so the line's first coordinates are the ship's (owner, 2026-12-02).
                out.add(Loc.get("ui", "turn.incoming", "where", b.wheres.get(e.getKey()), "line", e.getValue()));
            }
        }
        // Other ships newly seen elsewhere (heading for the player's systems is said above).
        List<String> seen = new ArrayList<String>();
        for (Map.Entry<Object, String> e : b.others.entrySet()) {
            if (!a.others.containsKey(e.getKey()) && !b.incoming.containsKey(e.getKey())) {
                seen.add(e.getValue());
            }
        }
        // One line each (owner, 2026-12-02: no summaries).
        out.addAll(seen);
        // Other ships seen at both looks that changed cell: from where to where,
        // a star where the cell holds one, else the cell (owner, 2026-12-02).
        for (Map.Entry<Object, Long> e : b.cells.entrySet()) {
            Long was = a.cells.get(e.getKey());
            if (was != null && !was.equals(e.getValue())) {
                // Retreating now: it retreated there, as its panel says (owner, 2026-12-02).
                String key = b.retreating.contains(e.getKey()) ? "turn.retreated" : "turn.moved";
                out.add(Loc.get("ui", key, "ship", b.names.get(e.getKey()),
                        "from", a.wheres.get(e.getKey()), "to", b.wheres.get(e.getKey())));
            }
        }
        // The player's fleets that were under way and are now in orbit at their destination.
        for (Map.Entry<Object, Integer> e : a.ownMoving.entrySet()) {
            int dest = e.getValue();
            if (dest < 0 || b.ownMoving.containsKey(e.getKey())) {
                continue;
            }
            StarSystem sys = g.system(dest);
            if (sys != null && b.ownOrbiting.contains(dest)) {
                String fleet = a.ownNames.get(e.getKey());
                out.add(Loc.get("ui", "turn.arrived", "fleet", fleet == null ? "" : fleet, "place", Glance.place(dest)));
            }
        }
        // Systems that changed hands, as the player's view shows them.
        for (Map.Entry<Integer, Integer> e : b.owners.entrySet()) {
            int id = e.getKey();
            Integer was = a.owners.get(id);
            int now = e.getValue();
            if (was == null || was == now) {
                continue;
            }
            String name = Glance.place(id);
            if (now == pl.id) {
                out.add(Loc.get("ui", "turn.owner.yours", "system", name));
            } else if (was == pl.id) {
                out.add(now == Empire.NULL_ID ? Loc.get("ui", "turn.owner.lost", "system", name)
                        : Loc.get("ui", "turn.owner.lost_to", "system", name, "empire", race(now)));
            } else if (now == Empire.NULL_ID) {
                out.add(Loc.get("ui", "turn.owner.emptied", "system", name));
            } else if (was == Empire.NULL_ID && !a.scanned.contains(id)) {
                // Out of the player's scanners at the last look: the colony may
                // be old, only now seen (a scout came by), not newly founded.
                out.add(Loc.get("ui", "turn.owner.seen", "system", name, "empire", race(now)));
            } else if (was == Empire.NULL_ID) {
                out.add(Loc.get("ui", "turn.owner.colonized", "system", name, "empire", race(now)));
            } else {
                out.add(Loc.get("ui", "turn.owner.taken", "system", name, "empire", race(now)));
            }
        }
        // Ship range, in the side panel's bands: in range, with reserve fuel tanks, out.
        for (Map.Entry<Integer, Integer> e : b.range.entrySet()) {
            Integer was = a.range.get(e.getKey());
            int now = e.getValue();
            if (was == null || was == now) {
                continue;
            }
            String key = now == 2 ? "turn.range.in" : now == 1 ? "turn.range.reserve"
                    : was == 1 ? "turn.range.reserve.out" : "turn.range.out";
            out.add(Loc.get("ui", key, "system", Glance.place(e.getKey())));
        }
        // Threatened colonies (the game's F7 list).
        for (Integer id : b.threatened) {
            if (!a.threatened.contains(id)) {
                out.add(Loc.get("ui", "turn.threat.new", "system", Glance.place(id)));
            }
        }
        for (Integer id : a.threatened) {
            if (!b.threatened.contains(id) && b.owners.containsKey(id) && b.owners.get(id) == pl.id) {
                out.add(Loc.get("ui", "turn.threat.gone", "system", Glance.place(id)));
            }
        }
        return out;
    }

    private static String race(int empId) {
        Empire e = GameMap.galaxy().empire(empId);
        return e == null ? "" : e.raceName();
    }


    /** What the player's empire sees at one moment, reduced to what the diff compares. */
    static final class Snapshot {
        final Map<Object, String> incoming = new LinkedHashMap<Object, String>();
        final Map<Object, String> others = new LinkedHashMap<Object, String>();
        final Map<Object, Integer> ownMoving = new HashMap<Object, Integer>();
        // The player's fleets under way, named with their ships as they left.
        final Map<Object, String> ownNames = new HashMap<Object, String>();
        final Set<Integer> ownOrbiting = new HashSet<Integer>();
        final Map<Integer, Integer> owners = new HashMap<Integer, Integer>();
        // Each system's range band: 2 in range, 1 with reserve fuel tanks, 0 out.
        final Map<Integer, Integer> range = new HashMap<Integer, Integer>();
        // Other ships: the 1-ly cell each is in, where that is said, its name.
        final Map<Object, Long> cells = new HashMap<Object, Long>();
        final Map<Object, String> wheres = new HashMap<Object, String>();
        final Map<Object, String> names = new HashMap<Object, String>();
        // Other fleets retreating at this look (the fleet panel's "Retreating").
        final Set<Object> retreating = new HashSet<Object>();
        final Set<Integer> threatened = new HashSet<Integer>();
        // Systems within the player's scanners (Empire.canScanTo) at this look.
        final Set<Integer> scanned = new HashSet<Integer>();

        static Snapshot take() {
            Snapshot s = new Snapshot();
            Empire pl = GameMap.player();
            Galaxy g = GameMap.galaxy();
            for (int i = 0; i < g.numStarSystems(); i++) {
                StarSystem sys = g.system(i);
                if (sys == null || pl.hiddenSystem(sys)) {
                    continue;
                }
                s.owners.put(i, pl.sv.empId(i));
                if (pl.canScanTo(sys)) {
                    s.scanned.add(i);
                }
                s.range.put(i, pl.sv.inShipRange(i) ? 2 : pl.sv.inScoutRange(i) ? 1 : 0);
            }
            rotpa.core.map.MapFrame f = GameMap.frame();
            Map<Long, Integer> stars = new HashMap<Long, Integer>();
            for (int i = 0; i < g.numStarSystems(); i++) {
                StarSystem sys = g.system(i);
                if (sys != null && !pl.hiddenSystem(sys)) {
                    stars.put(cell(GameMap.cellEast(f, sys.x()), GameMap.cellNorth(f, sys.y())), i);
                }
            }
            for (ShipFleet fl : g.ships.allFleets(pl.id)) {
                if (fl == null || fl.isEmpty()) {
                    continue;
                }
                if (fl.inTransit() || fl.isDeployed()) {
                    s.ownMoving.put(fl, fl.destSysId());
                    s.ownNames.put(fl, Glance.fleetName(fl));
                } else if (fl.isOrbiting()) {
                    s.ownOrbiting.add(fl.sysId());
                }
            }
            List<Ship> visible = new ArrayList<Ship>(pl.visibleShips());
            for (SpaceMonster m : new ArrayList<SpaceMonster>(pl.visibleMonsters())) {
                visible.add(m);
            }
            for (Ship sh : visible) {
                if (sh == null || sh.empId() == pl.id) {
                    continue;
                }
                if (sh instanceof ShipFleet && !(sh instanceof SpaceMonster)
                        && (((ShipFleet) sh).isEmpty() || !((ShipFleet) sh).isActive())) {
                    continue;
                }
                if (!(sh instanceof SpaceMonster) && pl.alliedWith(sh.empId())) {
                    continue; // allies' comings and goings are not news
                }
                String line = line(sh);
                int east = GameMap.cellEast(f, sh.x());
                int north = GameMap.cellNorth(f, sh.y());
                long cell = cell(east, north);
                Integer star = stars.get(cell);
                String where = star != null ? Glance.place(star) : Glance.coords(east, north);
                s.others.put(sh, seenLine(sh, line, where));
                s.cells.put(sh, cell);
                s.wheres.put(sh, where);
                s.names.put(sh, name(sh));
                if (sh instanceof ShipFleet && ((ShipFleet) sh).launched() && ((ShipFleet) sh).retreating()) {
                    s.retreating.add(sh);
                }
                if (sh.inTransit() && pl.knowETA(sh) && sh.destSysId() >= 0 && pl.sv.empId(sh.destSysId()) == pl.id) {
                    s.incoming.put(sh, line);
                }
            }
            for (StarSystem sys : pl.orderedUnderAttackSystems(true, true)) {
                s.threatened.add(sys.id);
            }
            return s;
        }

        private static long cell(int east, int north) {
            return ((long) east << 32) ^ (north & 0xffffffffL);
        }

        private static String name(Ship sh) {
            if (sh instanceof SpaceMonster) {
                return ((SpaceMonster) sh).name();
            }
            if (sh instanceof ShipFleet) {
                return Glance.fleetName((ShipFleet) sh);
            }
            return Glance.transportTitle((rotp.model.galaxy.Transport) sh);
        }

        private static String line(Ship sh) {
            if (sh instanceof SpaceMonster) {
                return Glance.monster((SpaceMonster) sh);
            }
            if (sh instanceof ShipFleet) {
                return Glance.fleetAway((ShipFleet) sh);
            }
            return Glance.transport((rotp.model.galaxy.Transport) sh);
        }

        // "Newly seen: <ship>": a ship between stars says where first ("Newly
        // seen at (4, 0): ..."), so a line's first coordinates are where it
        // happened (the event list's Enter goes there).
        // A fleet in orbit says its star ("In orbit at Mirak (2, 1)"); a monster's
        // readout does not say where it is, so it always says where first (owner, 2026-12-02).
        private static String seenLine(Ship sh, String line, String where) {
            boolean orbiting = sh instanceof ShipFleet && !(sh instanceof SpaceMonster)
                    && ((ShipFleet) sh).isOrbiting() && ((ShipFleet) sh).system() != null;
            if (orbiting) {
                return Loc.get("ui", "turn.seen", "item", line);
            }
            return Loc.get("ui", "turn.seen.at", "coords", where, "item", line);
        }
    }
}
