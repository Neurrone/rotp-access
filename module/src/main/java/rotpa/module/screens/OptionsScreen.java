package rotpa.module.screens;

import java.awt.Component;
import java.awt.Rectangle;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.swing.JOptionPane;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

import rotp.ui.BasePanel;
import rotp.ui.BaseText;
import rotp.ui.RotPUI;
import rotp.ui.game.AdvancedOptionsUI;
import rotp.ui.game.BaseCompactOptionsUI;
import rotp.ui.game.BaseModPanel;
import rotp.ui.game.MainOptionsUI;
import rotp.ui.util.IParam;
import rotp.ui.util.ParamSpacer;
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
import rotpa.module.Speech;
import rotpa.module.game.GameText;
import rotpa.module.game.Hotspot;
import rotpa.module.game.Invoke;
import rotpa.module.game.ModPanels;
import rotpa.module.game.ParamNodes;
import rotpa.module.game.Reflect;

/**
 * Whichever options page the game shows: the compact pages
 * ({@link BaseCompactOptionsUI}, every sub-page of AllSubUI, the setup's
 * static and rules pages, "tune galaxy", the in-game options) and the classic
 * ones ({@link MainOptionsUI}, {@link AdvancedOptionsUI}). All of them are a
 * glass pane over the current card, and all are built from the game's own
 * parameter list: {@code activeList()} in paint order, column by column, with
 * the column breaks in {@code lastRowList}. One control per parameter
 * ({@link ParamNodes}), titles opening a section; then the page's buttons
 * (Default, Last, User, Guide, Exit, each with its modifier variants); then
 * the search on compact pages.
 *
 * <p>A sub-page replaces the page in the same glass pane: the page (its
 * GUI_ID on its panel) is the screen's occasion, so a new page is announced
 * by its title, and returning lands where the player left it.</p>
 *
 * <p>Escape is the game's (it exits the page, saving, as the Exit button).</p>
 */
public final class OptionsScreen extends AccessScreen {
    private final GraphNavigator nav;
    // Where focus stood on each page, by GUI_ID, so a page left for a sub-page is returned to in place.
    private final Map<String, ControlId> lastFocus = new HashMap<String, ControlId>();

    public OptionsScreen(GraphNavigator nav) {
        this.nav = nav;
    }

    @Override
    public String key() {
        return "options";
    }

    @Override
    public int layer() {
        return 20; // over the setup screens and the map
    }

    static BaseModPanel page() {
        RotPUI ui = RotPUI.instance();
        BasePanel glass = ui == null ? null : ui.glassPane();
        if (glass instanceof BaseCompactOptionsUI || glass instanceof MainOptionsUI
                || glass instanceof AdvancedOptionsUI) {
            return (BaseModPanel) glass;
        }
        return null;
    }

    private static boolean compact(BaseModPanel p) {
        return p instanceof BaseCompactOptionsUI;
    }

    private static String guiId(BaseModPanel p) {
        String id = Reflect.get(p, "GUI_ID");
        return id == null ? "" : id;
    }

    @Override
    public boolean isActive() {
        BaseModPanel p = page();
        return p != null && p.isShowing() && p.activeList() != null;
    }

    @Override
    public Object occasion() {
        BaseModPanel p = page();
        // Interned: the same page on the same pooled panel is the same occasion.
        return p == null ? null : (System.identityHashCode(p) + "/" + guiId(p)).intern();
    }

    // A page opens on its settings; a classic page's header line is above them.
    @Override
    public Object initialFocusStop() {
        BaseModPanel p = page();
        return p == null || lastFocus.containsKey(guiId(p)) ? null : "settings";
    }

    @Override
    public String screenName() {
        BaseModPanel p = page();
        String title = p == null ? null : Reflect.get(p, "guiTitleID");
        return title == null ? null : GameText.t(title);
    }

    @Override
    public void build(GraphBuilder b) {
        BaseModPanel p = page();
        if (p == null) {
            return;
        }
        String gui = guiId(p);
        ControlId remembered = lastFocus.get(gui);
        if (remembered != null) {
            b.setStart(remembered);
        }
        if (!compact(p)) {
            // The classic pages write how their settings are operated above them (AbstractOptionsUI.paint).
            b.beginStop("header");
            rotpa.core.graph.NodeVtable header = rotpa.module.game.GameControls.text(
                    () -> GameText.t("SETTINGS_DESCRIPTION"));
            header.hotspot = rotpa.module.game.DrawnText.spot(() -> GameText.t("SETTINGS_DESCRIPTION"));
            b.addItem(ControlId.structural(CompositeKey.of("options-header", gui)), header);
        }
        settings(b, p, gui);
        tunePreview(b, p);
        b.beginStop("buttons");
        ModPanels.buttons(b, p, nav::speakState);
        if (p instanceof BaseCompactOptionsUI) {
            search(b, (BaseCompactOptionsUI) p);
        }
    }

    // ---- the settings, column by column ----

    private void settings(GraphBuilder b, BaseModPanel p, String gui) {
        List<IParam<?>> params = p.activeList();
        List<Integer> breaks = Reflect.get(p, "lastRowList");
        boolean compact = compact(p);
        List<BaseText> texts = Reflect.get(p, compact ? "btListRight" : "btList");
        List<BaseText> labels = compact ? Reflect.<List<BaseText>>get(p, "btListLeft") : null;
        if (params == null || texts == null) {
            return;
        }
        b.beginStop("settings");
        boolean inTitle = false;
        int column = 0;
        for (int i = 0; i < params.size(); i++) {
            if (breaks != null && column < breaks.size() && i >= breaks.get(column)) {
                column++;
            }
            if (i == 0 || breaks != null && breaks.contains(i)) {
                // A new column starts a new group.
                if (inTitle) {
                    b.popContext();
                    inTitle = false;
                }
                b.setRegion("column " + column);
            }
            IParam<?> param = params.get(i);
            if (param == null || param instanceof ParamSpacer) {
                continue;
            }
            if (param.isTitle()) {
                if (inTitle) {
                    b.popContext();
                }

                b.setRegion(param);
                b.pushContext(param, () -> ParamNodes.label(param, compact));
                inTitle = true;
                continue;
            }
            final BaseText value = i < texts.size() ? texts.get(i) : null;
            final BaseText label = labels != null && i < labels.size() ? labels.get(i) : null;
            // The row's hit box (ModText.box() takes the text's painted bounds):
            // the value part, or the label part where no value is painted.
            ParamNodes.Where where = () -> {
                Rectangle r = value == null ? null : Reflect.call(value, "box");
                if (!ParamNodes.shown(r) && label != null) {
                    r = Reflect.call(label, "box");
                }
                return r == null ? null : new Rectangle(r);
            };
            ControlId id = ControlId.referenced(param, CompositeKey.of("param", gui, i, param.getLangLabel()));
            NodeVtable vt = ParamNodes.forParam(param, compact, p, where, nav::speakState);
            if (label != null && vt.hotspot instanceof Hotspot) {
                // A compact row is two painted texts, the label and the value: both are the control.
                vt.hotspot = ((Hotspot) vt.hotspot).with(() -> {
                    Rectangle r = label.bounds();
                    return r == null ? null : new Rectangle(r);
                });
            }
            Runnable hover = vt.onFocus;
            vt.onFocus = () -> {
                lastFocus.put(gui, id);
                hover.run();
            };
            b.addItem(id, vt);
        }
        if (inTitle) {
            b.popContext();
        }
    }

    // "Tune galaxy" opens its page over the left of galaxy setup, whose
    // preview stays in view and follows every change (SetupGalaxyUI
    // isTuneGalaxy, grid forced on): it is read here as it is there.
    private static void tunePreview(GraphBuilder b, BaseModPanel p) {
        final rotp.ui.game.SetupGalaxyUI g = RotPUI.setupGalaxyUI();
        if (!(p instanceof BaseCompactOptionsUI) || g == null || Reflect.get(p, "parentUI") != g
                || !Boolean.TRUE.equals(Reflect.get(g, "isTuneGalaxy"))) {
            return;
        }
        final rotp.model.game.IGameOptions opts = Reflect.get(g, "opts");
        if (opts == null) {
            return;
        }
        b.beginStop("preview");
        NodeVtable vt = new NodeVtable();
        vt.controlType = ControlTypes.TEXT;
        vt.announcements = java.util.Arrays.asList(
                NodeAnnouncement.kinded(() -> Loc.get("ui", "galaxy.preview"), AnnouncementKinds.LABEL),
                NodeAnnouncement.kinded(() -> GalaxySetupScreen.previewText(opts), AnnouncementKinds.VALUE));
        vt.hotspot = new Hotspot(g, () -> Reflect.get(g, "galaxyBox"));
        b.addItem(ControlId.structural(CompositeKey.of("tune-preview")), vt);
        // Where Start was, the game writes that this page must be closed first (SetupGalaxyUI.drawBottomMask).
        b.addLabel(ControlId.structural(CompositeKey.of("tune-close-first")),
                () -> GameText.t("SETTINGS_MOD_ADVANCED_SYSTEMS_OPTIONS_CLOSE"));
    }

    // ---- the search (compact pages): the game's own search field and results ----

    private void search(GraphBuilder b, BaseCompactOptionsUI p) {
        JTextField field = Reflect.get(p, "searchField");
        if (field == null) {
            return;
        }
        b.beginStop("search");
        // A text field (as game/TextEdit's): Enter edits it, in a box of its own (below).
        NodeVtable vt = new NodeVtable();
        vt.controlType = ControlTypes.TEXT_FIELD;
        java.util.function.Supplier<List<String>> hints = () -> rotpa.module.game.Hints.of()
                .add("hint.enter", Loc.get("ui", "text.edit")).lines();
        vt.announcements = java.util.Arrays.asList(
                new NodeAnnouncement(() -> Loc.get("ui", "options.search"), false, AnnouncementKinds.LABEL),
                new NodeAnnouncement(() -> searchValue(field), true, AnnouncementKinds.VALUE),
                NodeAnnouncement.kinded(() -> String.join(". ", hints.get()), rotpa.module.game.Hints.KIND));
        vt.details = hints;
        // No buffer text: the magnifier's guide (SETTINGS_SEARCH_ICON) shows only over the icon, which focus does not hover.
        // The game focuses its field only while the mouse is over it (and its
        // RotPUI takes focus back on every paint), so the query is asked for in
        // a box of its own, then set into the game's field, whose listener runs
        // the game's search.
        vt.onActivate = () -> SwingUtilities.invokeLater(() -> {
            Object input = JOptionPane.showInputDialog(rotp.Rotp.getFrame(), Loc.get("ui", "options.search_prompt"),
                    Loc.get("ui", "options.search"), JOptionPane.PLAIN_MESSAGE, null, null, field.getText());
            if (input != null && page() == p) {
                field.setText(input.toString());
                // The mouse over the field again (the dialog took it away): the game shows the new results.
                enterSearch(p, field);
            }
        });
        // The search box and its magnifier icon (searchBox, searchIconBox), the game's field over them.
        vt.hotspot = new Hotspot(p, () -> Reflect.get(p, "searchBox"))
                .with(() -> Reflect.<Rectangle>get(p, "searchIconBox"));
        // The game shows its field and results while the mouse is over the field.
        vt.onFocus = () -> enterSearch(p, field);
        ControlId fieldId = ControlId.structural(CompositeKey.of("search-field"));
        b.addItem(fieldId, vt);

        Object results = Reflect.get(field, "resultField");
        List<?> found = results == null ? null : Reflect.get(results, "finalList");
        java.util.Set<ControlId> ids = new java.util.HashSet<ControlId>();
        ids.add(fieldId);
        // The result lines exist while the game shows its result list.
        if (found != null && results instanceof Component && ((Component) results).isShowing()) {
            searchResults(b, p, (Component) results, found, ids);
        }
        // Focus gone from the search: the mouse leaving the field, as the
        // game has it (BaseCompactOptionsUI.mouseExited clears the results).
        if (searchEntered && !ids.contains(nav.focusedId())) {
            searchEntered = false;
            if (field.isShowing()) {
                field.dispatchEvent(new MouseEvent(field, MouseEvent.MOUSE_EXITED, System.currentTimeMillis(), 0,
                        -1, -1, 0, false, MouseEvent.NOBUTTON));
            }
        }
    }

    // Whether the mod has the mouse over the game's search field.
    private boolean searchEntered;

    // The mouse coming over the search field: the guide bubble of the last
    // hovered control goes (the field is not drawn under it), then the
    // field's own mouseEntered runs the search and shows its results.
    private void enterSearch(BaseCompactOptionsUI p, JTextField field) {
        if (!field.isShowing()) {
            return;
        }
        Rectangle box = Reflect.get(p, "searchBox");
        if (box != null && box.width > 0) {
            rotpa.module.game.Mouse.hover(p, new java.awt.Point(box.x + box.width / 2, box.y + box.height / 2));
        }
        field.dispatchEvent(new MouseEvent(field, MouseEvent.MOUSE_ENTERED, System.currentTimeMillis(), 0,
                field.getWidth() / 2, field.getHeight() / 2, 0, false, MouseEvent.NOBUTTON));
        searchEntered = true;
    }

    // The game's result lines, each a setting (and the page holding it).
    private void searchResults(GraphBuilder b, BaseCompactOptionsUI p, Component results, List<?> found,
            java.util.Set<ControlId> ids) {
        // The game lists the most relevant result last (nearest its field);
        // read first, it is the one heard first.
        Object[] rows = found.toArray();
        for (int k = rows.length - 1; k >= 0; k--) {
            Object r = rows[k];
            IParam<?> param = Reflect.get(r, "param");
            IParam<?> ui = Reflect.get(r, "ui");
            if (param == null) {
                continue;
            }
            ControlId rid = ControlId.referenced(param, CompositeKey.of("search-result", param.getLangLabel()));
            b.addItem(rid, onLine(result(p, results, param, ui), p, results, k, true));
            ids.add(rid);
            if (ui != null) {
                ControlId pid = ControlId.referenced(ui, CompositeKey.of("search-page", param.getLangLabel()));
                b.addItem(pid, onLine(result(p, results, ui, null), p, results, k, false));
                ids.add(pid);
            }
        }
    }

    // A result stands on its line of the game's result list: the page part
    // left of the game's " |-> ", the setting right of it. Focus is the
    // mouse resting there (ResultTextArea.mouseMoved puts its caret on it).
    private NodeVtable onLine(NodeVtable vt, BaseCompactOptionsUI p, Component results, int row, boolean setting) {
        vt.hotspot = new Hotspot(results, () -> lineBox(results, row, setting));
        vt.onFocus = () -> {
            Rectangle r = lineBox(results, row, setting);
            if (r != null && results.isShowing()) {
                rotpa.module.game.Mouse.hover(results, rotpa.module.game.Mouse.center(r));
            }
        };
        return vt;
    }

    // That part of a result line, in the result list's own coordinates; null while the list is hidden.
    private static Rectangle lineBox(Component results, int row, boolean setting) {
        if (!(results instanceof javax.swing.JTextArea) || !results.isVisible() || results.getHeight() <= 0) {
            return null;
        }
        javax.swing.JTextArea area = (javax.swing.JTextArea) results;
        try {
            if (row >= area.getLineCount()) {
                return null;
            }
            int start = area.getLineStartOffset(row);
            int end = area.getLineEndOffset(row);
            String line = area.getText(start, end - start);
            int sep = line.indexOf(IParam.ParamSearchResult.COL_SEP);
            int from = start;
            int to = end;
            if (sep >= 0) {
                if (setting) {
                    from = start + sep + IParam.ParamSearchResult.COL_SEP.length();
                } else {
                    to = start + sep;
                }
            }
            Rectangle a = area.modelToView2D(from).getBounds();
            Rectangle z = area.modelToView2D(Math.max(from, to - 1)).getBounds();
            return a.union(z);
        } catch (javax.swing.text.BadLocationException e) {
            ModLog.error("search result line " + row + " is not in the game's list", e);
            return null;
        }
    }

    // The query in the game's search field.
    private static String searchValue(JTextField field) {
        String text = field.getText();
        if (text == null || text.isEmpty()) {
            return null;
        }
        // The query as the field shows it; the game writes no count (its result lines follow).
        return text;
    }

    // A search result: the parameter (or a page holding it) acted on by the
    // game's searchMouseAction, as a click on that part of the result line.
    private NodeVtable result(BaseCompactOptionsUI p, Component area, IParam<?> param, IParam<?> page) {
        NodeVtable vt = ParamNodes.forParam(param, true, p, () -> null, nav::speakState);
        // A result line shows the setting and its page only: the page's description line
        // and guide popup follow the page's own rows, not the result list.
        List<NodeAnnouncement> own = new java.util.ArrayList<NodeAnnouncement>();
        for (NodeAnnouncement a : vt.announcements) {
            if (!AnnouncementKinds.TOOLTIP.equals(a.kind)) {
                own.add(a);
            }
        }
        vt.announcements = own;
        vt.tooltip = null;
        if (page != null) {
            List<NodeAnnouncement> parts = new java.util.ArrayList<NodeAnnouncement>(vt.announcements);
            parts.add(1, NodeAnnouncement.kinded(() -> Loc.get("ui", "options.in_page",
                    "page", ParamNodes.label(page, true)), AnnouncementKinds.TOOLTIP));
            vt.announcements = parts;
        }
        final boolean quietEnter = ParamNodes.quietEnter(param, vt.controlType);
        vt.onClick = (button, mods) -> SwingUtilities.invokeLater(() -> {
            if (quietEnter && button == 1 && mods == 0) {
                return; // a number slider: plain Enter does nothing, as on the option's own page
            }
            MouseEvent e = new MouseEvent(area, MouseEvent.MOUSE_RELEASED, System.currentTimeMillis(), mods, 0, 0, 1,
                    false, button);
            String before = ParamNodes.value(param, true);
            if (Invoke.call(p, "searchMouseAction", new Class<?>[] {MouseEvent.class, MouseWheelEvent.class,
                    IParam.class}, e, null, param) && page() == p) {
                String after = ParamNodes.value(param, true);
                if (!after.equals(before)) {
                    nav.speakState(after);
                }
            } else if (page() == p) {
                Speech.say(Loc.get("ui", "state.unavailable"));
            }
        });
        if (vt.controlType == rotpa.core.graph.ControlTypes.DROPDOWN) {
            ParamNodes.gameListDropdown(vt); // Enter: the game's list, as on the option's own page
        } else if (vt.onAdjust != null) {
            vt.onAdjust = (sign, large) -> {
                MouseWheelEvent w = new MouseWheelEvent(area, MouseEvent.MOUSE_WHEEL, System.currentTimeMillis(),
                        large ? InputEvent.SHIFT_DOWN_MASK : 0, 0, 0, 0, false, MouseWheelEvent.WHEEL_UNIT_SCROLL, 1,
                        sign > 0 ? -1 : 1);
                Invoke.call(p, "searchMouseAction", new Class<?>[] {MouseEvent.class, MouseWheelEvent.class,
                        IParam.class}, null, w, param);
                nav.speakState(ParamNodes.value(param, true));
            };
        }
        vt.details = () -> ParamNodes.hints(param);
        return vt;
    }

    /** The game's own hot keys here, in its words (MOD_OPTIONS_HELP_HK, its Shift+F1 list); F1 is the mod's key help. */
    @Override
    public java.util.List<rotpa.core.nav.KeyOffer> keys() {
        return rotpa.module.game.HelpHotkeys.offers("MOD_OPTIONS_HELP_HK", "options.game", rotpa.module.game.HelpHotkeys::modHelpKey);
    }
}
