package rotpa.module.screens;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;

import rotpa.contracts.ModLog;
import rotpa.core.graph.AnnouncementKinds;
import rotpa.core.graph.ControlTypes;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.graph.NodeAnnouncement;
import rotpa.core.graph.NodeVtable;
import rotpa.core.loc.Loc;
import rotpa.core.nav.AccessScreen;
import rotpa.core.nav.GraphNavigator;
import rotpa.module.Speech;
import rotpa.module.game.Dropdown;

/**
 * A dropdown's open list (Dropdown), as a screen of its own over the one the
 * dropdown sits on, as the game's own list dialogs are (owner, 2026-12-01):
 * named by the dropdown, its choices radio buttons, landing on the current
 * one. Enter on a choice clicks it as the mouse does and closes the list;
 * Escape closes it unchanged. Either way focus is back on the dropdown (the
 * covered screen keeps its focus), its landing quiet: after a choice the new
 * value is said, after Escape the dropdown is read again as a landing on it
 * reads (with its section).
 */
public final class DropdownScreen extends AccessScreen {
    // Frames from closing to speaking: the list leaves the active set and the
    // covered screen re-attaches on the next tick, one more for good measure.
    private static final int SPEAK_AFTER = 2;

    private static DropdownScreen instance;

    private final GraphNavigator nav;

    private Object occasion; // one per opening: a list opened again lands afresh
    private String label;
    private List<Dropdown.Option> options = Collections.emptyList();
    private Supplier<String> value;
    private Runnable onClose;

    private int speakIn;
    private boolean speakValue;
    private AccessScreen opener;

    public DropdownScreen(GraphNavigator nav) {
        this.nav = nav;
        instance = this;
    }

    /**
     * Open the list over the focused screen. value reads the dropdown's value
     * back once a choice has been applied; onOpen / onClose: what opening
     * and closing do to the game's drawing (either may be null).
     */
    public static void open(String label, List<Dropdown.Option> options, Supplier<String> value, Runnable onOpen,
            Runnable onClose) {
        DropdownScreen d = instance;
        if (d == null) {
            ModLog.error("dropdown " + label + ": no list screen registered", null);
            Speech.say(Loc.get("ui", "state.unavailable"));
            return;
        }
        if (options.isEmpty()) {
            ModLog.error("dropdown " + label + ": no choices to list", null);
            Speech.say(Loc.get("ui", "state.unavailable"));
            return;
        }
        d.label = label;
        d.options = new ArrayList<Dropdown.Option>(options);
        d.value = value;
        d.onClose = onClose;
        d.opener = d.nav.screen();
        d.speakIn = 0;
        d.occasion = new Object();
        if (onOpen != null) {
            onOpen.run();
        }
    }

    @Override
    public String key() {
        return "dropdown";
    }

    @Override
    public boolean isActive() {
        return occasion != null;
    }

    @Override
    public Object occasion() {
        return occasion;
    }

    @Override
    public int layer() {
        return 58; // over every screen a dropdown sits on, under the key help
    }

    @Override
    public String screenName() {
        return label;
    }

    @Override
    public boolean exclusive() {
        return true;
    }

    @Override
    public boolean holdsNavKeys() {
        return true;
    }

    @Override
    public boolean onCancel() {
        close(false);
        return true;
    }

    @Override
    public void build(GraphBuilder b) {
        for (final Dropdown.Option o : options) {
            NodeVtable vt = new NodeVtable();
            vt.controlType = ControlTypes.RADIO;
            vt.announcements = new ArrayList<NodeAnnouncement>();
            vt.announcements.add(NodeAnnouncement.kinded(o.label, AnnouncementKinds.LABEL));
            vt.announcements.add(new NodeAnnouncement(() -> o.selected.getAsBoolean()
                    ? Loc.get("ui", "state.selected") : null, true, AnnouncementKinds.SELECTED));
            vt.searchText = o.label;
            vt.hotspot = o.hotspot;
            vt.onFocus = o.onFocus;
            vt.onAdjust = Dropdown.NO_ARROWS;
            vt.onActivate = () -> {
                boolean held = o.selected.getAsBoolean();
                close(true);
                if (held) {
                    return; // the choice held: clicking it again would rerun the change's side effects
                }
                try {
                    o.click.click(1, 0);
                } catch (Throwable t) {
                    ModLog.error("dropdown " + label + ": choosing " + o.label.get() + " failed", t);
                    Speech.say(Loc.get("ui", "state.unavailable"));
                }
            };
            b.addItem(o.id, vt);
        }
    }

    private void close(boolean chose) {
        occasion = null;
        Runnable closing = onClose;
        onClose = null;
        if (closing != null) {
            try {
                closing.run();
            } catch (Throwable t) {
                ModLog.error("dropdown " + label + ": closing failed", t);
            }
        }
        nav.quietNextLanding();
        speakValue = chose;
        speakIn = SPEAK_AFTER;
    }

    /** Per frame, after the screen stack's tick. */
    public static void tick() {
        DropdownScreen d = instance;
        if (d == null || d.speakIn <= 0 || --d.speakIn > 0) {
            return;
        }
        if (d.nav.screen() != d.opener) {
            return; // the choice brought up another screen (a warning): it announces itself
        }
        if (d.speakValue) {
            String now = d.value == null ? null : d.value.get();
            if (now != null) {
                Speech.say(now);
            }
        } else {
            d.nav.readFocusLanding();
        }
    }
}
