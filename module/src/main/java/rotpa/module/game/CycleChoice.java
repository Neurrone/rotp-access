package rotpa.module.game;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Supplier;

import rotpa.contracts.ModLog;
import rotpa.core.graph.CompositeKey;
import rotpa.core.graph.ControlId;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.graph.NodeVtable;
import rotpa.core.loc.Loc;
import rotpa.core.nav.GraphNavigator;
import rotpa.module.Speech;

/**
 * A choice the game only cycles (its arrows or its click step to the next
 * one), as a dropdown (owner, 2026-12-01: dropdowns work the same
 * everywhere): the list is what the cycle reaches, and choosing one steps
 * the game's own control until it is current, so the game applies it as a
 * click would.
 */
public final class CycleChoice {
    private static GraphNavigator nav;
    private static final Map<ControlId, Dropdown> DROPDOWNS = new HashMap<ControlId, Dropdown>();

    private CycleChoice() {
    }

    public static void install(GraphNavigator navigator) {
        nav = navigator;
        DROPDOWNS.clear();
    }

    /** A control's own feedback after a click it ran, spoken, with the live watch rebaselined (said once). */
    public static void speakState(String text) {
        if (nav != null) {
            nav.speakState(text);
        } else if (text != null && !text.isEmpty()) {
            Speech.say(text);
        }
    }

    /** What the control reads and does. */
    public interface Source<T> {
        /** Every choice the game's cycle reaches, in its order. */
        List<T> choices();

        /** The current choice (null when none of them, e.g. several differ). */
        T current();

        /** One step of the game's own control, forward. False when the game refused (said already). */
        boolean step();

        /** A choice's name as the game shows it. */
        String name(T choice);
    }

    /**
     * label: the control's name; value: what the closed control reads after
     * it; hotspot: the control as drawn; decorate: what the closed control
     * adds of its own (hints, the game's other clicks), or null.
     */
    public static <T> void build(GraphBuilder b, ControlId id, Supplier<String> label, Supplier<String> value,
            Object hotspot, Runnable onFocus, final Source<T> src, Consumer<NodeVtable> decorate) {
        build(b, id, label, value, hotspot, onFocus, src, decorate, null);
    }

    /** As above; said: what is said once a choice has been applied (null: the value). */
    public static <T> void build(GraphBuilder b, ControlId id, Supplier<String> label, Supplier<String> value,
            Object hotspot, Runnable onFocus, final Source<T> src, Consumer<NodeVtable> decorate,
            Supplier<String> said) {
        Dropdown dd = DROPDOWNS.get(id);
        if (dd == null) {
            dd = new Dropdown(nav, id);
            DROPDOWNS.put(id, dd);
        }
        List<Dropdown.Option> options = new ArrayList<Dropdown.Option>();
        int n = 0;
        for (final T c : src.choices()) {
            options.add(new Dropdown.Option(ControlId.structural(CompositeKey.of(id, "choice", n++, src.name(c))),
                    () -> src.name(c), () -> Objects.equals(src.current(), c),
                    (button, mods) -> {
                        if (button == 1) {
                            choose(src, c);
                        }
                    }, null, hotspot));
        }
        dd.build(b, label, value, hotspot, onFocus, null, null, options, decorate, said);
    }

    /**
     * What a choice acting on several things says once applied: as is for one,
     * "Blue, on 3 colonies" for several (key: a Loc entry with {value} and
     * {count}, such as choice.on_colonies or choice.on_systems).
     */
    public static String onMany(String said, int count, String key) {
        if (count <= 1 || said == null || said.isEmpty()) {
            return said;
        }
        return Loc.get("ui", key, "value", said, "count", count);
    }

    private static <T> void choose(Source<T> src, T target) {
        int limit = src.choices().size() + 2;
        for (int i = 0; i < limit && !Objects.equals(src.current(), target); i++) {
            if (!src.step()) {
                return;
            }
        }
        if (!Objects.equals(src.current(), target)) {
            ModLog.error("cycle choice: the game's control never reached " + src.name(target), null);
            Speech.say(Loc.get("ui", "state.unavailable"));
        }
    }
}
