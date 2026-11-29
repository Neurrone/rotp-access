package rotpa.module.game;

import java.awt.Component;
import java.awt.KeyboardFocusManager;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Supplier;

import javax.swing.text.Caret;
import javax.swing.text.JTextComponent;

import rotp.ui.RotPUI;
import rotpa.contracts.ModLog;
import rotpa.core.graph.AnnouncementKinds;
import rotpa.core.graph.ControlTypes;
import rotpa.core.graph.NodeAnnouncement;
import rotpa.core.graph.NodeVtable;
import rotpa.core.loc.Loc;
import rotpa.core.text.TextField;
import rotpa.module.Speech;

/**
 * The game's real text fields (leader and homeworld names, the save name):
 * a control the player edits by giving the field the keyboard. Enter on the
 * control starts editing the way the game's own mouse does (the field takes
 * focus); from then on every key but F1 is the field's, and the navigator
 * echoes the edits. Escape ends editing (and Enter too, where the game gives
 * the field no Enter of its own), running the game's own commit for that
 * field: some fields store their value only when the mouse leaves them.
 *
 * <p>RotPUI takes the keyboard back on every full repaint (RotPUI.paint);
 * while the player is editing, {@link #tick} hands it back to the field, and
 * a field that is no longer shown is committed and released.</p>
 */
public final class TextEdit {
    private TextEdit() {
    }

    /** How one field starts and ends an edit, by the game's own means. */
    public static final class Spec {
        final Runnable begin;
        final Runnable commit;
        final boolean enterLeaves;
        final Supplier<String> label;

        /**
         * begin: give the field the keyboard (null: request focus). commit:
         * store the value where the game keeps it (null: nothing to store).
         * enterLeaves: whether Enter ends the edit (false where the game
         * binds Enter in the field itself).
         */
        public Spec(Supplier<String> label, Runnable begin, Runnable commit, boolean enterLeaves) {
            this.label = label;
            this.begin = begin;
            this.commit = commit;
            this.enterLeaves = enterLeaves;
        }
    }

    private static final Map<JTextComponent, Spec> SPECS = new WeakHashMap<JTextComponent, Spec>();
    // The field the player is editing, or null.
    private static JTextComponent editing;
    // The field an edit just ended in, until the keyboard has left it.
    private static JTextComponent releasing;

    /** The control for a game text field. */
    public static NodeVtable node(final JTextComponent field, final Spec spec, final Supplier<List<String>> details) {
        SPECS.put(field, spec);
        NodeVtable vt = new NodeVtable();
        vt.controlType = ControlTypes.TEXT_FIELD;
        List<NodeAnnouncement> parts = new ArrayList<NodeAnnouncement>();
        parts.add(NodeAnnouncement.kinded(() -> isFocused(field) ? Loc.get("ui", "text.editing") : null,
                AnnouncementKinds.STATE));
        parts.add(NodeAnnouncement.kinded(spec.label, AnnouncementKinds.LABEL));
        parts.add(NodeAnnouncement.kinded(() -> value(field), AnnouncementKinds.VALUE));
        parts.add(NodeAnnouncement.kinded(() -> String.join(". ", hints(field, spec)), Hints.KIND));
        vt.announcements = parts;
        vt.details = () -> {
            List<String> out = new ArrayList<String>();
            if (details != null) {
                out.addAll(details.get());
            }
            out.addAll(hints(field, spec));
            return out;
        };
        vt.textField = new TextField() {
            @Override
            public String text() {
                return field.getText();
            }

            @Override
            public int caret() {
                return field.getCaretPosition();
            }

            @Override
            public int anchor() {
                Caret c = field.getCaret();
                return c == null || c.getMark() == c.getDot() ? -1 : c.getMark();
            }
        };
        vt.searchText = spec.label;
        vt.onActivate = () -> begin(field, spec);
        return vt;
    }

    private static List<String> hints(JTextComponent field, Spec spec) {
        if (isFocused(field)) {
            return Hints.of().add("hint.escape", Loc.get("ui", "text.finish")).lines();
        }
        return Hints.of().add("hint.enter", Loc.get("ui", "text.edit")).lines();
    }

    private static String value(JTextComponent field) {
        String t = field.getText();
        return t == null || t.isEmpty() ? Loc.get("ui", "text.blank") : t;
    }

    // Fields the game keeps focused the whole time its dialog is up (it
    // requests focus on every paint), so the dialog's other controls can
    // never take the keyboard.
    private static final Map<JTextComponent, Boolean> HELD = new WeakHashMap<JTextComponent, Boolean>();

    /**
     * Declares a field the game keeps focused while its dialog is up (the
     * design name, the colony name): the dialog's other controls are the
     * mod's to reach, so Up and Down move between them from the field, and
     * on any other control the mod's keys apply as usual (RotpaInput).
     */
    public static void heldByGame(JTextComponent field) {
        HELD.put(field, Boolean.TRUE);
    }

    /** Whether the game holds this field focused (see {@link #heldByGame}). */
    public static boolean isHeldByGame(JTextComponent field) {
        return HELD.containsKey(field);
    }

    /** Whether the field has the keyboard (or would have it, the game window being in the background). */
    public static boolean isFocused(JTextComponent field) {
        return focusOwner() == field;
    }

    private static Component focusOwner() {
        KeyboardFocusManager kfm = KeyboardFocusManager.getCurrentKeyboardFocusManager();
        Component owner = kfm.getFocusOwner();
        if (owner == null && rotp.Rotp.getFrame() != null && kfm.getFocusedWindow() == null) {
            owner = rotp.Rotp.getFrame().getMostRecentFocusOwner();
        }
        return owner;
    }

    private static void begin(JTextComponent field, Spec spec) {
        if (!field.isShowing() || !field.isEditable()) {
            ModLog.error("text field " + spec.label.get() + " is not shown or not editable; cannot edit it", null);
            Speech.say(Loc.get("ui", "state.unavailable"));
            return;
        }
        editing = field;
        releasing = null;
        try {
            if (spec.begin != null) {
                spec.begin.run();
            }
        } catch (Throwable t) {
            ModLog.error("starting the edit of " + spec.label.get() + " failed", t);
        }
        field.requestFocusInWindow();
        Speech.say(Loc.get("ui", "text.editing_value", "value", value(field)));
    }

    /**
     * A key pressed while a text field has the keyboard (RotpaInput): true
     * when it ended the edit, so it is the mod's. Escape ends every edit the
     * mod knows the field of; Enter only where the field has no Enter of its
     * own. Any other key is the field's.
     */
    public static boolean leaveKey(JTextComponent field, int code) {
        Spec spec = SPECS.get(field);
        if (spec == null) {
            return false; // a field no screen declared: its keys are its own
        }
        if (code != KeyEvent.VK_ESCAPE && !(code == KeyEvent.VK_ENTER && spec.enterLeaves)) {
            return false;
        }
        finish(field, spec);
        Speech.say(Loc.get("ui", "text.done", "label", spec.label.get(), "value", value(field)));
        return true;
    }

    private static void finish(JTextComponent field, Spec spec) {
        editing = null;
        releasing = field;
        try {
            if (spec.commit != null) {
                spec.commit.run();
            }
        } catch (Throwable t) {
            ModLog.error("committing " + spec.label.get() + " failed", t);
        }
        RotPUI ui = RotPUI.instance();
        if (ui != null && focusOwner() == field) {
            ui.requestFocusInWindow();
        }
    }

    /**
     * Per frame: a field the player is editing keeps the keyboard against
     * RotPUI's repaint grab; one that is gone (hidden, its screen left) or
     * that lost the keyboard to something else is committed and released.
     * A declared field the game focuses itself (the save name) counts as
     * being edited.
     */
    public static void tick() {
        Component owner = focusOwner();
        JTextComponent released = releasing;
        if (released != null) {
            if (owner == released && released.isShowing()) {
                return; // the keyboard is on its way back to the game
            }
            releasing = null;
        }
        if (owner instanceof JTextComponent && SPECS.containsKey(owner)) {
            editing = (JTextComponent) owner;
            return;
        }
        JTextComponent field = editing;
        if (field == null) {
            return;
        }
        Spec spec = SPECS.get(field);
        if (spec == null) {
            editing = null;
            return;
        }
        if (field.isShowing() && field.isEditable() && owner == RotPUI.instance()) {
            field.requestFocusInWindow(); // the repaint grab: give it back
            return;
        }
        ModLog.info("text field " + spec.label.get() + " lost the keyboard to " + owner + "; committed");
        finish(field, spec);
    }
}
