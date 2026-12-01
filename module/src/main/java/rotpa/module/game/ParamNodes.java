package rotpa.module.game;

import java.awt.Component;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.InputEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

import javax.swing.SwingUtilities;

import rotp.model.game.IMainOptions;
import rotp.ui.util.IParam;
import rotp.ui.util.ParamBoolInt;
import rotp.ui.util.ParamBoolean;
import rotp.ui.util.ParamDirectory;
import rotp.ui.util.ParamFloat;
import rotp.ui.util.ParamInteger;
import rotp.ui.util.ParamList;
import rotp.ui.util.ParamString;
import rotp.ui.util.ParamSubUI;
import rotpa.contracts.ModLog;
import rotpa.contracts.speech.TextFilter;
import rotpa.core.graph.AnnouncementKinds;
import rotpa.core.graph.ControlType;
import rotpa.core.graph.ControlTypes;
import rotpa.core.graph.NodeAnnouncement;
import rotpa.core.graph.NodeVtable;
import rotpa.core.loc.Loc;
import rotpa.core.text.HtmlLines;
import rotpa.module.Speech;

/**
 * A control for one of the game's option parameters ({@link IParam}) where a
 * {@code BaseModPanel} paints it: the options pages, the setup screens. One
 * widget kind per parameter type (toggle, slider, dropdown, button, sub-page),
 * every action the game's own handler for the painted control: Enter, Delete
 * and Backslash send the left, middle and right click there (with Ctrl/Shift
 * forwarded: the game's larger steps), Left/Right a wheel notch (Shift+Left/
 * Right with Shift: the game's Shift step). So the panel's own post-processing
 * (dependency links, refresh, preview) always runs, exactly as for the mouse.
 *
 * <p>Clicks run after the key has been dispatched (invokeLater): several
 * open a modal dialog (a long list, a text box, a folder chooser), whose
 * nested event loop must not run inside the key dispatcher. The value is
 * spoken once the click returns, i.e. after any dialog it opened has closed.
 * Wheel notches open nothing and run at once.</p>
 *
 * <p>Label and value are the game's own text: the compact pages paint the
 * label part and the value part separately ({@code getGuiDisplay(0/1)}), the
 * classic pages one line ({@code getGuiDisplay()}); where the label names the
 * setting before a colon, that is the label and the rest the value. The
 * description and the game's full help (default, steps, every value) are the
 * control's review-buffer lines.</p>
 */
public final class ParamNodes {
    private ParamNodes() {
    }

    /** A yes/no setting that says more after its checked state (the mod's inheriting settings). */
    public interface ToggleNote {
        /** What follows the state ("as the global setting"), or null. */
        String toggleNote();
    }

    /** Where the game painted the control (read live; null or empty = not drawn). */
    public interface Where extends Supplier<Rectangle> {
    }

    /** The control for a parameter, label and value read as the panel paints them. */
    public static NodeVtable forParam(final IParam<?> p, final boolean compact, Component panel, Where where,
            Consumer<String> feedback) {
        return new Spec(panel, where, feedback).param(p).label(() -> label(p, compact))
                .value(() -> value(p, compact)).build();
    }

    /**
     * A control the game paints on a panel: a parameter's (its type gives the
     * role, the hints and the help) or, with no parameter, a plain button.
     * Label, value, hints, details and type can each be given instead.
     */
    public static final class Spec {
        private final Component panel;
        private final Where where;
        private final Consumer<String> feedback;
        private IParam<?> param;
        private Supplier<String> label;
        private Supplier<String> value;
        private Supplier<List<String>> hints;
        private Supplier<List<String>> details;
        private Supplier<List<String>> tooltip;
        private ControlType type;
        private boolean adjusts = true;

        /** feedback speaks the value after a click (the screen's GraphNavigator.speakState). */
        public Spec(Component panel, Where where, Consumer<String> feedback) {
            this.panel = panel;
            this.where = where;
            this.feedback = feedback;
        }

        public Spec param(IParam<?> p) {
            param = p;
            return this;
        }

        public Spec label(Supplier<String> s) {
            label = s;
            return this;
        }

        public Spec value(Supplier<String> s) {
            value = s;
            return this;
        }

        public Spec hints(Supplier<List<String>> s) {
            hints = s;
            return this;
        }

        public Spec details(Supplier<List<String>> s) {
            details = s;
            return this;
        }

        /**
         * The control's tooltip: what the game pops up while it is hovered
         * (its Guide popup). Give it through {@link Guide#gated} where the
         * game draws it only while the Guide is on.
         */
        public Spec tooltip(Supplier<List<String>> s) {
            tooltip = s;
            return this;
        }

        public Spec type(ControlType t) {
            type = t;
            return this;
        }

        /** No Left/Right stepping (a control whose wheel the panel ignores). */
        public Spec noAdjust() {
            adjusts = false;
            return this;
        }

        /** Left/Right step it with the wheel although it has no steppable parameter (the panel reads the wheel). */
        public Spec wheel() {
            forceAdjust = true;
            return this;
        }

        /**
         * A dropdown whose list is the game's own, opened by its Ctrl+click
         * (a list parameter's is, and so is the setup's AI slot): Enter opens it.
         */
        public Spec gameList() {
            gameList = true;
            return this;
        }

        private boolean gameList;

        /** The panel reads the wheel the other way round here (toward the user is "next"). */
        public Spec invertedWheel() {
            invertWheel = true;
            return this;
        }

        private boolean forceAdjust;
        private boolean invertWheel;

        public NodeVtable build() {
            return control(this);
        }
    }

    private static NodeVtable control(final Spec s) {
        final IParam<?> p = s.param;
        final Supplier<String> label = s.label;
        final Component panel = s.panel;
        final Where where = s.where;
        final Consumer<String> feedback = s.feedback;
        // A yes/no setting (owner, 2026-12-01): a toggle, "checked"/"unchecked",
        // Enter flips it, Left/Right do nothing. One whose two values have names
        // of their own ("Original" / "All Species") is a choice between them:
        // a dropdown of the two.
        final ParamBoolean bool = p instanceof ParamBoolean && (s.type == null || s.type == ControlTypes.TOGGLE)
                ? (ParamBoolean) p : null;
        final String[] named = bool != null ? namedValues(bool) : null;
        final boolean toggle = bool != null && named == null;
        final Supplier<String> value = toggle ? () -> {
                    String st = Loc.get("ui", Boolean.TRUE.equals(bool.get()) ? "state.checked" : "state.unchecked");
                    String note = bool instanceof ToggleNote ? ((ToggleNote) bool).toggleNote() : null;
                    return note == null ? st : Loc.get("ui", "param.toggle_note", "state", st, "note", note);
                }
                : named != null ? () -> boolText(bool, Boolean.TRUE.equals(bool.get())) : s.value;
        NodeVtable vt = new NodeVtable();
        vt.hotspot = where == null ? null : new Hotspot(panel, where);
        vt.controlType = named != null ? ControlTypes.DROPDOWN : s.type != null ? s.type : type(p);
        List<NodeAnnouncement> parts = new ArrayList<NodeAnnouncement>();
        parts.add(new NodeAnnouncement(label, false, AnnouncementKinds.LABEL));
        if (value != null) {
            parts.add(new NodeAnnouncement(value, true, AnnouncementKinds.VALUE));
        }
        if (p != null) {
            parts.add(new NodeAnnouncement(() -> state(p), true, AnnouncementKinds.STATE));
        }
        if (p != null && s.details == null && descriptionDrawn(panel)) {
            // The option's description, the line its page shows for it: part
            // of what the focused option says (owner ruling). Only where the
            // page draws one (the options pages); the setup screens show it
            // only in their help overlay.
            parts.add(NodeAnnouncement.kinded(() -> description(p, panel), AnnouncementKinds.TOOLTIP));
        }
        if (s.tooltip != null) {
            vt.tooltip = s.tooltip;
        } else if (p != null && s.details == null) {
            // Its guide, the popup the game draws over the hovered option
            // while the Guide is on: its tooltip.
            vt.tooltip = Guide.gated(() -> guide(p));
        }
        final Supplier<List<String>> hints = s.hints != null ? s.hints
                : bool != null ? () -> Hints.of().add("hint.delete", Loc.get("ui", "hint.act.default")).lines()
                : () -> hints(p);
        parts.add(NodeAnnouncement.kinded(() -> String.join(". ", hints.get()), Hints.KIND));
        vt.announcements = parts;
        vt.searchText = label;
        final Supplier<List<String>> more = s.details != null ? s.details : ArrayList::new;
        vt.details = () -> {
            List<String> lines = new ArrayList<String>(hints.get());
            lines.addAll(more.get());
            return lines;
        };
        vt.onFocus = () -> hoverWhenDrawn(panel, where);
        // A number setting's plain left click steps it up (ParamInteger/ParamFloat.toggle): Enter does
        // nothing there unless its hints give Enter something else (sliders: owner 2026-12-01).
        final boolean quietEnter = bool == null && !s.gameList && quietEnter(p, vt.controlType)
                && !hintsEnter(hints.get());
        vt.onClick = (button, mods) -> SwingUtilities.invokeLater(() -> {
            if (quietEnter && button == 1 && mods == 0) {
                return;
            }
            if (bool != null && (button == 3 || button == 2 && s.hints != null)) {
                // A toggle's right click flips it as Enter does: not offered; nor its
                // middle click where the box's own handler (given hints) flips on any button.
                return;
            }
            String before = value != null ? safe(value) : null;
            if (!click(panel, where, label, button, mods)) {
                return;
            }
            if (value != null && panel.isShowing()) {
                String after = safe(value);
                if (!after.equals(before)) {
                    feedback.accept(after);
                }
            }
        });
        if (named != null) {
            boolChoice(vt, bool, named, label, value, panel, where);
            return vt;
        }
        final int away = s.invertWheel ? 1 : -1;
        if (s.adjusts && bool == null && (s.forceAdjust || steps(p))) {
            vt.onAdjust = (sign, large) -> {
                Rectangle r = where.get();
                if (!shown(r)) {
                    ModLog.error("adjust on '" + safe(label) + "': the game has not drawn it", null);
                    return;
                }
                Point at = ModPanels.hitPoint(panel, r);
                Mouse.hover(panel, at);
                // Wheel away from the user (rotation -1) is the game's "next".
                Mouse.wheel(panel, at, sign > 0 ? away : -away, large ? InputEvent.SHIFT_DOWN_MASK : 0);
                feedback.accept(value != null ? safe(value) : "");
            };
            if (hasEnds(p)) {
                Sliders.withEnds(vt);
            }
        }
        if (s.gameList || (p instanceof ParamList && vt.controlType == ControlTypes.DROPDOWN)) {
            gameListDropdown(vt);
        }
        return vt;
    }

    // The game's click on the control, now. False when the game has not drawn it (said).
    private static boolean click(Component panel, Where where, Supplier<String> label, int button, int mods) {
        Rectangle r = where.get();
        if (!shown(r)) {
            ModLog.error("click on '" + safe(label) + "': the game has not drawn it", null);
            Speech.say(Loc.get("ui", "state.unavailable"));
            return false;
        }
        Point at = ModPanels.hitPoint(panel, r);
        Modifiers.around(mods, () -> Mouse.click(panel, at, button, mods));
        return true;
    }

    // The game's words for one of a yes/no setting's values (ParamBoolean.guiValue).
    private static String boolText(ParamBoolean p, boolean b) {
        String s = Reflect.call(p, "guiValue", new Class<?>[] {boolean.class}, b);
        return clean(s);
    }

    private static final java.util.Set<String> PLAIN_WORDS = new java.util.HashSet<String>(
            java.util.Arrays.asList("yes", "no", "on", "off", "enabled", "disabled", "true", "false"));

    // A yes/no setting's two values when they have names of their own (not the
    // game's Yes/No, On/Off, Enabled/Disabled), true first; null otherwise.
    static String[] namedValues(ParamBoolean p) {
        String yes = boolText(p, true);
        String no = boolText(p, false);
        if (yes.isEmpty() || no.isEmpty() || PLAIN_WORDS.contains(yes.toLowerCase())
                || PLAIN_WORDS.contains(no.toLowerCase()) || yes.contains("%")) {
            return null;
        }
        return new String[] {yes, no};
    }

    // A yes/no setting with named values, as a dropdown of the two: Enter opens
    // the list, choosing the other value is the game's click (which flips it);
    // Delete (the default) stays; Backslash, Left and Right do nothing.
    private static void boolChoice(final NodeVtable vt, final ParamBoolean p, final String[] named,
            final Supplier<String> label, final Supplier<String> value, final Component panel, final Where where) {
        final NodeVtable.Click click = vt.onClick;
        vt.onClick = (button, mods) -> {
            if (button == 1 && mods == 0) {
                List<Dropdown.Option> options = new ArrayList<Dropdown.Option>();
                for (int i = 0; i < 2; i++) {
                    final boolean b = i == 0;
                    final String name = named[i];
                    options.add(new Dropdown.Option(
                            rotpa.core.graph.ControlId.structural(rotpa.core.graph.CompositeKey.of(
                                    "bool-choice", p.getLangLabel(), i)),
                            () -> name, () -> Boolean.valueOf(b).equals(p.get()),
                            (btn, m) -> click(panel, where, label, 1, 0),
                            null, vt.hotspot));
                }
                rotpa.module.screens.DropdownScreen.open(safe(label), options, value, null, null);
            } else if (button == 2) {
                click.click(button, mods);
            }
        };
        vt.onActivate = () -> vt.onClick.click(1, 0);
        vt.onAdjust = Dropdown.NO_ARROWS;
    }

    /**
     * A dropdown whose list is the game's list dialog (dropdowns work the same
     * everywhere, owner 2026-12-01): Enter is the game's Ctrl+click, which
     * opens it (ParamList.toggle); the right click's previous value and the
     * wheel are not offered, so Backslash, Left and Right do nothing. Delete
     * (the middle click, the default) stays.
     */
    public static void gameListDropdown(NodeVtable vt) {
        final NodeVtable.Click click = vt.onClick;
        // Deferred: the game's list is a modal dialog, whose event loop must not
        // run inside the key's handler (or the mod's frame, which would stall).
        vt.onClick = (button, mods) -> {
            if (button == 1 && click != null) {
                SwingUtilities.invokeLater(() -> click.click(1, mods | InputEvent.CTRL_DOWN_MASK));
            } else if (button == 2 && click != null) {
                click.click(button, mods);
            }
        };
        vt.onActivate = () -> vt.onClick.click(1, 0);
        vt.onAdjust = Dropdown.NO_ARROWS;
        vt.stateText = null; // the list says itself, and coming back reads the control
    }

    // A number setting with a minimum and a maximum that does not wrap
    // round (ParamInteger/ParamFloat.next), in reach of Home/End's steps.
    public static boolean hasEnds(IParam<?> p) {
        if (!(p instanceof ParamInteger || p instanceof ParamFloat)) {
            return false;
        }
        Object min = Reflect.get(p, "minValue");
        Object max = Reflect.get(p, "maxValue");
        Boolean loop = Reflect.get(p, "loop");
        if (!(min instanceof Number) || !(max instanceof Number) || Boolean.TRUE.equals(loop)) {
            return false;
        }
        return ((Number) max).doubleValue() - ((Number) min).doubleValue() <= 10000;
    }

    // The latest hover asked for; an older one still waiting gives way.
    private static int hoverRequest;

    /**
     * Mirrors focus as the mouse over the control. Focus can land before the
     * game's first paint of a page (an options page opened by key), when its
     * boxes have no bounds yet: the hover then waits for that paint (a few
     * timer ticks), unless focus has moved on meanwhile; otherwise the
     * game's popup would stay on whatever the mouse last hovered.
     */
    static void hoverWhenDrawn(final Component panel, final Where where) {
        final int request = ++hoverRequest;
        Rectangle r = where.get();
        if (shown(r)) {
            Mouse.hover(panel, ModPanels.hitPoint(panel, r));
            return;
        }
        final int[] tries = {0};
        final javax.swing.Timer t = new javax.swing.Timer(50, null);
        t.addActionListener(e -> {
            Rectangle now = where.get();
            if (request != hoverRequest || !panel.isShowing() || ++tries[0] > 20) {
                t.stop();
                return;
            }
            if (shown(now)) {
                t.stop();
                Mouse.hover(panel, ModPanels.hitPoint(panel, now));
            }
        });
        t.start();
    }

    public static boolean shown(Rectangle r) {
        return r != null && r.width > 0 && r.height > 0;
    }

    private static String safe(Supplier<String> s) {
        try {
            String v = s.get();
            return v == null ? "" : v;
        } catch (RuntimeException e) {
            ModLog.error("reading a control's text failed", e);
            return "";
        }
    }

    /** Whether the wheel steps it (Left/Right): the stepped and listed types. */
    public static boolean steps(IParam<?> p) {
        return p instanceof ParamBoolean || p instanceof ParamInteger || p instanceof ParamFloat
                || p instanceof ParamList;
    }

    public static ControlType type(IParam<?> p) {
        if (p instanceof ModParam) {
            return ((ModParam) p).controlType();
        }
        if (p instanceof ParamBoolean) {
            return ControlTypes.TOGGLE;
        }
        if (p instanceof ParamInteger || p instanceof ParamFloat) {
            return ControlTypes.SLIDER;
        }
        if (p instanceof ParamList) {
            return ControlTypes.DROPDOWN;
        }
        if (p == null || p instanceof ParamSubUI || p instanceof ParamString || p.isSubMenu()) {
            return ControlTypes.BUTTON;
        }
        return ControlTypes.TEXT;
    }

    // ---- text ----

    private static String clean(String s) {
        return s == null ? "" : TextFilter.clean(s).trim();
    }

    /** The setting's name as the panel paints it. */
    public static String label(IParam<?> p, boolean compact) {
        return split(p, compact)[0];
    }

    /** The setting's value as the panel paints it ("" when the panel shows none). */
    public static String value(IParam<?> p, boolean compact) {
        return split(p, compact)[1];
    }

    private static String[] split(IParam<?> p, boolean compact) {
        if (p instanceof ModParam) {
            return new String[] {clean(((ModParam) p).modLabel()), clean(((ModParam) p).modValue())};
        }
        if (p.isTitle()) {
            // Section titles are drawn between rules ("~~~ OTHER OPTIONS ~~~"): the words only.
            String t = stripColon(clean(p.getGuiDisplay(0)));
            return new String[] {t.replaceAll("^[~=*_\\-\\s]+|[~=*_\\-\\s]+$", ""), ""};
        }
        String template = p.getLabel() == null ? "" : p.getLabel();
        int colon = template.indexOf(':');
        int slot = template.indexOf("%1");
        boolean named = colon > 0 && (slot < 0 || colon < slot);
        if (compact && p.isSubMenu()) {
            // A compact page draws a sub-menu row as its name only (BaseCompactOptionsUI
            // paints txtLeft alone for isSubMenu): no value is shown, so none is read.
            return new String[] {stripColon(clean(p.getGuiDisplay(0))), ""};
        }
        if (compact) {
            String left = clean(p.getGuiDisplay(0));
            String right = clean(p.getGuiDisplay(1));
            int c = left.indexOf(':');
            if (named && c > 0) {
                String rest = (left.substring(c + 1).trim() + " " + right).trim();
                return new String[] {left.substring(0, c).trim(), rest};
            }
            return new String[] {stripColon(left), right};
        }
        String full = clean(p.getGuiDisplay());
        int c = full.indexOf(':');
        if (named && c > 0) {
            return new String[] {full.substring(0, c).trim(), full.substring(c + 1).trim()};
        }
        // No name before a colon: the line is the label (a value slot in it reads with it).
        return new String[] {stripColon(full), ""};
    }

    private static String stripColon(String s) {
        String t = s.trim();
        while (t.endsWith(":")) {
            t = t.substring(0, t.length() - 1).trim();
        }
        return t;
    }

    /** What the panel marks on the control: an invalid value, unseen sub-page options. */
    static String state(IParam<?> p) {
        List<String> s = new ArrayList<String>();
        if (!p.isValidValue()) {
            s.add(Loc.get("ui", "param.invalid"));
        }
        // Drawn faded on the compact pages (BaseCompactOptionsUI paint): not in effect with the other settings.
        if (p.isGhost()) {
            s.add(Loc.get("ui", "param.ghost"));
        }
        if (p.isSubMenu() && p.getUnseen() > 0) {
            // A compact page draws a sub-menu holding settings not yet seen with another
            // icon (subMenuMoreIcon, BaseCompactOptionsUI.paintSetting); it shows no count.
            s.add(Loc.get("ui", "param.unseen"));
        }
        return s.isEmpty() ? null : String.join(", ", s);
    }

    /**
     * The description panel's page draws for the option: a classic page its
     * GUI description under it (AbstractOptionsUI.paintSetting), a compact
     * page the hovered box's (Box.getDescription).
     */
    public static String description(IParam<?> p, Component panel) {
        if (panel instanceof rotp.ui.game.MainOptionsUI || panel instanceof rotp.ui.game.AdvancedOptionsUI) {
            try {
                String desc = p.getGuiDescription();
                return desc == null || desc.isEmpty() ? null : String.join(" ", HtmlLines.lines(desc));
            } catch (RuntimeException e) {
                ModLog.error("description of " + p.getLangLabel() + " failed", e);
                return null;
            }
        }
        return description(p);
    }

    /** The description the option's page shows for it (Box.getDescription: its description, else its tooltip). */
    public static String description(IParam<?> p) {
        try {
            String desc = p.getGuiDescription();
            if (desc == null || desc.isEmpty()) {
                desc = p.getToolTip();
            }
            return desc == null ? null : String.join(" ", HtmlLines.lines(desc));
        } catch (RuntimeException e) {
            ModLog.error("description of " + p.getLangLabel() + " failed", e);
            return null;
        }
    }

    /**
     * Whether the panel draws each option's description: the compact pages'
     * description pane (the hovered option's) and the classic pages' line
     * under every option. The setup screens draw none.
     */
    public static boolean descriptionDrawn(Component panel) {
        return panel instanceof rotp.ui.game.BaseCompactOptionsUI || panel instanceof rotp.ui.game.MainOptionsUI
                || panel instanceof rotp.ui.game.AdvancedOptionsUI;
    }

    /** The game's guide for the option, its hover popup (Box.getGuide: the parameter's guide), as lines. */
    public static List<String> guide(IParam<?> p) {
        try {
            return HtmlLines.lines(p.getGuide());
        } catch (RuntimeException e) {
            ModLog.error("guide of " + p.getLangLabel() + " failed", e);
            return new ArrayList<String>();
        }
    }

    /** The description line, then the game's guide while the Guide is on, as buffer lines. */
    public static List<String> details(IParam<?> p) {
        List<String> lines = new ArrayList<String>();
        try {
            // The description the page shows for it (Box.getDescription: its description, else its tooltip).
            String desc = p.getGuiDescription();
            if (desc == null || desc.isEmpty()) {
                desc = p.getToolTip();
            }
            lines.addAll(HtmlLines.lines(desc));
            if (Guide.on()) {
                lines.addAll(HtmlLines.lines(p.getGuide()));
            }
        } catch (RuntimeException e) {
            ModLog.error("help of " + p.getLangLabel() + " failed", e);
        }
        return lines;
    }

    // ---- usage hints: what the other clicks do (from each type's toggle) ----

    public static List<String> hints(IParam<?> p) {
        Hints h = Hints.of();
        if (p == null || p.isTitle()) {
            return h.lines();
        }
        if (p instanceof ModParam) {
            return ((ModParam) p).usageHints();
        }
        if (p instanceof ParamBoolInt) {
            // ParamBoolInt.toggle: left (with any modifier) switches on/off, right next, Shift+right
            // previous, one base step each; only the wheel takes the larger steps (Shift: Left/Right).
            h.add("hint.enter", Loc.get("ui", "hint.act.on_off"));
            h.add("hint.backslash", Loc.get("ui", "hint.act.next"));
            h.add("hint.shift_backslash", Loc.get("ui", "hint.act.previous"));
            String[] mods = ((ParamInteger) p).getModifiers();
            if (mods != null && mods.length > 1) {
                h.add("hint.shift_arrows", Loc.get("ui", "hint.act.step", "step", mods[1]));
            }
        } else if (p instanceof ParamBoolean) {
            // A toggle: Enter flips it (its right click, which flips it too, is not offered).
            h.add("hint.delete", Loc.get("ui", "hint.act.default"));
        } else if (p instanceof ParamInteger || p instanceof ParamFloat) {
            h.add("hint.backslash", Loc.get("ui", "hint.act.decrease"));
            stepHints(h, p.getModifiers());
            h.add("hint.delete", Loc.get("ui", "hint.act.default"));
        } else if (p instanceof ParamList) {
            // A dropdown: Enter opens the game's list (gameListDropdown).
            h.add("hint.delete", Loc.get("ui", "hint.act.default"));
        } else if (p instanceof ParamDirectory) {
            h.add("hint.delete", Loc.get("ui", "hint.act.default"));
        }
        return h.lines();
    }

    /**
     * Whether plain Enter does nothing on this setting's control: a number
     * slider, whose plain left click is only a step up (ParamInteger/
     * ParamFloat.toggle); not the volume's, whose left click switches it on
     * or off (ParamBoolInt.toggle).
     */
    public static boolean quietEnter(IParam<?> p, ControlType type) {
        return type == ControlTypes.SLIDER && (p instanceof ParamInteger || p instanceof ParamFloat)
                && !(p instanceof ParamBoolInt);
    }

    // Whether these usage hints give plain Enter an action.
    private static boolean hintsEnter(List<String> hints) {
        String enter = Loc.get("ui", "hint.line", "key", Loc.get("ui", "hint.enter"), "action", "");
        for (String line : hints) {
            if (line.startsWith(enter)) {
                return true;
            }
        }
        return false;
    }

    // The game's Shift, Ctrl and Ctrl+Shift increments (ParamInteger/ParamFloat.getModifiers).
    private static void stepHints(Hints h, String[] mods) {
        if (mods == null || mods.length < 4) {
            return;
        }
        h.add("hint.shift_arrows", Loc.get("ui", "hint.act.step", "step", mods[1]));
        h.add("hint.ctrl_click", Loc.get("ui", "hint.act.step", "step", mods[2]));
        h.add("hint.ctrl_shift_click", Loc.get("ui", "hint.act.step", "step", mods[3]));
    }

    /** ParamList.toggle: a list this long opens the list dialog on any click. */
    static boolean popsList(ParamList p) {
        Integer min = IMainOptions.minListSizePopUp.get();
        return min != null && p.listSize() >= min;
    }
}
