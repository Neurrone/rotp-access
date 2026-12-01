package rotpa.module.settings.page;

import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.util.Collections;
import java.util.List;

import javax.swing.SwingUtilities;

import rotp.model.game.IGameOptions;
import rotp.model.game.SafeListPanel;
import rotp.ui.BasePanel;
import rotp.ui.RotPUI;
import rotp.ui.game.BaseCompactOptionsUI;
import rotp.ui.util.AbstractParam;
import rotp.ui.util.ParamBoolean;
import rotp.ui.util.ParamInteger;
import rotp.ui.util.ParamSubUI;
import rotpa.contracts.ModLog;
import rotpa.core.graph.ControlType;
import rotpa.core.graph.ControlTypes;
import rotpa.core.input.InputAction;
import rotpa.core.loc.Loc;
import rotpa.core.settings.BoolSetting;
import rotpa.core.settings.PartOrder;
import rotpa.core.settings.StringSetting;
import rotpa.module.Speech;
import rotpa.module.game.Hints;
import rotpa.module.game.Invoke;
import rotpa.module.game.ModParam;
import rotpa.module.game.Reflect;
import rotpa.module.keys.KeyBindings;
import rotpa.module.keys.KeyCapture;

/**
 * The controls of the mod's settings page: subclasses of the game's own
 * parameter types, so the game draws and clicks them like any option, and
 * the mod's options reader reads them like any option. Each holds no value
 * of its own: it reads and writes a setting of {@code ModSettings} (saved in
 * settings.json) or a key of the key table. Everything the game does with
 * its own parameters in bulk (copy to and from its option files, reset for a
 * new game, save the game) leaves them alone; only the page's own Default
 * button resets them, while the page is showing.
 */
final class ModParams {
    private ModParams() {
    }

    /** Labels are injected by name: no prefix of the game's. */
    static final String GUI = "";

    /** Whether p is on the options page now showing (its Default button is meant for it). */
    static boolean showing(Object p) {
        RotPUI ui = RotPUI.instance();
        Object glass = ui == null ? null : ui.glassPane();
        if (!(glass instanceof BaseCompactOptionsUI)) {
            return false;
        }
        List<?> active = ((BaseCompactOptionsUI) glass).activeList();
        return active != null && active.contains(p);
    }

    static void repaintPage() {
        RotPUI ui = RotPUI.instance();
        Object glass = ui == null ? null : ui.glassPane();
        if (glass instanceof BaseCompactOptionsUI) {
            ((BaseCompactOptionsUI) glass).repaint();
        }
    }

    private static String onOff(boolean on) {
        return Loc.get("ui", on ? "settings.on" : "settings.off");
    }

    /** An on/off setting. An inheriting one says when it follows its global setting. */
    static final class Bool extends ParamBoolean implements rotpa.module.game.ParamNodes.ToggleNote {
        private final BoolSetting s;

        Bool(String name, BoolSetting s) {
            super(GUI, name, s.get());
            this.s = s;
        }

        @Override public Boolean get() {
            return s.get();
        }

        @Override public Boolean set(Boolean v) {
            if (v != null && v != s.get()) {
                s.toggle();
            }
            updated(true);
            return s.get();
        }

        @Override public boolean next() {
            s.toggle();
            updated(true);
            return false;
        }

        @Override public boolean prev() {
            return next();
        }

        @Override public boolean toggle(MouseWheelEvent e) {
            return next();
        }

        @Override public boolean toggle(MouseEvent e, BasePanel frame) {
            if (getDir(e) == 0) {
                s.reset();
                updated(true);
                return false;
            }
            return next();
        }

        @Override public String guideValue() {
            String v = onOff(s.get());
            return s.inherits() ? Loc.get("ui", "settings.inherited", "value", v) : v;
        }

        @Override public String toggleNote() {
            return s.inherits() ? Loc.get("ui", "settings.as_global") : null;
        }

        @Override public String guideDefaultValue() {
            return s.fallback() != null ? Loc.get("ui", "settings.follows_global") : onOff(s.defaultValue());
        }

        @Override public boolean isDefaultValue() {
            return !s.isSet();
        }

        @Override public void setFromDefault(boolean excludeCfg, boolean excludeSubMenu) {
            if (showing(this)) {
                s.reset();
                updated(true);
            }
        }

        @Override public void copyOption(IGameOptions src, IGameOptions dest, boolean updateTool, int cascade) {
        }

        @Override public void updateOptionTool() {
        }

        @Override public void prepareToSave(IGameOptions o) {
        }

        @Override public void setFromCfgValue(String v) {
        }

        @Override public boolean validateInitialValue() {
            return false;
        }

        @Override public void selectedValue(Boolean v) {
            set(v);
        }

        @Override protected Boolean getOptionValue(IGameOptions options) {
            return s.get();
        }

        @Override protected void setOptionValue(IGameOptions options, Boolean value) {
        }
    }

    /** A part's place in its readout's speaking order: Left/Right (and clicks) move it. */
    static final class Order extends ParamInteger {
        private final PartOrder order;
        private final StringSetting saved;
        private final String part;

        Order(String name, PartOrder order, StringSetting saved, String part) {
            super(GUI, name, order.defaults().indexOf(part) + 1);
            this.order = order;
            this.saved = saved;
            this.part = part;
            setLimits(1, order.defaults().size());
        }

        @Override public Integer get() {
            return order.order().indexOf(part) + 1;
        }

        @Override public Integer set(Integer v) {
            if (v != null) {
                int by = v - get();
                while (by != 0 && order.move(part, by > 0 ? 1 : -1)) {
                    by += by > 0 ? -1 : 1;
                }
            }
            updated(true);
            return get();
        }

        private boolean move(int by) {
            if (!order.move(part, by)) {
                Speech.say(Loc.get("ui", by < 0 ? "settings.order_first" : "settings.order_last"));
            }
            updated(true);
            return true; // the other parts moved too: the whole page repaints
        }

        @Override public boolean next() {
            return move(1);
        }

        @Override public boolean prev() {
            return move(-1);
        }

        @Override public boolean toggle(MouseWheelEvent e) {
            return move(getDir(e) > 0 ? 1 : -1);
        }

        @Override public boolean toggle(MouseEvent e, BasePanel frame) {
            int dir = getDir(e);
            if (dir == 0) {
                saved.reset();
                updated(true);
                return true;
            }
            return move(dir);
        }

        @Override public String[] getModifiers() {
            return null;
        }

        @Override public String guideValue() {
            return Loc.get("ui", "settings.position_value", "n", get(), "count", order.defaults().size());
        }

        @Override public String guideSelectedValue() {
            return guideValue();
        }

        @Override public String guideDefaultValue() {
            return String.valueOf(order.defaults().indexOf(part) + 1);
        }

        @Override public boolean isDefaultValue() {
            return order.order().indexOf(part) == order.defaults().indexOf(part);
        }

        @Override public void setFromDefault(boolean excludeCfg, boolean excludeSubMenu) {
            if (showing(this)) {
                saved.reset();
                updated(true);
            }
        }

        @Override public void copyOption(IGameOptions src, IGameOptions dest, boolean updateTool, int cascade) {
        }

        @Override public void updateOptionTool() {
        }

        @Override public void prepareToSave(IGameOptions o) {
        }

        @Override public void setFromCfgValue(String v) {
        }

        @Override public boolean validateInitialValue() {
            return false;
        }

        @Override protected Integer getOptionValue(IGameOptions options) {
            return get();
        }

        @Override protected void setOptionValue(IGameOptions options, Integer value) {
        }
    }

    /** A mod key: its chord; Enter captures a new one, Delete puts back the default. */
    static final class Key extends AbstractParam<String> implements ModParam {
        private final InputAction action;

        Key(String name, InputAction action) {
            super(GUI, name, "");
            this.action = action;
        }

        @Override public String get() {
            return action.keysDisplay();
        }

        @Override public String guideValue() {
            return get();
        }

        @Override public String guideDefaultValue() {
            return defaultDisplay(action);
        }

        @Override public boolean isDefaultValue() {
            return action.hasDefaultChords();
        }

        @Override public boolean next() {
            return false;
        }

        @Override public boolean prev() {
            return false;
        }

        @Override public boolean toggle(MouseWheelEvent e) {
            return false;
        }

        @Override public boolean toggle(MouseEvent e, BasePanel frame) {
            KeyBindings b = KeyBindings.get();
            if (b == null) {
                ModLog.error("key settings: no key bindings installed", null);
                Speech.say(Loc.get("ui", "state.unavailable"));
                return false;
            }
            int dir = getDir(e);
            if (dir == 0) {
                b.reset(action);
                updated(true);
                return true;
            }
            if (dir > 0) {
                // After the click's own handling (the page repaints first).
                SwingUtilities.invokeLater(() -> KeyCapture.start(action, () -> {
                    updated(true);
                    repaintPage();
                }));
            }
            return false;
        }

        @Override public void setFromDefault(boolean excludeCfg, boolean excludeSubMenu) {
            KeyBindings b = KeyBindings.get();
            if (b != null && showing(this)) {
                b.reset(action);
                updated(true);
            }
        }

        @Override public void copyOption(IGameOptions src, IGameOptions dest, boolean updateTool, int cascade) {
        }

        @Override public void updateOptionTool() {
        }

        @Override public void prepareToSave(IGameOptions o) {
        }

        @Override public void setFromCfgValue(String v) {
        }

        @Override public boolean validateInitialValue() {
            return false;
        }

        @Override protected String getOptionValue(IGameOptions options) {
            return get();
        }

        @Override protected void setOptionValue(IGameOptions options, String value) {
        }

        @Override public ControlType controlType() {
            return ControlTypes.BUTTON;
        }

        @Override public List<String> usageHints() {
            return Hints.of().add("hint.delete", Loc.get("ui", "keys.hint.reset", "chord", defaultDisplay(action)))
                    .lines();
        }

        @Override public String modLabel() {
            return Loc.get("ui", action.labelKey);
        }

        @Override public String modValue() {
            return get();
        }
    }

    /** The default chords as the key help says them, whatever the action is bound to now. */
    static String defaultDisplay(InputAction a) {
        StringBuilder sb = new StringBuilder();
        for (rotpa.core.input.KeyChord c : a.defaultNamedChords()) {
            if (sb.length() > 0) {
                sb.append(", ");
            }
            sb.append(c.display(9));
        }
        return sb.toString();
    }

    /** A button doing one thing (put every key back). */
    static final class Button extends AbstractParam<String> implements ModParam {
        private final Runnable run;

        Button(String name, Runnable run) {
            super(GUI, name, "");
            this.run = run;
        }

        @Override public String get() {
            return "";
        }

        @Override public String guideValue() {
            return "";
        }

        @Override public boolean isDefaultValue() {
            return true;
        }

        @Override public boolean toggle(MouseWheelEvent e) {
            return false;
        }

        @Override public boolean toggle(MouseEvent e, BasePanel frame) {
            if (getDir(e) > 0) {
                run.run();
                return true;
            }
            return false;
        }

        @Override public void setFromDefault(boolean excludeCfg, boolean excludeSubMenu) {
        }

        @Override public void copyOption(IGameOptions src, IGameOptions dest, boolean updateTool, int cascade) {
        }

        @Override public void updateOptionTool() {
        }

        @Override public void prepareToSave(IGameOptions o) {
        }

        @Override protected String getOptionValue(IGameOptions options) {
            return "";
        }

        @Override protected void setOptionValue(IGameOptions options, String value) {
        }

        @Override public ControlType controlType() {
            return ControlTypes.BUTTON;
        }

        @Override public List<String> usageHints() {
            return Collections.emptyList();
        }

        @Override public String modLabel() {
            return getGuiDisplay(0);
        }

        @Override public String modValue() {
            return "";
        }
    }

    /**
     * A button opening a page of the mod's (the game's sub-page button). In a
     * hot-seat or play-by-email match the game opens only its display pages
     * (MultiplayerDisplayOptions); the mod's settings are this computer's
     * too, so its pages open there as well.
     */
    static final class Link extends ParamSubUI {
        private final String id;

        Link(String id) {
            super(GUI, id + "_UI", id + "_TITLE", id);
            this.id = id;
        }

        @Override public boolean toggle(MouseEvent e, String p, BasePanel pUI) {
            updated(true);
            BaseCompactOptionsUI ui = RotPUI.getOptionPanel();
            ui.initUI(titleId(), id);
            if (rotp.model.game.GameSession.instance().hotSeatState() != null && startInMatch(ui, pUI)) {
                return false;
            }
            ui.start(p, pUI);
            return false;
        }

        // BaseCompactOptionsUI.start(String, BasePanel) without its match
        // check: the same steps, then its private start().
        private static boolean startInMatch(BaseCompactOptionsUI ui, BasePanel parent) {
            if (!Reflect.set(ui, "parentUI", parent)) {
                return false;
            }
            if (parent == null) {
                RotPUI.instance().mainUI().hideDisplayPanel();
                RotPUI.instance().mainUI().map().setVisible(false);
            }
            rotp.util.ModifierKeysState.reset();
            return Invoke.call(ui, "start", new Class<?>[0]);
        }

        @Override public void copyOption(IGameOptions src, IGameOptions dest, boolean updateTool, int cascade) {
        }

        @Override public void updateOptionTool() {
        }

        @Override public void setFromDefault(boolean excludeCfg, boolean excludeSubMenu) {
        }

        @Override public void setFromCfgValue(String val) {
        }

        @Override public void prepareToSave(IGameOptions o) {
        }
    }
}
