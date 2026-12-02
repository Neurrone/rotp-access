package rotpa.module.combat;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import rotp.model.combat.CombatStack;
import rotp.model.combat.ShipCombatManager;
import rotpa.contracts.ModLog;
import rotpa.core.loc.Loc;
import rotpa.module.game.GameText;
import rotpa.module.settings.Events;

/**
 * What happened in the battle, said as the difference between two snapshots
 * of every drawn stack (snd-access's CombatChanges principle: never a case
 * per weapon or effect). A segment is one stack's turn: it closes when the
 * game ends that stack's turn (ShipCombatManager.turnDone, seen as it
 * happens through the host's SYNC hook), or when the player's own action
 * returns. The AI's stack turns run on the EDT one after another inside the
 * call that ended the player's turn, so each is said as it ends, queued; the
 * player's own action is said at once. The game's auto-play runs the turns
 * on its own thread: there the per-frame look closes a segment whenever the
 * active stack has changed.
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

    private final CombatLog events;
    private ShipCombatManager mgr;
    private Map<CombatStack, Snap> base;
    private CombatStack actor;
    private String actorName;
    private boolean reportEmpty;
    // The words the game drew over stacks an attack did not damage, this segment
    // ("enemy Gecko at (5, 2), Miss"); the auto-play thread adds to it too.
    private final List<String> drawnResults = java.util.Collections.synchronizedList(new ArrayList<String>());

    Narrator(CombatLog events) {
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
            if (actor == null) {
                actor = cur; // the segment turnDone opened now has its stack
                actorName = cur == null ? null : label(cur);
                return;
            }
            if (cur != actor && mgr.autoComplete) {
                close(false);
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

    /** The game ends a stack's turn (EDT): what changed since the last segment closed was that turn's. */
    void turnDone(CombatStack st) {
        if (mgr == null || mgr.autoResolve || base == null || st == null) {
            return;
        }
        boolean report = reportEmpty && st == actor;
        actor = st;
        // Named where it stood when its turn began (the snapshot then), not where it ended.
        Snap start = base.get(st);
        actorName = start != null ? start.name : label(st);
        reportEmpty = report;
        // The player's own turn is feedback to a key: said at once; the AI's queued.
        close(st.isPlayer() && !st.usingAI());
        base = snap();
        actor = null; // the next stack; named when it is seen
        actorName = null;
        reportEmpty = false;
    }

    /** After the player's action returned: say what it (and the turns it led to) changed, at once. */
    void afterAction() {
        if (mgr == null || base == null) {
            return;
        }
        if (mgr.autoResolve) {
            base = null; // the rest was resolved at once: the results page says it
            return;
        }
        if (actor == null) {
            actor = mgr.currentStack();
            actorName = actor == null ? null : label(actor);
        }
        close(true);
        open(mgr.currentStack());
    }

    /**
     * The game drew result over target (CombatStack.drawAttackResult): a
     * damage figure ("-5", said through the hit points that changed) or the
     * word for an attack that did nothing, kept to be said with the segment.
     * Drawn only with the game's animations on, so said only then.
     */
    void attackResult(CombatStack target, float dmg, String result) {
        if (dmg > 0 || result == null || result.trim().isEmpty() || target == null) {
            return;
        }
        if (result.equals(GameText.t("SHIP_COMBAT_DESTROYED"))) {
            return; // the bomb's "Destroyed": the snapshots say what was destroyed
        }
        String line = Loc.get("ui", "combat.change.stack", "name", label(target), "changes", result.trim());
        synchronized (drawnResults) {
            if (!drawnResults.contains(line)) {
                drawnResults.add(line);
            }
        }
    }

    private void open(CombatStack cur) {
        drawnResults.clear();
        reportEmpty = false;
        actor = cur;
        actorName = cur == null ? null : label(cur);
        base = snap();
    }

    private void close(boolean interrupt) {
        List<String> changes = diff(base, snap());
        synchronized (drawnResults) {
            changes.addAll(drawnResults); // what the game drew where nothing changed: "Miss"
            drawnResults.clear();
        }
        if (changes.isEmpty()) {
            return; // nothing changed and the game drew nothing: nothing to say
        }
        String text = String.join(". ", changes);
        String line = actorName == null ? text : Loc.get("ui", "combat.turn_of", "name", actorName, "changes", text);
        events.say(line, interrupt);
    }

    // A stack as the narration names it: its design and the square it stood on
    // when the action began, so two stacks of one design stay apart and a
    // move says where it came from.
    private static String label(CombatStack st) {
        return Loc.get("ui", "combat.stack_at", "name", Battle.name(st),
                "position", Battle.position(Battle.col(st), Battle.row(st)));
    }

    private Map<CombatStack, Snap> snap() {
        Map<CombatStack, Snap> out = new IdentityHashMap<CombatStack, Snap>();
        for (CombatStack st : Battle.drawn(mgr)) {
            Snap s = new Snap();
            s.name = label(st);
            s.missile = st.isMissile();
            s.colony = st.isColony();
            s.num = st.num;
            s.hits = (int) Math.ceil(st.hits());
            s.max = (int) Math.ceil(st.maxStackHits());
            s.x = Battle.col(st);
            s.y = Battle.row(st);
            s.stasis = st.inStasis;
            s.destroyed = st.destroyed();
            s.target = st.isMissile() && st.target != null ? label(st.target) : null;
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
                } else if (st.isShip() && ((rotp.model.combat.CombatStackShip) st).retreatTarget() != null) {
                    out.add(Loc.get("ui", "combat.change.retreated", "name", b.name));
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
                // The acting stack's own changes come first, right after its
                // name at the head of the line; then the stacks it affected.
                if (st == actor) {
                    out.add(0, String.join(", ", parts));
                } else {
                    out.add(Loc.get("ui", "combat.change.stack", "name", a.name, "changes", String.join(", ", parts)));
                }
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
                out.add(Loc.get("ui", "combat.change.appeared", "name", Battle.name(e.getKey()),
                        "position", Battle.position(a.x, a.y)));
            }
        }
        for (String s : out) {
            lines.put(s, s);
        }
        return new ArrayList<String>(lines.values());
    }
}
