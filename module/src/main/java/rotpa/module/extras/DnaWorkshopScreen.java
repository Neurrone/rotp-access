package rotpa.module.extras;

import java.awt.Component;
import java.awt.Container;
import java.awt.Point;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import javax.swing.JComponent;
import javax.swing.JLabel;

import rotp.model.empires.species.DNAWorkshopUI;
import rotp.model.empires.species.ICRSettings;
import rotp.model.empires.species.RSettingPanel;
import rotp.ui.BasePanel;
import rotp.ui.RotPUI;
import rotp.ui.game.GuideUI;
import rotp.ui.util.IParam;
import rotpa.contracts.ModLog;
import rotpa.core.graph.AnnouncementKinds;
import rotpa.core.graph.CompositeKey;
import rotpa.core.graph.ControlId;
import rotpa.core.graph.ControlTypes;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.graph.NodeAnnouncement;
import rotpa.core.graph.NodeVtable;
import rotpa.core.loc.Loc;
import rotpa.core.nav.AccessScreen;
import rotpa.core.nav.GraphNavigator;
import rotpa.core.text.HtmlLines;
import rotpa.module.game.GameControls;
import rotpa.module.game.GameText;
import rotpa.module.game.Hints;
import rotpa.module.game.Hotspot;
import rotpa.module.game.Mouse;
import rotpa.module.game.Reflect;

/**
 * The DNA workshop (DNAWorkshopUI): the custom species editor, from species
 * setup's DNA Workshop button (editable) and from the Races abilities button
 * (the selected empire's species, read only). Real Swing components, read
 * through {@link SwingNodes} in the order the game adds them: the ship-set
 * preview, the GMO folder, sample and file controls, every setting of each
 * column, the randomizer, the total value and malus, the Guide, Load Player,
 * Set as Player, Save to File and Exit buttons (or the AI button when only
 * viewing).
 *
 * <p>A setting (RSettingPanel) reads as the game titles it ("Erratic: 20%",
 * cost included); one with a list of options shown as bullets is a group whose
 * options are choices (Enter clicks the option where the game draws it).
 * Enter, Backslash and Delete are the setting's left, right and middle
 * clicks (next, previous, default; Ctrl+Enter the list), Left/Right its wheel,
 * all through the setting's own mouse listener, so the cost and every
 * dependent setting update as for the mouse. Its description and the game's
 * guide text are its review-buffer lines; focus moves the mouse onto it, so
 * the game's description line and guide popup follow.</p>
 */
final class DnaWorkshopScreen extends AccessScreen {
    private final GraphNavigator nav;
    private final SwingNodes swing;

    DnaWorkshopScreen(GraphNavigator nav) {
        this.nav = nav;
        this.swing = new SwingNodes(nav);
    }

    @Override
    public String key() {
        return "dna-workshop";
    }

    @Override
    public int layer() {
        return 10;
    }

    static DNAWorkshopUI ui() {
        RotPUI ui = RotPUI.instance();
        BasePanel p = ui == null ? null : ui.selectedPanel();
        if (!(p instanceof DNAWorkshopUI) || !p.isShowing()) {
            return null;
        }
        // The guide popup (GuideUI) is a glass pane that follows the hover: the workshop stays the screen.
        BasePanel glass = ui.glassPane();
        if (glass != null && !(glass instanceof GuideUI)) {
            return null;
        }
        return Reflect.get(p, "contentPane") == null ? null : (DNAWorkshopUI) p;
    }

    @Override
    public boolean isActive() {
        boolean on = ui() != null;
        if (!on) {
            swing.forget();
        }
        return on;
    }

    @Override
    public String screenName() {
        DNAWorkshopUI ui = ui();
        return ui == null ? null : Reflect.call(ui, "guiTitle");
    }

    @Override
    public boolean holdsNavKeys() {
        return true;
    }

    private static boolean editable(DNAWorkshopUI ui) {
        return Boolean.TRUE.equals(Reflect.get(ui, "allowEdit"));
    }

    @Override
    public void build(GraphBuilder b) {
        DNAWorkshopUI ui = ui();
        if (ui == null) {
            return;
        }
        boolean edit = editable(ui);
        b.beginStop("fleet");
        Object fleet = Reflect.get(ui, "fleetPanel");
        if (fleet instanceof Component) {
            fleet(b, ui, (Component) fleet, edit);
        }
        b.beginStop("workshop");
        Object content = Reflect.get(ui, "contentPane");
        if (!(content instanceof Container)) {
            return;
        }
        swing.walk((Container) content, b, (c, gb) -> {
            if (c == fleet) {
                return true;
            }
            if (c instanceof RSettingPanel) {
                setting(gb, ui, (RSettingPanel) c, edit);
                return true;
            }
            if (c.getClass().getName().endsWith("$DescriptionPane")) {
                return true; // the hovered control's description: every control carries its own
            }
            return false;
        }, c -> {
            Container parent = c.getParent();
            return parent != null && (parent.getClass().getName().endsWith("$SettingsPane")
                    || parent.getClass().getName().endsWith("$ContentPanel"));
        });
    }

    // ---- the ship-set preview (FleetPanel) ----

    private void fleet(GraphBuilder b, DNAWorkshopUI ui, Component panel, boolean edit) {
        IParam<?> p = ((rotp.ui.components.RotPComponents) panel).getParam();
        if (p == null) {
            return;
        }
        Supplier<String> label = () -> p instanceof ICRSettings ? HtmlLines.flat(((ICRSettings<?>) p).guiSettingDisplayStr())
                : HtmlLines.flat(p.getGuiDisplay());
        NodeVtable vt = SwingNodes.base(edit ? ControlTypes.SLIDER : ControlTypes.BUTTON, label);
        vt.details = () -> {
            List<String> lines = new ArrayList<String>(HtmlLines.lines(GameText.t(rotp.model.empires.species.SpeciesSettings.ROOT + "FLEET_HELP")));
            lines.addAll(HtmlLines.lines(p.getGuide()));
            return lines;
        };
        // FleetPanel.mouseReleased: left starts or stops the animation; right, middle and Ctrl+left change the set.
        vt.onClick = (button, mods) -> {
            click(panel, new Rectangle(0, 0, panel.getWidth(), panel.getHeight()), button, mods);
            nav.speakState(label.get());
        };
        if (edit) {
            vt.onAdjust = (sign, large) -> {
                wheel(panel, sign);
                nav.speakState(label.get());
            };
            List<String> hints = Hints.of().add("hint.enter", Loc.get("ui", "dna.animate"))
                    .add("hint.backslash", Loc.get("ui", "hint.act.previous"))
                    .add("hint.delete", Loc.get("ui", "hint.act.default"))
                    .add("hint.ctrl_enter", Loc.get("ui", "hint.act.next")).lines();
            vt.announcements.add(NodeAnnouncement.kinded(() -> String.join(". ", hints), Hints.KIND));
        }
        swing.common(vt, panel);
        b.addItem(SwingNodes.id(panel), vt);
    }

    // ---- a setting (RSettingPanel) ----

    private void setting(GraphBuilder b, DNAWorkshopUI ui, RSettingPanel panel, boolean edit) {
        ICRSettings<?> s = Reflect.get(panel, "setting");
        if (s == null) {
            return;
        }
        Supplier<String> title = () -> HtmlLines.flat(s.guiSettingDisplayStr());
        int bullets = s.bulletBoxSize();
        boolean list = s.isBullet() && bullets > 1 && !s.isSettingString();
        if (list) {
            b.pushContext(panel, title);
            for (int i = 0; i < bullets; i++) {
                option(b, panel, s, s.bulletStart() + i, i, edit);
            }
            b.popContext();
            return;
        }
        boolean names = s instanceof rotp.model.empires.species.SettingString;
        NodeVtable vt = SwingNodes.base(!edit ? ControlTypes.TEXT : names ? ControlTypes.BUTTON : ControlTypes.SLIDER,
                title);
        if (bullets == 1 || s.isSettingString()) {
            vt.announcements.add(new NodeAnnouncement(() -> HtmlLines.flat(s.guideSelectedValue()), true,
                    AnnouncementKinds.VALUE));
        }
        vt.details = () -> details(s);
        if (edit) {
            vt.onClick = (button, mods) -> {
                click(panel, new Rectangle(0, 0, panel.getWidth(), Math.max(1, panel.getInsets().top)), button,
                        mods);
                if (!(s instanceof rotp.model.empires.species.SettingString)) {
                    nav.speakState(title.get());
                }
            };
            if (!(s instanceof rotp.model.empires.species.SettingString)) {
                vt.onAdjust = (sign, large) -> {
                    for (int n = 0; n < (large ? 5 : 1); n++) {
                        wheel(panel, sign);
                    }
                    nav.speakState(title.get());
                };
                List<String> hints = Hints.of().add("hint.backslash", Loc.get("ui", "hint.act.previous"))
                        .add("hint.delete", Loc.get("ui", "hint.act.default")).lines();
                vt.announcements.add(NodeAnnouncement.kinded(() -> String.join(". ", hints), Hints.KIND));
            }
        }
        swing.common(vt, panel);
        b.addItem(SwingNodes.id(panel), vt);
    }

    private void option(GraphBuilder b, RSettingPanel panel, ICRSettings<?> s, int optionIdx, int row, boolean edit) {
        NodeVtable vt = SwingNodes.base(ControlTypes.RADIO, () -> HtmlLines.flat(s.guiCostOptionStr(optionIdx)));
        // Said as a state, not the SELECTED part: that would land Tab into the column on this option.
        vt.announcements.add(new NodeAnnouncement(() -> s.index() == optionIdx ? Loc.get("ui", "state.selected") : null,
                true, AnnouncementKinds.VALUE));
        vt.details = () -> details(s);
        if (edit) {
            vt.onActivate = () -> {
                // RSettingPanel.setBullet picks the option whose label holds the click's y.
                List<JLabel> labels = Reflect.get(panel, "valueLabels");
                if (labels == null || optionIdx >= labels.size()) {
                    ModLog.error("DNA workshop: no label for option " + optionIdx + " of " + s.getLangLabel(), null);
                    return;
                }
                JLabel l = labels.get(optionIdx);
                click(panel, l.getBounds(), 1, 0);
                nav.speakState(s.index() == optionIdx ? Loc.get("ui", "state.selected")
                        : Loc.get("ui", "state.unavailable"));
            };
        }
        swing.common(vt, panel);
        vt.hotspot = new Hotspot(panel, () -> {
            List<JLabel> labels = Reflect.get(panel, "valueLabels");
            return labels == null || row >= labels.size() ? null : labels.get(row).getBounds();
        });
        b.addItem(ControlId.referenced(panel, CompositeKey.of("dna-option", s.getLangLabel(), optionIdx)), vt);
    }

    private static List<String> details(ICRSettings<?> s) {
        List<String> lines = new ArrayList<String>();
        try {
            lines.addAll(HtmlLines.lines(s.getGuiDescription()));
            lines.addAll(HtmlLines.lines(s.getGuide()));
        } catch (RuntimeException e) {
            ModLog.error("DNA workshop: help of " + s.getLangLabel() + " failed", e);
        }
        return lines;
    }

    private static void click(Component c, Rectangle where, int button, int mods) {
        Point p = Mouse.center(where);
        GameControls.withModifiers(mods, () -> Mouse.click(c, p, button, mods));
    }

    private static void wheel(Component c, int sign) {
        Point p = new Point(c.getWidth() / 2, Math.max(1, ((JComponent) c).getInsets().top / 2));
        // The settings' wheel: away from the user is the next value (SettingBase.toggle(MouseWheelEvent)).
        Mouse.wheel(c, p, sign > 0 ? -1 : 1, 0);
    }
}
