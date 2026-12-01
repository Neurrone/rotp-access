package rotpa.module.diplo;

import java.awt.Shape;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import javax.swing.JTextField;

import rotp.model.empires.Empire;
import rotp.model.empires.EmpireView;
import rotp.model.game.GameSession;
import rotp.model.ships.ShipDesign;
import rotp.ui.BasePanel;
import rotp.ui.RotPUI;

import rotp.ui.races.ManageSpiesUI;
import rotp.ui.races.RacesSetColorUI;
import rotp.ui.races.RacesShipRenameUI;
import rotpa.core.graph.CompositeKey;
import rotpa.core.graph.ControlId;
import rotpa.core.graph.ControlTypes;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.graph.NodeAnnouncement;
import rotpa.core.graph.NodeVtable;
import rotpa.core.loc.Loc;
import rotpa.core.nav.AccessScreen;
import rotpa.module.Speech;
import rotpa.module.game.Mouse;
import rotpa.module.game.Reflect;

/**
 * The Races screen's dialogs, each a glass pane over it: Manage diplomats,
 * Manage spies, the empire colour picker and the ship design rename. Their
 * controls run the dialog's own handlers (for a row the game may have
 * scrolled out of view, the handler the click would reach), and every change
 * is read back from the game after it applies. Escape is the game's (each
 * dialog closes on it).
 */
final class RacesDialogs {
    private RacesDialogs() {
    }

    abstract static class Glass extends AccessScreen {
        private final String type; // the dialog class name (some are package-private)

        Glass(String type) {
            this.type = type;
        }

        BasePanel pane() {
            RotPUI ui = RotPUI.instance();
            BasePanel p = ui == null ? null : ui.glassPane();
            return p != null && p.getClass().getName().equals(type) ? p : null;
        }

        @Override
        public boolean isActive() {
            return Game.inGame() && pane() != null;
        }

        @Override
        public int layer() {
            return 30;
        }

        @Override
        public boolean holdsNavKeys() {
            return true;
        }

        // A row cell of the dialog's scrolling list: focus scrolls its row into view.
        NodeVtable scrolls(NodeVtable vt, int row, int rows) {
            Runnable prior = vt.onFocus;
            vt.onFocus = () -> {
                if (prior != null) {
                    prior.run();
                }
                Scroll.fields(this::pane, "listY", "listYMax").to(row, rows);
            };
            return vt;
        }

        // A row's control stands on that row's box and arrows (ManageSpiesUI keeps one per row).
        /**
         * A text the dialog draws in a row with no box of its own (a recalled
         * diplomat's note in place of Audience): found by its text within the
         * band of that row, given by another of the row's boxes.
         */
        NodeVtable inRow(NodeVtable vt, final int row, final String field,
                final java.util.function.Supplier<String> text) {
            vt.hotspot = rotpa.module.game.DrawnText.spot(text, () -> {
                java.awt.Component p = pane();
                Object arr = Reflect.get(p, field);
                java.awt.Component root = rotpa.module.game.DrawnText.root();
                if (p == null || root == null || !p.isShowing() || !(arr instanceof List)
                        || row >= ((List<?>) arr).size() || !(((List<?>) arr).get(row) instanceof java.awt.Shape)) {
                    return null;
                }
                java.awt.Rectangle r = ((java.awt.Shape) ((List<?>) arr).get(row)).getBounds();
                return javax.swing.SwingUtilities.convertRectangle(p,
                        new java.awt.Rectangle(0, r.y - 2, p.getWidth(), r.height + 4), root);
            });
            return vt;
        }

        NodeVtable at(NodeVtable vt, final int row, final String... fields) {
            final java.awt.Component p = pane();
            vt.hotspot = new rotpa.module.game.Hotspot(p, () -> {
                java.awt.Rectangle out = null;
                for (String f : fields) {
                    Object arr = Reflect.get(pane(), f);
                    if (arr instanceof List && row < ((List<?>) arr).size()
                            && ((List<?>) arr).get(row) instanceof java.awt.Shape) {
                        java.awt.Rectangle r = ((java.awt.Shape) ((List<?>) arr).get(row)).getBounds();
                        if (r.width > 0) {
                            out = out == null ? r : out.union(r);
                        }
                    }
                }
                return out;
            });
            return vt;
        }

        void okButton(GraphBuilder b) {
            NodeVtable ok = Ctl.button(
                    () -> Game.t("RACES_MANAGE_DIALOG_OK"), null, () -> Invoke.call(pane(), "exit", new Class<?>[0]));
            final java.awt.Component p = pane();
            ok.hotspot = new rotpa.module.game.Hotspot(p, () -> {
                Object r = Reflect.get(pane(), "okButton");
                return r instanceof java.awt.Shape ? ((java.awt.Shape) r).getBounds() : null;
            });
            b.addItem(ControlId.structural(CompositeKey.of(key(), "ok")), ok);
        }
    }

    /** Manage diplomats (ManageDiplomatsUI): per empire, audience, recall or reinstate, mute or unmute. */
    static final class Diplomats extends Glass {
        Diplomats() {
            super("rotp.ui.races.ManageDiplomatsUI");
        }

        @Override
        public String key() {
            return "manage-diplomats";
        }

        @Override
        public String screenName() {
            return Game.t("RACES_DIPLOMACY_BUREAU");
        }

        @Override
        public void build(GraphBuilder b) {
            List<EmpireView> views = Reflect.get(pane(), "empireViews");
            boolean finalWar = GameSession.instance().galaxy().council().finalWar();
            if (views != null) {
                List<EmpireView> list = new ArrayList<EmpireView>(views);
                for (int i = 0; i < list.size(); i++) {
                    final EmpireView v = list.get(i);
                    b.startRow(CompositeKey.of("md", "row"));
                    b.addItem(ControlId.referenced(v, CompositeKey.of("md", "name", v.empId())),
                            scrolls(Ctl.line(v::raceName), i, list.size()));
                    b.addItem(ControlId.structural(CompositeKey.of("md", "aud", v.empId())),
                            recalledLabel(v) != null ? inRow(scrolls(audience(v), i, list.size()), i, "diploBoxes",
                                    () -> recalledLabel(v))
                                    : at(scrolls(audience(v), i, list.size()), i, "audienceBoxes"));
                    if (!finalWar) {
                        b.addItem(ControlId.structural(CompositeKey.of("md", "recall", v.empId())),
                                at(scrolls(recall(v), i, list.size()), i, "diploBoxes"));
                        b.addItem(ControlId.structural(CompositeKey.of("md", "mute", v.empId())),
                                at(scrolls(mute(v), i, list.size()), i, "muteBoxes"));
                    }
                    b.endRow();
                }
            }
            okButton(b);
        }

        private static String recalledLabel(EmpireView v) {
            boolean ours = v.embassy().diplomatGone();
            boolean theirs = v.otherView().embassy().diplomatGone();
            if (ours && theirs) {
                return Game.t("RACES_MANAGE_BOTH_RECALLED");
            }
            if (ours) {
                return Game.t("RACES_MANAGE_OUR_RECALLED");
            }
            if (theirs) {
                return Game.t("RACES_MANAGE_THEIR_RECALLED");
            }
            return null;
        }

        private NodeVtable audience(final EmpireView v) {
            if (recalledLabel(v) != null) {
                return Ctl.line(() -> {
                    String s = recalledLabel(v);
                    return s == null ? Game.t("RACES_DIPLOMACY_AUDIENCE") : s;
                });
            }
            return Ctl.button(() -> Game.t("RACES_DIPLOMACY_AUDIENCE"), null, () -> {
                // mouseReleased: close the dialog, then open the embassy.
                BasePanel p = pane();
                Invoke.call(p, "exit", new Class<?>[0]);
                Invoke.call(p, "openEmbassy", new Class<?>[] {EmpireView.class}, v);
            });
        }

        private NodeVtable recall(final EmpireView v) {
            if (v.embassy().alliance()) {
                return Ctl.line(() -> Game.t("RACES_ALLY"));
            }
            Supplier<String> label = () -> Game.t(v.embassy().diplomatGone() ? "RACES_MANAGE_REINSTATE_DIPLOMAT"
                    : "RACES_MANAGE_RECALL_DIPLOMAT");
            NodeVtable vt = Ctl.button(label, null, () -> {
                Invoke.call(pane(), "recallReinstateDiplomat", new Class<?>[] {EmpireView.class}, v);
                Speech.say(Ctl.join(v.raceName(), v.embassy().diplomatGone() ? Game.t("RACES_MANAGE_OUR_RECALLED")
                        : Game.t("RACES_DIPLOMACY_AUDIENCE")));
            });
            return vt;
        }

        private NodeVtable mute(final EmpireView v) {
            if (v.embassy().alliance()) {
                return Ctl.line(() -> Game.t("RACES_ALLY"));
            }
            Supplier<String> label = () -> Game.t(v.embassy().muted() ? "RACES_MANAGE_UNMUTE_WARNING_SPY"
                    : "RACES_MANAGE_MUTE_WARNING_SPY");
            return Ctl.button(label, null, () -> {
                Invoke.call(pane(), "muteUnmuteDiplomat", new Class<?>[] {EmpireView.class}, v);
                Speech.say(Loc.get("ui", v.embassy().muted() ? "races.muted" : "races.unmuted"));
            });
        }
    }

    /** Manage spies (ManageSpiesUI): per empire, spending, spies, mission. */
    static final class Spies extends Glass {
        Spies() {
            super(ManageSpiesUI.class.getName());
        }

        @Override
        public String key() {
            return "manage-spies";
        }

        @Override
        public String screenName() {
            return Game.t("RACES_INTEL_BUREAU_TITLE");
        }

        @Override
        public void build(GraphBuilder b) {
            List<EmpireView> views = Reflect.get(pane(), "empireViews");
            if (views != null) {
                for (int i = 0; i < views.size(); i++) {
                    final int index = i;
                    final EmpireView v = views.get(i);
                    // One group per empire, read down: its sliders take Left/Right, so a row could not be crossed.
                    b.pushContext(CompositeKey.of("ms", "emp", v.empId()), v::raceName);
                    b.addItem(ControlId.referenced(v, CompositeKey.of("ms", "name", v.empId())),
                            scrolls(Ctl.line(v::raceName), i, views.size()));
                    b.addItem(ControlId.structural(CompositeKey.of("ms", "spend", v.empId())), at(scrolls(rotpa.module.game.Sliders.withEnds(Ctl.stepper(
                            () -> Game.t("RACES_INTEL_SPENDING"), () -> Loc.get("ui", "races.bar", "value", Ctl.join(spending(v), v.spies().newSpiesExpected()), "fill", Math.round(v.spies().allocationPct() * 100)),
                            (sign, large) -> {
                                Invoke.call(pane(), sign > 0 ? "increaseSliderValue" : "decreaseSliderValue",
                                        new Class<?>[] {int.class}, index);
                                pane().repaint();
                            })), i, views.size()), i, "spendingBoxes", "spendingDecr", "spendingIncr"));
                    b.addItem(ControlId.structural(CompositeKey.of("ms", "spies", v.empId())),
                            scrolls(Ctl.line(() -> v.spies().numSpiesLabel()), i, views.size()));
                    // The orders: a dropdown of the game's missions; choosing steps its nextSpyMission.
                    NodeVtable arrows = at(scrolls(Ctl.stepper(() -> Game.t("RACES_INTEL_SPY_ORDERS"),
                            () -> v.spies().missionName(), (sign, large) -> { }), i, views.size()), i,
                            "missionBoxes", "missionDecr", "missionIncr");
                    rotpa.module.game.CycleChoice.build(b,
                            ControlId.structural(CompositeKey.of("ms", "mission", v.empId())),
                            () -> Game.t("RACES_INTEL_SPY_ORDERS"), () -> v.spies().missionName(), arrows.hotspot,
                            arrows.onFocus, SpyMissions.source(v::spies, () -> {
                                Invoke.call(pane(), "nextSpyMission", new Class<?>[] {int.class}, index);
                                pane().repaint();
                            }), null);
                    b.popContext();
                }
            }
            okButton(b);
        }


        private String spending(EmpireView v) {
            Float total = Reflect.get(pane(), "totalPlanetaryProduction");
            float cost = (total == null ? 0 : total) * v.spies().allocationCostPct() * v.owner().spySpendingModifier();
            return Game.t("RACES_INTEL_SPENDING_ANNUAL", (int) cost);
        }
    }

    /** The empire colour picker (RacesSetColorUI): one choice per colour the game offers. */
    static final class SetColor extends Glass {
        SetColor() {
            super(RacesSetColorUI.class.getName());
        }

        @Override
        public String key() {
            return "set-color";
        }

        @Override
        public String screenName() {
            Empire e = RotPUI.instance().racesUI() == null ? null : iconEmpire();
            String title = Game.t("RACES_SET_COLOR_TITLE");
            return e == null ? title : e.replaceTokens(title, "alien");
        }

        private static Empire iconEmpire() {
            Object e = GameSession.var("RACESUI_ICON_EMPIRE");
            return e instanceof Empire ? (Empire) e : Game.player();
        }

        @Override
        public void build(GraphBuilder b) {
            Decl.line(b, "color-desc", () -> Game.t("RACES_SET_COLOR_DESC"));
            int n = GameSession.instance().options().numColors();
            for (int i = 0; i < n; i++) {
                final int c = i;
                NodeVtable vt = Ctl.shapeButton(() -> colorName(c), pane(), () -> {
                    List<Shape> now = Reflect.get(pane(), "hoverShapes");
                    return now != null && c < now.size() ? now.get(c) : null;
                }, null); // every colour the game offers is drawn; its shape exists once the dialog painted
                // (a click before that says unavailable, as for any undrawn shape)
                // The colour dropdown's open list: its choices are radio buttons.
                vt.controlType = rotpa.core.graph.ControlTypes.RADIO;
                vt.onAdjust = rotpa.module.game.Dropdown.NO_ARROWS;
                vt.announcements = new ArrayList<NodeAnnouncement>(vt.announcements);
                vt.announcements.add(new NodeAnnouncement(() -> iconEmpire().colorId() == c
                        ? Loc.get("ui", "state.selected") : null, true, rotpa.core.graph.AnnouncementKinds.SELECTED));
                b.addItem(ControlId.structural(CompositeKey.of("color", i)), vt);
            }
            Decl.line(b, "color-exit", () -> Game.t("CLICK_EXIT"));
        }

        // The game names no colours; the mod says each one's place and its
        // closest common colour name.
        private static String colorName(int i) {
            java.awt.Color c = GameSession.instance().options().color(i);
            return Loc.get("ui", "races.color_choice", "n", i + 1, "name", rotpa.module.game.EmpireColors.name(c));
        }
    }

    /** The ship design rename (RacesShipRenameUI): its real text field, Enter or S to keep, Escape to cancel. */
    static final class ShipRename extends Glass {
        ShipRename() {
            super(RacesShipRenameUI.class.getName());
        }

        @Override
        public String key() {
            return "ship-rename";
        }

        @Override
        public String screenName() {
            ShipDesign d = Reflect.get(pane(), "targetDesign");
            return Loc.get("ui", "races.rename", "name", d == null ? "" : d.name());
        }

        @Override
        public void build(GraphBuilder b) {
            final JTextField field = Reflect.get(pane(), "nameField");
            NodeVtable vt = new NodeVtable();
            vt.controlType = ControlTypes.TEXT_FIELD;
            vt.announcements = new ArrayList<NodeAnnouncement>();
            vt.announcements.add(NodeAnnouncement.kinded(() -> Loc.get("ui", "races.rename_field"),
                    rotpa.core.graph.AnnouncementKinds.LABEL));
            vt.announcements.add(NodeAnnouncement.kinded(() -> field == null ? "" : field.getText(),
                    rotpa.core.graph.AnnouncementKinds.VALUE));
            vt.announcements.add(NodeAnnouncement.kinded(() -> Loc.get("ui", "races.rename_hint",
                    "ok", Game.t("SHIP_DESIGN_RENAME_OK"), "cancel", Game.t("SHIP_DESIGN_DEPLOY_CANCEL")),
                    rotpa.module.game.Hints.KIND));
            if (field != null) {
                vt.textField = new rotpa.core.text.TextField() {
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
                        int s = field.getSelectionStart();
                        int e = field.getSelectionEnd();
                        return s == e ? -1 : (field.getCaretPosition() == e ? s : e);
                    }
                };
            }
            if (field != null) {
                vt.hotspot = rotpa.module.game.GameControls.spot(field); // the game's text field itself
            }
            b.addItem(ControlId.structural("rename-field"), vt);
            b.addItem(ControlId.structural("rename-ok"), Ctl.shapeButton(() -> Game.t("SHIP_DESIGN_RENAME_OK"),
                    pane(), () -> Reflect.get(pane(), "createButtonArea"), null));
            b.addItem(ControlId.structural("rename-cancel"), Ctl.shapeButton(
                    () -> Game.t("SHIP_DESIGN_DEPLOY_CANCEL"), pane(),
                    () -> Reflect.get(pane(), "cancelButtonArea"), null));
        }
    }

    static void press(int vk) {
        Game.press(vk);
    }

    static void click(BasePanel p, Shape s) {
        if (Ctl.drawn(s)) {
            Mouse.click(p, Ctl.center(s), 1, 0);
        }
    }

    static final int ESC = KeyEvent.VK_ESCAPE;
}
