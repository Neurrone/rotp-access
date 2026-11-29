package rotpa.module.combat;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import rotp.model.combat.CombatStack;
import rotp.model.combat.ShipCombatManager;
import rotpa.contracts.ModLog;
import rotpa.core.buffers.EventLog;
import rotpa.core.loc.Loc;
import rotpa.module.game.GameText;
import rotpa.module.settings.Events;

/**
 * What happened in the battle, said as the difference between two snapshots
 * of every drawn stack (snd-access's CombatChanges principle: never a case
 * per weapon or effect). A segment is one stack's turn: it opens when a stack
 * becomes the active one and closes when another does, or when the player's
 * own action returns. The AI's stack turns run on the EDT inside the call
 * that ended the player's turn, painting as they go; the battle screen's
 * paint hook observes there, so each AI stack's turn is said as it ends,
 * queued behind what is being said. The player's own action is said at once.
 */
final class Narrator {
    /** One stack as the screen showed it. */
    private static final class Snap {
        String name;
        boolean missile;
        boolean colony;
        int num;
        int hits;
        int max;
        int x;
        int y;
        boolean stasis;
        boolean destroyed;
        String target;
        int pop;
        int factories;
    }

    private final EventLog events;
    private ShipCombatManager mgr;
    private Map<CombatStack, Snap> base;
    private CombatStack actor;
    private String actorName;
    private boolean reportEmpty;

    Narrator(EventLog events) {
        this.events = events;
    }

    /** A new battle (or none): forget everything. */
    void reset(ShipCombatManager m) {
        mgr = m;
        base = null;
        actor = null;
        actorName = null;
    }

    /**
     * A look at the battle: when the active stack changed since the last
     * look, the turn that ended is said, queued. EDT only.
     */
    void observe() {
        if (mgr == null || mgr.autoResolve) {
            if (mgr != null && mgr.autoResolve) {
                base = null; // auto-resolve: the results page says it all
            }
            return;
        }
        try {
            CombatStack cur = mgr.currentStack();
            if (base == null) {
                open(cur);
                return;
            }
            if (cur != actor) {
                // The player's own turn is feedback to a key: said at once.
                close(actor != null && actor.isPlayer() && !actor.usingAI());
                open(cur);
            }
        } catch (RuntimeException e) {
            // The auto-play thread can change the stacks under a look; the next look reads again.
            ModLog.error("combat narration look failed", e);
        }
    }

    /**
     * Before the player's own action: close what came before, open the
     * player's segment. reportNone: an action aimed at something (a shot, a
     * move) says so when it changed nothing, as a miss does.
     */
    void beforeAction(boolean reportNone) {
        observe();
        if (mgr != null) {
            open(mgr.currentStack());
            reportEmpty = reportNone;
        }
    }

    void beforeAction() {
        beforeAction(false);
    }

    /** After the player's action returned: say what it (and the turns it led to) changed, at once. */
    void afterAction() {
        if (mgr == null || base == null) {
            return;
        }
        close(true);
        open(mgr.currentStack());
    }

    private void open(CombatStack cur) {
        reportEmpty = false;
        actor = cur;
        actorName = cur == null ? null : Battle.name(cur);
        base = snap();
    }

    private void close(boolean interrupt) {
        List<String> changes = diff(base, snap());
        if (changes.isEmpty()) {
            if (interrupt && reportEmpty && actorName != null) {
                // The player's own action changed nothing on the grid (a miss): say so.
                events.say(Events.COMBAT, Loc.get("ui", "combat.no_change", "name", actorName), true);
            }
            return;
        }
        String text = String.join(". ", changes);
        String line = actorName == null ? text : Loc.get("ui", "combat.turn_of", "name", actorName, "changes", text);
        events.say(Events.COMBAT, line, interrupt);
    }

    private Map<CombatStack, Snap> snap() {
        Map<CombatStack, Snap> out = new IdentityHashMap<CombatStack, Snap>();
        for (CombatStack st : Battle.drawn(mgr)) {
            Snap s = new Snap();
            s.name = Battle.name(st);
            s.missile = st.isMissile();
            s.colony = st.isColony();
            s.num = st.num;
            s.hits = (int) Math.ceil(st.hits());
            s.max = (int) Math.ceil(st.maxStackHits());
            s.x = Battle.col(st);
            s.y = Battle.row(st);
            s.stasis = st.inStasis;
            s.destroyed = st.destroyed();
            s.target = st.isMissile() && st.target != null ? Battle.name(st.target) : null;
            if (st.isColony()) {
                rotp.model.colony.Colony c = ((rotp.model.combat.CombatStackColony) st).colony;
                s.pop = (int) Math.ceil(c.population());
                s.factories = (int) Math.ceil(c.industry().factories());
            }
            out.put(st, s);
        }
        return out;
    }

    // Every change between the two pictures, stack by stack: gone, new, fewer, damaged, moved, held.
    private List<String> diff(Map<CombatStack, Snap> before, Map<CombatStack, Snap> after) {
        Map<String, String> lines = new LinkedHashMap<String, String>();
        List<String> out = new ArrayList<String>();
        for (Map.Entry<CombatStack, Snap> e : before.entrySet()) {
            Snap b = e.getValue();
            Snap a = after.get(e.getKey());
            CombatStack st = e.getKey();
            if (a == null) {
                if (b.missile) {
                    out.add(Loc.get("ui", "combat.change.missiles_gone", "name", b.name));
                } else if (st.destroyed()) {
                    out.add(Loc.get("ui", "combat.change.destroyed", "name", b.name));
                } else if (!st.visible) {
                    out.add(Loc.get("ui", "combat.change.vanished", "name", b.name));
                } else {
                    out.add(Loc.get("ui", "combat.change.retreated", "name", b.name));
                }
                continue;
            }
            List<String> parts = new ArrayList<String>();
            if (a.num < b.num && !a.missile) {
                parts.add(Loc.plural("ui", "combat.change.lost", b.num - a.num, "left", a.num));
            } else if (a.num != b.num) {
                parts.add(Battle.count(st));
            }
            if (!a.missile && (a.hits != b.hits || a.max != b.max)) {
                parts.add(Battle.hits(st));
            }
            if (!a.missile && (a.x != b.x || a.y != b.y)) {
                parts.add(Loc.get("ui", "combat.change.moved", "position", Battle.position(a.x, a.y)));
            }
            if (a.colony && a.pop != b.pop) {
                parts.add(Battle.labelled("SHIP_COMBAT_COLONY_POPULATION", String.valueOf(a.pop)));
            }
            if (a.colony && a.factories != b.factories) {
                parts.add(Battle.labelled("SHIP_COMBAT_COLONY_FACTORIES", String.valueOf(a.factories)));
            }
            if (a.stasis != b.stasis) {
                parts.add(a.stasis ? GameText.t("SHIP_COMBAT_STASIS") : Loc.get("ui", "combat.change.stasis_end"));
            }
            if (a.destroyed && !b.destroyed) {
                parts.add(GameText.t("SHIP_COMBAT_DESTROYED"));
            }
            if (!parts.isEmpty()) {
                // The acting stack's own changes follow its name at the head of the line.
                out.add(st == actor ? String.join(", ", parts)
                        : Loc.get("ui", "combat.change.stack", "name", a.name, "changes", String.join(", ", parts)));
            }
        }
        for (Map.Entry<CombatStack, Snap> e : after.entrySet()) {
            if (before.containsKey(e.getKey())) {
                continue;
            }
            Snap a = e.getValue();
            if (a.missile) {
                out.add(Loc.get("ui", "combat.change.launched", "name", a.name, "count", Battle.count(e.getKey()),
                        "target", a.target == null ? "" : a.target));
            } else {
                out.add(Loc.get("ui", "combat.change.appeared", "name", a.name,
                        "position", Battle.position(a.x, a.y)));
            }
        }
        for (String s : out) {
            lines.put(s, s);
        }
        return new ArrayList<String>(lines.values());
    }
}
