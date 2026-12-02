package rotpa.module.design;

import java.awt.Shape;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import javax.swing.JTextField;

import rotp.model.game.GameSession;
import rotp.model.ships.ShipDesign;
import rotp.ui.BasePanel;
import rotp.ui.RotPUI;
import rotp.ui.design.ConfirmScrapUI;
import rotpa.core.graph.AnnouncementKinds;
import rotpa.core.graph.ControlId;
import rotpa.core.graph.ControlTypes;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.graph.NodeAnnouncement;
import rotpa.core.graph.NodeVtable;
import rotpa.core.loc.Loc;
import rotpa.core.nav.AccessScreen;
import rotpa.core.text.TextField;
import rotpa.module.game.GameControls;
import rotpa.module.game.GameText;
import rotpa.module.game.Hints;
import rotpa.module.game.Reflect;

/**
 * The design screen's two confirmation dialogs (glass panes over it).
 *
 * <p>Deploy / rename (ConfirmCreateUI): the game keeps its name box focused
 * the whole time, so it is a real text field. Typing edits the name (each
 * edit read back), Enter deploys or renames and Escape cancels, both the
 * field's own keys. The Deploy (Rename) and Cancel buttons are controls of
 * their own, reached with Down from the field (the field is held by the
 * game: TextEdit.heldByGame) and clicked where the game draws them. What
 * happened is read back on the design screen.</p>
 *
 * <p>Scrap (ConfirmScrapUI): its question and what scrapping costs, then
 * Scrap and Cancel, clicked where the game drew them (its S, C and Escape
 * keys still work).</p>
 */
final class ConfirmScreens {
    private ConfirmScreens() {
    }

    private static BasePanel glass() {
        RotPUI ui = RotPUI.instance();
        BasePanel p = ui == null ? null : ui.glassPane();
        return p != null && p.isVisible() ? p : null;
    }

    static final class Create extends AccessScreen {
        private Object announced;

        @Override
        public String key() {
            return "design-create";
        }

        @Override
        public int layer() {
            return 20;
        }

        private static BasePanel pane() {
            BasePanel p = glass();
            return p != null && p.getClass().getName().equals("rotp.ui.design.ConfirmCreateUI") ? p : null;
        }

        @Override
        public boolean isActive() {
            boolean active = pane() != null;
            if (!active) {
                announced = null;
            }
            return active;
        }

        private static boolean renaming(BasePanel p) {
            Boolean r = Reflect.get(p, "renamingOnly");
            return r != null && r;
        }

        private static String question(BasePanel p) {
            return GameText.t(renaming(p) ? "SHIP_DESIGN_RENAME_CONFIRM" : "SHIP_DESIGN_DEPLOY_CONFIRM");
        }

        // Each opening is an occasion; it leaves the design screen the
        // question to ask once the dialog is gone.
        @Override
        public Object occasion() {
            BasePanel p = pane();
            ShipDesign target = Reflect.get(p, "targetDesign");
            JTextField field = Reflect.get(p, "nameField");
            if (target != null && field != null && announced == null) {
                announced = new Object();
                final boolean renaming = renaming(p);
                final String oldName = target.name();
                DesignResults.expect(() -> {
                    if (renaming) {
                        return target.name().equals(oldName) ? Loc.get("ui", "design.name_unchanged", "design", oldName)
                                : Loc.get("ui", "design.renamed", "design", target.name());
                    }
                    return target.active() ? Loc.get("ui", "design.deployed", "design", target.name())
                            : Loc.get("ui", "design.not_deployed");
                }, () -> !renaming && target.active()); // kept: a design deployed
            }
            return announced;
        }

        @Override
        public String screenName() {
            BasePanel p = pane();
            return p == null ? null : question(p);
        }

        @Override
        public void build(GraphBuilder b) {
            final BasePanel p = pane();
            if (p == null) {
                return;
            }
            final JTextField field = Reflect.get(p, "nameField");
            if (field == null) {
                return;
            }
            NodeVtable vt = new NodeVtable();
            vt.controlType = ControlTypes.TEXT_FIELD;
            final boolean renaming = renaming(p);
            final List<String> hints = Hints.of()
                    .add("hint.enter", GameText.t(renaming ? "SHIP_DESIGN_RENAME_OK" : "SHIP_DESIGN_DEPLOY_OK"))
                    .add("hint.escape", GameText.t("SHIP_DESIGN_DEPLOY_CANCEL")).lines();
            List<NodeAnnouncement> parts = new ArrayList<NodeAnnouncement>();
            parts.add(new NodeAnnouncement(() -> Loc.get("ui", "design.name"), false, AnnouncementKinds.LABEL));
            parts.add(NodeAnnouncement.kinded(field::getText, AnnouncementKinds.VALUE));
            if (!renaming) {
                // Drawn in the dialog under its question: readout, not a tooltip.
                parts.add(NodeAnnouncement.kinded(() -> GameText.t("SHIP_DESIGN_DEPLOY_DESC"), "description"));
            }
            parts.add(NodeAnnouncement.kinded(() -> String.join(". ", hints), Hints.KIND));
            vt.announcements = parts;
            vt.details = () -> {
                List<String> l = new ArrayList<String>();
                l.add(question(p));
                if (!renaming) {
                    l.add(GameText.t("SHIP_DESIGN_DEPLOY_DESC"));
                }
                l.addAll(hints);
                return l;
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
                    int s = field.getSelectionStart();
                    int e = field.getSelectionEnd();
                    if (s == e) {
                        return -1;
                    }
                    return field.getCaretPosition() == e ? s : e;
                }
            };
            vt.hotspot = GameControls.spot(field);
            rotpa.module.game.TextEdit.heldByGame(field);
            b.addItem(ControlId.structural("design.create.name"), vt);
            b.addItem(ControlId.structural("design.create.ok"), button(p, "createButtonArea",
                    renaming ? "SHIP_DESIGN_RENAME_OK" : "SHIP_DESIGN_DEPLOY_OK"));
            b.addItem(ControlId.structural("design.create.cancel"), button(p, "cancelButtonArea",
                    "SHIP_DESIGN_DEPLOY_CANCEL"));
        }

        // A button of the dialog, clicked where the game draws it (its
        // mouseReleased acts on the hovered area).
        private static NodeVtable button(final BasePanel p, final String area, final String label) {
            NodeVtable vt = GameControls.button(() -> GameText.t(label), null, null);
            vt.onActivate = () -> GameControls.click(p, (Shape) Reflect.get(p, area), 1, 0, "design dialog " + area);
            vt.hotspot = GameControls.spot(p, () -> (Shape) Reflect.get(p, area));
            return vt;
        }
    }

    static final class Scrap extends AccessScreen {
        private Object announced;

        @Override
        public String key() {
            return "design-scrap";
        }

        @Override
        public int layer() {
            return 20;
        }

        private static ConfirmScrapUI pane() {
            BasePanel p = glass();
            return p instanceof ConfirmScrapUI ? (ConfirmScrapUI) p : null;
        }

        @Override
        public boolean isActive() {
            boolean active = pane() != null;
            if (!active) {
                announced = null;
            }
            return active;
        }

        @Override
        public Object occasion() {
            ShipDesign target = Reflect.get(pane(), "targetDesign");
            if (target != null && announced == null) {
                announced = new Object();
                final String name = target.name();
                DesignResults.expect(() -> target.active() ? Loc.get("ui", "design.not_scrapped", "design", name)
                        : Loc.get("ui", "design.scrapped", "design", name), () -> !target.active()); // kept: scrapped
            }
            return announced;
        }

        private static List<String> lines(ConfirmScrapUI p) {
            ShipDesign target = Reflect.get(p, "targetDesign");
            if (target == null) {
                return new ArrayList<String>();
            }
            int empire = GameSession.instance().galaxy().player().id;
            int count = GameSession.instance().galaxy().ships.shipDesignCount(empire, target.id());
            String amt = count == 0 ? GameText.t("SHIP_DESIGN_SCRAP_CONFIRM3")
                    : GameText.t("SHIP_DESIGN_SCRAP_CONFIRM2", String.valueOf(count),
                            String.valueOf((int) target.scrapValue(count)));
            return Arrays.asList(GameText.t("SHIP_DESIGN_SCRAP_CONFIRM1", target.name()), amt);
        }

        @Override
        public String screenName() {
            ConfirmScrapUI p = pane();
            return p == null ? null : String.join(" ", lines(p));
        }

        @Override
        public void build(GraphBuilder b) {
            final ConfirmScrapUI p = pane();
            if (p == null) {
                return;
            }
            NodeVtable scrap = GameControls.button(() -> GameText.t("SHIP_DESIGN_SCRAP_OK"), null, null);
            scrap.onActivate = () -> GameControls.click(p, (Shape) Reflect.get(p, "scrapButtonArea"), 1, 0,
                    "scrap confirm");
            scrap.hotspot = GameControls.spot(p, () -> (Shape) Reflect.get(p, "scrapButtonArea"));
            b.addItem(ControlId.structural("design.scrap.ok"), scrap);
            NodeVtable cancel = GameControls.button(() -> GameText.t("SHIP_DESIGN_SCRAP_CANCEL"), null, null);
            cancel.onActivate = () -> GameControls.click(p, (Shape) Reflect.get(p, "cancelButtonArea"), 1, 0,
                    "scrap cancel");
            cancel.hotspot = GameControls.spot(p, () -> (Shape) Reflect.get(p, "cancelButtonArea"));
            b.addItem(ControlId.structural("design.scrap.cancel"), cancel);
            List<String> lines = lines(p);
            for (int i = 0; i < lines.size(); i++) {
                final String line = lines.get(i);
                b.addItem(ControlId.structural("design.scrap.line" + i), GameControls.text(() -> line));
            }
        }
    }
}
