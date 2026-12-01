package rotpa.module.game;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

import rotp.model.empires.Empire;
import rotp.model.empires.SystemView;
import rotp.model.game.GameSession;
import rotp.ui.util.ParamFlagColor;
import rotpa.core.graph.ControlId;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.graph.NodeVtable;
import rotpa.core.loc.Loc;

/**
 * A system's flag, as a dropdown (owner, 2026-12-01: every flag control is
 * one dropdown): "Flag, dropdown, Red" (or "no flag"); the list is the
 * colours the game's flag click cycles through, in its order (None first),
 * and choosing one steps the game's own click (left button: the next colour)
 * until it is current. The game's middle click (Delete) still removes the
 * flag where the control's game handles it. The game can show up to four
 * flags per system (its flag-count option, set with Ctrl/Shift held); the
 * plain click sets the first, so the dropdown is the first flag, and any
 * other flag the system carries is read after its colour.
 */
public final class FlagChoice {
    private FlagChoice() {
    }

    /**
     * sysId: the system the control flags (negative: none shown); step: one
     * game click forward (false: refused, said already); reset: the game's
     * middle click (null where the control has none); extraHints: the
     * control's other clicks, after Delete's (may be null); onClick: its
     * other clicks (button, mods), after Delete's (may be null).
     */
    public static void build(GraphBuilder b, ControlId id, final IntSupplier sysId, Object hotspot,
            Runnable onFocus, final BooleanSupplier step, final Runnable reset,
            final Supplier<List<String>> extraHints, final NodeVtable.Click otherClicks) {
        final Supplier<String> value = () -> value(sysId.getAsInt());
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
                SystemView v = view(sysId.getAsInt());
                if (v == null) {
                    return null;
                }
                for (int c = 0; c < ParamFlagColor.flagCount; c++) {
                    if (v.hasFlagColor(1, c)) {
                        return c;
                    }
                }
                return null;
            }

            @Override
            public boolean step() {
                return step.getAsBoolean();
            }

            @Override
            public String name(Integer c) {
                return colour(c);
            }
        };
        CycleChoice.build(b, id, () -> Loc.get("ui", "flag.label"), value, hotspot, onFocus, src, head -> {
            final NodeVtable.Click open = head.onClick;
            head.onClick = (button, mods) -> {
                if (button == 1 && mods == 0) {
                    open.click(button, mods);
                } else if (button == 2 && mods == 0 && reset != null) {
                    String was = value.get();
                    reset.run();
                    if (was.equals(value.get())) {
                        rotpa.module.Speech.say(was); // unchanged: the live watch has nothing to say
                    }
                } else if (otherClicks != null) {
                    otherClicks.click(button, mods);
                }
            };
            Supplier<List<String>> hints = () -> {
                Hints h = Hints.of();
                if (reset != null) {
                    h.add("hint.delete", Loc.get("ui", "empire.flag.reset"));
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
        });
    }

    /** What the flag control reads after its label: the first flag's colour ("no flag"), then any other flags. */
    public static String value(int sysId) {
        SystemView v = view(sysId);
        if (v == null) {
            return "";
        }
        String first = null;
        for (int c = 1; c < ParamFlagColor.flagCount; c++) {
            if (v.hasFlagColor(1, c)) {
                first = colour(c);
            }
        }
        List<String> parts = new ArrayList<String>();
        parts.add(first != null ? first : Loc.get("ui", "empire.flag.none"));
        int count = Math.max(1, GameSession.instance().options().selectedFlagColorCount());
        for (int i = 2; i <= count; i++) {
            if (v.hasFlag(i)) {
                parts.add(Loc.get("ui", "flag.other", "n", i, "colour",
                        gameColour(v.getFlagColorName(i))));
            }
        }
        return String.join(", ", parts);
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
        return gameColour(names.get(c).replace("Flag_", ""));
    }

    private static String gameColour(String imageName) {
        return GameText.t("FLAG_COLOR_" + imageName.toUpperCase());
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
