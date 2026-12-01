package rotpa.module.game;

import java.awt.event.InputEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.IntPredicate;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

import rotp.model.empires.Empire;
import rotp.model.empires.SystemView;
import rotp.model.game.GameSession;
import rotp.ui.util.ParamFlagColor;
import rotpa.core.graph.CompositeKey;
import rotpa.core.graph.ControlId;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.graph.NodeVtable;
import rotpa.core.loc.Loc;

/**
 * A system's flags (the game's SystemView: up to four per system, as many as
 * its "Number of flags" option, each one of its colours or none), as
 * dropdowns (owner rulings 2026-12-01). With one flag in use: one dropdown
 * "Flag, dropdown, Red" (or "No flag"). With more: one per flag, "Flag 1, top
 * left", "Flag 2, top right", "Flag 3, bottom right", "Flag 4, bottom left"
 * (the positions the game's Auto-Flag options name). Each lists every colour
 * and "No flag"; choosing one steps the game's own flag click with that
 * flag's modifiers held (SystemView.getFlagId: none = 1, Ctrl = 2,
 * Ctrl+Shift = 3, Shift = 4) until it is current, so only that flag changes.
 * Delete is the game's middle click: it clears every flag; Shift+Delete is
 * its Shift+middle click, which re-applies Auto-Flag to a scouted system.
 */
public final class FlagChoice {
    private FlagChoice() {
    }

    /** The game's modifiers choosing each flag (index = flag id; SystemView.getFlagId). */
    private static final int[] MODS = {0, 0, InputEvent.CTRL_DOWN_MASK,
            InputEvent.CTRL_DOWN_MASK | InputEvent.SHIFT_DOWN_MASK, InputEvent.SHIFT_DOWN_MASK};

    /**
     * sysId: the system the control flags (negative: none shown); step: one
     * game click forward with these modifiers held (false: refused, said
     * already); reset: the game's middle click with these modifiers held
     * (null where the control has none); extraHints: the control's other
     * clicks, after Delete's (may be null); otherClicks: its other clicks
     * (button, mods), after Delete's (may be null).
     */
    public static void build(GraphBuilder b, ControlId id, final IntSupplier sysId, Object hotspot,
            Runnable onFocus, final IntPredicate step, final IntConsumer reset,
            final Supplier<List<String>> extraHints, final NodeVtable.Click otherClicks) {
        buildMany(b, id, () -> {
            int s = sysId.getAsInt();
            return s < 0 ? new int[0] : new int[] {s};
        }, hotspot, onFocus, step, reset, extraHints, otherClicks);
    }

    /**
     * As above, for a control acting on several systems at once (the
     * Colonies screen's selection: EmpireColonyFoundedPane's click sets the
     * first one's next colour on every one; owner ruling 2026-12-01): each
     * flag reads the colour they share, or the game's "Multiple" where they
     * differ; a choice says it was applied to them all ("Blue, on 4
     * colonies").
     */
    public static void buildMany(GraphBuilder b, ControlId id, final Supplier<int[]> systems, Object hotspot,
            Runnable onFocus, final IntPredicate step, final IntConsumer reset,
            final Supplier<List<String>> extraHints, final NodeVtable.Click otherClicks) {
        int count = count();
        for (int n = 1; n <= count; n++) {
            ControlId fid = n == 1 ? id : ControlId.structural(CompositeKey.of(id, "flag", n));
            one(b, fid, n, count, systems, hotspot, onFocus, step, reset, extraHints, otherClicks);
        }
    }

    private static void one(GraphBuilder b, ControlId id, final int flag, final int count,
            final Supplier<int[]> systems, Object hotspot, Runnable onFocus, final IntPredicate step,
            final IntConsumer reset, final Supplier<List<String>> extraHints, final NodeVtable.Click otherClicks) {
        final Supplier<String> value = () -> value(systems.get(), flag);
        CycleChoice.Source<Integer> src = new CycleChoice.Source<Integer>() {
            @Override
            public List<Integer> choices() {
                List<Integer> out = new ArrayList<Integer>();
                for (int c = 0; c < ParamFlagColor.flagCount; c++) {
                    out.add(c);
                }
                return out;
            }

            @Override
            public Integer current() {
                int c = commonColour(systems.get(), flag);
                return c < 0 ? null : c;
            }

            @Override
            public boolean step() {
                return step.test(MODS[flag]);
            }

            @Override
            public String name(Integer c) {
                return colour(c);
            }
        };
        Supplier<String> label = () -> count <= 1 ? Loc.get("ui", "flag.label")
                : Loc.get("ui", "flag.label.n", "n", flag, "position", Loc.get("ui", "flag.pos." + flag));
        Supplier<String> said = () -> onMany(systems.get(), value.get());
        CycleChoice.build(b, id, label, value, hotspot, onFocus, src, head -> {
            final NodeVtable.Click open = head.onClick;
            head.onClick = (button, mods) -> {
                if (button == 1 && mods == 0) {
                    open.click(button, mods);
                } else if (button == 2 && reset != null
                        && (mods & ~(InputEvent.SHIFT_DOWN_MASK | InputEvent.CTRL_DOWN_MASK)) == 0) {
                    reset.accept(mods);
                    CycleChoice.speakState(onMany(systems.get(), resetSaid(systems.get(), flag)));
                } else if (otherClicks != null) {
                    otherClicks.click(button, mods);
                }
            };
            Supplier<List<String>> hints = () -> {
                Hints h = Hints.of();
                if (reset != null) {
                    h.add("hint.delete", Loc.get("ui", count() <= 1 ? "empire.flag.reset" : "flag.clear_all"));
                    if (anyScouted(systems.get())) {
                        h.add("hint.shift_delete", Loc.get("ui", "flag.auto"));
                    }
                }
                List<String> out = new ArrayList<String>(h.lines());
                if (extraHints != null) {
                    out.addAll(extraHints.get());
                }
                return out;
            };
            head.announcements.add(rotpa.core.graph.NodeAnnouncement.kinded(() -> String.join(". ", hints.get()),
                    Hints.KIND));
            head.details = hints;
        }, said);
    }

    // What a change said: as is for one system, "Blue, on 4 colonies" for several.
    private static String onMany(int[] sys, String said) {
        if (sys.length <= 1 || said == null || said.isEmpty()) {
            return said;
        }
        return Loc.get("ui", "flag.on_many", "value", said, "count", sys.length);
    }

    private static boolean anyScouted(int[] sys) {
        for (int s : sys) {
            SystemView v = view(s);
            if (v != null && v.scouted()) {
                return true;
            }
        }
        return false;
    }

    // After the middle click: the flag's new value with one flag in use, else
    // "All flags cleared" or (Auto-Flag) every flag as read on the map.
    private static String resetSaid(int[] sys, int flag) {
        if (count() <= 1) {
            return value(sys, flag);
        }
        List<String> parts = colourList(sys);
        return parts.isEmpty() ? Loc.get("ui", "flag.cleared_all")
                : Loc.get("ui", parts.size() > 1 ? "map.flags" : "map.flag", "colours", String.join(", ", parts));
    }

    /** The number of flags the game shows per system (its "Number of flags" option, 1 to 4). */
    public static int count() {
        GameSession s = GameSession.instance();
        int n = s == null ? 1 : s.options().selectedFlagColorCount();
        return Math.max(1, Math.min(4, n));
    }

    /** One flag's colour index (0 = none); -1 when the system is not known. */
    public static int colourId(int sysId, int flag) {
        SystemView v = view(sysId);
        if (v == null) {
            return -1;
        }
        for (int c = 0; c < ParamFlagColor.flagCount; c++) {
            if (v.hasFlagColor(flag, c)) {
                return c;
            }
        }
        return 0;
    }

    /** One flag's dropdown value: its colour, or "No flag". */
    public static String value(int sysId, int flag) {
        return value(new int[] {sysId}, flag);
    }

    /** One flag's dropdown value over several systems: the colour they share, or the game's "Multiple". */
    static String value(int[] sys, int flag) {
        int c = commonColour(sys, flag);
        if (c == MIXED) {
            return GameText.t("FLEETS_MULTIPLE_DESIGNS");
        }
        return c < 0 ? "" : colour(c);
    }

    private static final int MIXED = -2;

    // The colour one flag has on every system shown; MIXED when they differ, -1 when none is known.
    private static int commonColour(int[] sys, int flag) {
        int common = -1;
        for (int s : sys) {
            int c = colourId(s, flag);
            if (c < 0) {
                continue;
            }
            if (common < 0) {
                common = c;
            } else if (common != c) {
                return MIXED;
            }
        }
        return common;
    }

    /**
     * The flags in use, in flag order up to the last one set, an unset one
     * among them as "none" (owner, 2026-12-01): "White", "White, none, Blue";
     * null when no flag in use is set. Only the flags the game draws (1 to
     * its flag count): one set beyond them is not read.
     */
    public static String colours(int sysId) {
        List<String> parts = colourList(new int[] {sysId});
        return parts.isEmpty() ? null : String.join(", ", parts);
    }

    // Over several systems a flag they do not share reads "Multiple".
    private static List<String> colourList(int[] sys) {
        List<String> parts = new ArrayList<String>();
        int last = 0;
        int count = count();
        for (int n = 1; n <= count; n++) {
            int c = commonColour(sys, n);
            if (c > 0 || c == MIXED) {
                last = n;
            }
        }
        for (int n = 1; n <= last; n++) {
            int c = commonColour(sys, n);
            parts.add(c == MIXED ? GameText.t("FLEETS_MULTIPLE_DESIGNS")
                    : c > 0 ? colour(c) : Loc.get("ui", "flag.none_slot"));
        }
        return parts;
    }

    /** "Flag: White" or "Flags: White, none, Blue" (see {@link #colours}); null with no flag set. */
    public static String reading(int sysId) {
        List<String> parts = colourList(new int[] {sysId});
        if (parts.isEmpty()) {
            return null;
        }
        return Loc.get("ui", parts.size() > 1 ? "map.flags" : "map.flag", "colours", String.join(", ", parts));
    }

    /** A colour's name as the game labels it; 0 (none) as "No flag". */
    public static String colour(int c) {
        if (c <= 0) {
            return Loc.get("ui", "empire.flag.none");
        }
        List<String> names = imageNames();
        if (c >= names.size()) {
            return String.valueOf(c);
        }
        return GameText.t("FLAG_COLOR_" + names.get(c).replace("Flag_", "").toUpperCase());
    }

    /** The number of colours, none included (the game's cycle). */
    public static int colourCount() {
        return ParamFlagColor.flagCount;
    }

    private static List<String> imageNames() {
        List<String> l = Reflect.getStatic(SystemView.class, "flagImageNameList");
        return l != null ? l : Collections.<String>emptyList();
    }

    private static SystemView view(int sysId) {
        Empire pl = Empire.thePlayer();
        if (sysId < 0 || pl == null || pl.sv == null) {
            return null;
        }
        return pl.sv.view(sysId);
    }
}
