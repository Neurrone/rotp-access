package rotpa.module.empire;

import java.awt.Shape;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;

import rotp.model.empires.Empire;
import rotp.model.galaxy.StarSystem;
import rotp.ui.BasePanel;
import rotp.ui.RotPUI;
import rotpa.core.graph.AnnouncementKinds;
import rotpa.core.graph.ControlTypes;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.graph.NodeAnnouncement;
import rotpa.core.graph.NodeVtable;
import rotpa.core.loc.Loc;
import rotpa.core.nav.AccessScreen;
import rotpa.module.Speech;
import rotpa.module.game.GameControls;
import rotpa.module.game.Reflect;

/**
 * The funds transfer dialog (TransferReserveUI, opened from the Planets
 * screen): the governor's budget buttons where a governor runs the colony,
 * the check boxes and limits, the amount slider with its value, the current
 * budget lines, and the action buttons, in the order the game draws them.
 * Every control is the game's, clicked where it draws it; the amount and the
 * check boxes are read back.
 */
final class TransferReserveScreen extends AccessScreen {
    private static final String[][] GOV_ROWS = {
            {"clearAllGrantButton", "clearAllBudgetButton", "clearAllRaiseButton"},
            {"redoAllGrantButton", "redoAllBudgetButton", "redoAllRaiseButton"},
            {"listClearGrantButton", "listClearBudgetButton", "listClearRaiseButton"},
            {"listGrantButton", "listBudgetButton", "listRaiseButton"}};
    private static final String[] CHECKS = {"toResearchCheckbox", "oldWayCheckbox", "governorGrantCheckbox",
            "governorRaiseCheckbox", "canUpdateGrantCheckbox", "canUpdateRaiseCheckbox"};
    private static final String[] PARAMS = {"maxAbsCapitalParamBox", "maxPctCapitalParamBox"};

    @Override
    public String key() {
        return "transfer-reserve";
    }

    static BasePanel pane() {
        RotPUI ui = RotPUI.instance();
        if (ui == null) {
            return null;
        }
        BasePanel g = ui.glassPane();
        if (g == null && ui.selectedPanel() != null) {
            g = ui.selectedPanel().glassPane();
        }
        return g != null && g.getClass().getSimpleName().equals("TransferReserveUI") && g.isShowing() ? g : null;
    }

    @Override
    public boolean isActive() {
        return pane() != null;
    }

    @Override
    public int layer() {
        return 20;
    }

    @Override
    public boolean holdsNavKeys() {
        return true;
    }

    @Override
    public boolean allowsTypeahead() {
        return false;
    }

    @Override
    public String screenName() {
        return title(pane());
    }

    @Override
    public Object initialFocusStop() {
        return "transfer.amount";
    }

    private static String title(BasePanel p) {
        if (p == null) {
            return "";
        }
        List<StarSystem> targets = Reflect.get(p, "targetSystems");
        if (Boolean.TRUE.equals(Reflect.get(p, "isMultiple"))) {
            return W.t("PLANETS_TRANSFER_DESC", targets == null ? 0 : targets.size()) + " " + W.t("SYSTEMS_TITLE");
        }
        Object colony = Reflect.get(p, "colony");
        String name = colony == null ? "" : Reflect.call(colony, "name");
        return W.t("PLANETS_TRANSFER_DESC", name);
    }

    @Override
    public boolean onCancel() {
        BasePanel p = pane();
        if (p != null) {
            W.click(p, W.field(p, "cancelButton"), 1, 0);
        }
        return true;
    }

    @Override
    public void build(GraphBuilder b) {
        BasePanel p = pane();
        if (p == null) {
            return;
        }
        boolean gov = Boolean.TRUE.equals(Reflect.get(p, "hasGovernor"));
        if (gov) {
            b.beginStop("transfer.governor");
            b.addItem(W.id("transfer", "gov.desc"), W.drawnLine(() -> W.clean(W.t("PLANETS_BUTTON_DO_CLEAR_DESC").replace("<br>", " "))));
            for (int r = 0; r < GOV_ROWS.length; r++) {
                if (r == 0) {
                    b.addItem(W.id("transfer", "all.desc"), W.drawnLine(() -> W.t("PLANETS_BUTTON_ALL_DESC")));
                } else if (r == 2) {
                    b.addItem(W.id("transfer", "list.desc"), W.drawnLine(() -> W.t("PLANETS_BUTTON_LIST_DESC")));
                }
                b.startRow(W.id("transfer", "row", r));
                for (String f : GOV_ROWS[r]) {
                    button(b, p, f, () -> Empire.thePlayer().divertColonyExcessToResearch());
                }
                b.endRow();
            }
        }

        b.beginStop("transfer.options");
        for (String f : CHECKS) {
            Object box = Reflect.get(p, f);
            if (box instanceof Shape && GameControls.painted((Shape) box) && (gov || f.equals("toResearchCheckbox")
                    || f.equals("oldWayCheckbox"))) {
                b.addItem(W.id("transfer", f), check(p, box));
            }
        }
        if (gov) {
            for (String f : PARAMS) {
                Object box = Reflect.get(p, f);
                if (box instanceof Shape) {
                    b.addItem(W.id("transfer", f), param(p, box));
                }
            }
        }

        b.beginStop("transfer.amount");
        b.addItem(W.id("transfer", "title"), W.drawnLine(() -> title(pane())));
        b.addItem(W.id("transfer", "slider"), slider(p));
        b.addItem(W.id("transfer", "info"), W.drawnLine(() -> info(pane())));

        b.beginStop("transfer.actions");
        b.startRow(W.id("transfer", "wish"));
        Supplier<Boolean> notPlayer = () -> !(Boolean.TRUE.equals(Reflect.get(pane(), "isPlayer"))
                || Boolean.TRUE.equals(Reflect.get(pane(), "isMultiple")));
        button(b, p, "optimalBudgetButton", notPlayer::get);
        button(b, p, "optimalShareButton", notPlayer::get);
        b.endRow();
        b.startRow(W.id("transfer", "convert"));
        button(b, p, "convertButton", notPlayer::get);
        button(b, p, "governorButton", notPlayer::get);
        b.endRow();
        b.startRow(W.id("transfer", "bottom"));
        button(b, p, "transfertButton", () -> false);
        button(b, p, "cancelButton", () -> false);
        button(b, p, "budgetButton", () -> false);
        b.endRow();

        // The dialog's own help page (its Ctrl+F1, Ctrl+Enter or Ctrl+Space): drawn over it while on.
        b.beginStop("transfer.help");
        NodeVtable help = GameControls.check(() -> Loc.get("ui", "races.help"), () -> showingHelp(pane()));
        help.onActivate = () -> {
            BasePanel now = pane();
            if (now != null) {
                GameControls.key(now, java.awt.event.KeyEvent.VK_F1, java.awt.event.InputEvent.CTRL_DOWN_MASK);
            }
        };
        b.addItem(W.id("transfer", "help"), help);
        if (showingHelp(p)) {
            rotp.ui.game.HelpUI h = Reflect.get(p, "helpUI");
            List<Object> specs = h == null ? new ArrayList<Object>() : rotpa.module.screens.HelpOverlayScreen.specs(h);
            for (int i = 0; i < specs.size(); i++) {
                final Object spec = specs.get(i);
                b.addItem(W.id("transfer", "help", i), W.line(() -> rotpa.module.screens.HelpOverlayScreen.text(spec),
                        p, () -> spec instanceof rotp.ui.game.HelpUI.HelpSpec
                                ? new java.awt.Rectangle(((rotp.ui.game.HelpUI.HelpSpec) spec).x(),
                                        ((rotp.ui.game.HelpUI.HelpSpec) spec).y(),
                                        ((rotp.ui.game.HelpUI.HelpSpec) spec).xe() - ((rotp.ui.game.HelpUI.HelpSpec) spec).x(),
                                        ((rotp.ui.game.HelpUI.HelpSpec) spec).ye() - ((rotp.ui.game.HelpUI.HelpSpec) spec).y())
                                : null));
            }
        }
    }

    private static boolean showingHelp(BasePanel p) {
        return p != null && Boolean.TRUE.equals(Reflect.get(p, "showHelp"));
    }

    // TransferReserveUI.drawInfo: the current budget, and the governor's suggestion for one colony.
    private static String info(BasePanel p) {
        if (p == null) {
            return "";
        }
        Object budget = Reflect.get(p, "budget");
        boolean isPlayer = Boolean.TRUE.equals(Reflect.get(p, "isPlayer"));
        boolean isMultiple = Boolean.TRUE.equals(Reflect.get(p, "isMultiple"));
        boolean isGovernor = Boolean.TRUE.equals(Reflect.get(p, "isGovernor"));
        if (budget == null) {
            return "";
        }
        String current;
        Float govBudget = Reflect.call(budget, "governorBudgetBC");
        if (isPlayer) {
            Float player = Reflect.call(budget, "playerBudgetBC");
            current = W.t("PLANETS_BUDGET_CURRENT_PLAYER", fmt((float) Math.ceil(player == null ? 0 : player)), "");
        } else if (govBudget != null) {
            current = W.t("PLANETS_BUDGET_GOVERNOR_ALONE", fmt(govBudget), "");
        } else {
            current = W.t("PLANETS_BUDGET_CURRENT_NONE");
        }
        if (isPlayer && !isMultiple) {
            String gov = isGovernor ? W.t("PLANETS_BUDGET_GOVERNOR_SUGGEST", fmt(govBudget == null ? 0 : govBudget), "")
                    : W.t("PLANETS_BUDGET_NO_GOVERNOR");
            current = W.join(current, gov);
        }
        return current;
    }

    private static String fmt(float f) {
        return ((BasePanel) pane()).fmt(f);
    }

    private static void button(GraphBuilder b, BasePanel p, String field, Supplier<Boolean> disabledWhen) {
        Object box = Reflect.get(p, field);
        if (!(box instanceof Shape)) {
            return;
        }
        boolean canBeDisabled = Boolean.TRUE.equals(Reflect.get(box, "canBeDisabled"));
        String labelKey = Reflect.call(box, "getLabelKey");
        NodeVtable vt = GameControls.button(() -> W.t(labelKey),
                canBeDisabled ? () -> !disabledWhen.get() : null, null);
        W.painted(vt, p, () -> (Shape) Reflect.get(pane(), field), () -> {
            BasePanel now = pane();
            if (now != null) {
                Speech.say(info(now));
            }
        });
        // The button's help (labelKey_HELP) is the On-demand Advisor's: spoken by AdvisorWatch while it is on.
        b.addItem(W.id("transfer", field), vt);
    }

    private static NodeVtable check(BasePanel p, Object box) {
        Object param = Reflect.call(box, "getParam");
        NodeVtable vt = GameControls.check(() -> {
            String l = param instanceof rotp.ui.util.IParam ? ((rotp.ui.util.IParam<?>) param).govLabelTxt() : "";
            return l == null ? "" : W.clean(l);
        }, () -> {
            Object v = param instanceof rotp.ui.util.IParam ? ((rotp.ui.util.IParam<?>) param).get() : null;
            return Boolean.TRUE.equals(v);
        });
        W.painted(vt, p, () -> (Shape) box, null);
        // A toggle: Enter flips it, Delete is its default; its right click (another flip) is not offered.
        final rotpa.core.graph.NodeVtable.Click click = vt.onClick;
        vt.onClick = (button, mods) -> {
            if (button != 3) {
                click.click(button, mods);
            }
        };
        if (param instanceof rotp.ui.util.IParam) {
            W.hints(vt, () -> rotpa.module.game.ParamNodes.hints((rotp.ui.util.IParam<?>) param));
        }
        return vt;
    }

    // A limit the governor works within: its value as the box shows it; Left/Right turn its wheel.
    private static NodeVtable param(BasePanel p, Object box) {
        Object param = Reflect.call(box, "getParam");
        // The box's line, "Name: value", as label and value (as the options pages read it).
        boolean isParam = param instanceof rotp.ui.util.IParam;
        Supplier<String> label = () -> isParam
                ? rotpa.module.game.ParamNodes.label((rotp.ui.util.IParam<?>) param, false) : "";
        Supplier<String> text = () -> isParam
                ? rotpa.module.game.ParamNodes.value((rotp.ui.util.IParam<?>) param, false) : "";
        NodeVtable vt = GameControls.slider(label, text);
        W.painted(vt, p, () -> (Shape) box, null);
        W.wheel(vt, p, () -> (Shape) box, true, null);
        if (param instanceof rotp.ui.util.IParam && rotpa.module.game.ParamNodes.hasEnds((rotp.ui.util.IParam<?>) param)) {
            rotpa.module.game.Sliders.withEnds(vt); // Home/End: its minimum / maximum, as on the options pages
        }
        if (param instanceof rotp.ui.util.IParam) {
            W.hints(vt, () -> rotpa.module.game.ParamNodes.hints((rotp.ui.util.IParam<?>) param));
        }
        return vt;
    }

    private static NodeVtable slider(BasePanel p) {
        Supplier<String> text = () -> {
            BasePanel now = pane();
            if (now == null) {
                return "";
            }
            Float playerRsv = Reflect.get(now, "playerRsv");
            Integer amt = Reflect.get(now, "amt");
            int transfer = (int) ((playerRsv == null ? 0 : playerRsv) * (amt == null ? 0 : amt) / 50);
            return W.t("PLANETS_AMT_BC", transfer);
        };
        NodeVtable vt = GameControls.slider(() -> Loc.get("ui", "empire.transfer.label"), text);
        vt.onFocus = () -> W.hover(p, W.field(p, "reserveSlider"));
        rotpa.module.game.Sliders.withEnds(vt);
        vt.onAdjust = (sign, large) -> {
            if (W.busy()) {
                return;
            }
            for (int i = 0; i < (large ? 5 : 1); i++) {
                W.click(p, W.field(p, sign > 0 ? "rightArrow" : "leftArrow"), 1, 0);
            }
            W.hover(p, W.field(p, "reserveSlider"));
        };
        vt.hotspot = GameControls.spot(p, () -> W.field(p, "reserveSlider"), () -> W.field(p, "leftArrow"),
                () -> W.field(p, "rightArrow"));
        return vt;
    }
}
