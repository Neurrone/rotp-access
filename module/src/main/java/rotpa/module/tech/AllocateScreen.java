package rotpa.module.tech;

import java.awt.Point;
import java.awt.Polygon;
import java.awt.Rectangle;
import java.awt.event.KeyEvent;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import rotp.model.game.GameSession;
import rotp.model.tech.Tech;
import rotp.model.tech.TechCategory;
import rotp.model.tech.TechTree;
import rotp.ui.ExitButton;
import rotp.ui.tech.AllocateTechUI;
import rotpa.core.graph.AnnouncementKinds;
import rotpa.core.graph.CompositeKey;
import rotpa.core.graph.ControlId;
import rotpa.core.graph.ControlTypes;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.graph.GraphDir;
import rotpa.core.graph.NodeAnnouncement;
import rotpa.core.graph.NodeVtable;
import rotpa.core.loc.Loc;
import rotpa.core.nav.KeyOffer;
import rotpa.module.Narrate;
import rotpa.module.game.GameControls;
import rotpa.module.game.GameText;
import rotpa.module.game.Hints;
import rotpa.module.game.Invoke;
import rotpa.module.game.Mouse;
import rotpa.module.game.Reflect;
import rotpa.module.screens.GameScreen;
import rotpa.module.settings.Events;

/**
 * The research screen (AllocateTechUI, the map's Tech button or T). Three
 * sections: the six fields, each a slider (Left/Right the game's arrows,
 * Enter its lock; focus opens that field in the game's view); the open
 * field's tech tree, tier by tier, as the game draws it (learned, in
 * research, researchable with its cost, or out of reach), Enter starting
 * research on a tech the game offers; and the spending summary with the
 * screen's buttons. Every value is what the screen paints, read from the
 * same model calls.
 */
final class AllocateScreen extends GameScreen {
    AllocateScreen() {
        super(AllocateTechUI.class);
    }

    @Override
    public String key() {
        return "tech";
    }

    @Override
    public String screenName() {
        return GameText.t("TECH_RESEARCH");
    }

    // Focus starts on the open field's bar (build's setStart).
    @Override
    public Object initialFocusStop() {
        return null;
    }

    // Still active under the game's help overlay (its help, the info panel),
    // so focus is where it was when the overlay closes.
    @Override
    public boolean isActive() {
        if (panelUncovered()) {
            return true;
        }
        rotp.ui.BasePanel p = panel();
        if (p == null || !p.isShowing()) {
            return false;
        }
        rotp.ui.BasePanel glass = rotp.ui.RotPUI.instance().glassPane();
        rotp.ui.BasePanel inner = p.glassPane();
        return (glass == null || glass instanceof rotp.ui.game.HelpUI)
                && (inner == null || inner instanceof rotp.ui.game.HelpUI);
    }

    // Up/Down at a list's edge would change the game's open field.
    @Override
    public boolean holdsNavKeys() {
        return true;
    }

    private AllocateTechUI ui() {
        return (AllocateTechUI) panel();
    }

    private static TechTree tree() {
        return TechText.player().tech();
    }

    @Override
    public void build(GraphBuilder b) {
        AllocateTechUI ui = ui();
        if (ui == null) {
            return;
        }
        // The six field bars (owner's model, 2026-11-29): one section; Enter
        // opens a field, one open at a time as the game does. Focus starts on
        // the open one.
        b.beginStop("headers");
        for (int i = 0; i < TechTree.NUM_CATEGORIES; i++) {
            b.addItem(headerId(i), header(ui, i));
        }
        b.setStart(headerId(ui.selectedTechCategory()));

        // The open field's tree: a grid of tier columns, in a container named
        // after the field, so arriving in it (Tab, Shift+Tab, Find) says
        // which field's projects these are before the tier and the tech.
        b.beginStop("tree");
        final TechCategory open = tree().category(ui.selectedTechCategory());
        b.pushContext(CompositeKey.of("tech", "tree", ui.selectedTechCategory()), () -> TechText.field(open));
        buildTree(b, ui);
        b.popContext();

        // The right-hand "Research Points" panel, one section: its top box
        // (Empire Tech Spending) and its bottom box (Allocate Research Points),
        // each heading read on entering its group.
        b.beginStop("points");
        b.pushContext(CompositeKey.of("tech", "rp"), () -> GameText.t("TECH_RESEARCH_POINTS"));
        b.pushContext(CompositeKey.of("tech", "spending"), () -> GameText.t("TECH_EMPIRE_SPENDING"));
        buildSpending(b, ui);
        b.popContext();
        b.pushContext(CompositeKey.of("tech", "allocate"), () -> GameText.t("TECH_ALLOCATE_POINTS"));
        b.addItem(ControlId.structural("tech.balanced"), drawnText(() -> GameText.t("TECH_EMPIRE_BALANCED_DESC")));
        for (int i = 0; i < TechTree.NUM_CATEGORIES; i++) {
            b.addItem(ControlId.structural(CompositeKey.of("tech", "field", i)), field(i));
        }
        buildEqualize(b, ui);
        b.popContext();
        b.popContext();

        b.beginStop("summary");
        buildButtons(b, ui);
    }

    // A line of text the panel draws, placed where the game drew it.
    private static NodeVtable drawnText(java.util.function.Supplier<String> line) {
        NodeVtable vt = GameControls.text(line);
        vt.hotspot = rotpa.module.game.DrawnText.spot(line);
        return vt;
    }

    private static ControlId headerId(int i) {
        return ControlId.structural(CompositeKey.of("tech", "header", i));
    }

    // A field's header bar on the left (AllocateTechUI.drawCategorySummary):
    // its project and level effects; clicking a closed one opens that field's
    // tree. One field is open at a time: the six are radio buttons, the open
    // one "selected"; Enter opens one (owner's model, 2026-11-29).
    private NodeVtable header(final AllocateTechUI ui, final int i) {
        final TechCategory cat = tree().category(i);
        NodeVtable vt = new NodeVtable();
        vt.controlType = ControlTypes.RADIO;
        List<NodeAnnouncement> parts = new ArrayList<NodeAnnouncement>();
        parts.add(new NodeAnnouncement(() -> TechText.field(cat), false, AnnouncementKinds.LABEL));
        parts.add(new NodeAnnouncement(() -> ui().selectedTechCategory() == i ? Loc.get("ui", "state.selected")
                : null, true, AnnouncementKinds.SELECTED));
        // As the header bar draws it: the research bubble, "Researching: X"
        // (or "Research Completed"), the level effects.
        parts.add(NodeAnnouncement.kinded(() -> bubble(ui(), cat), "bubble"));
        parts.add(NodeAnnouncement.kinded(() -> TechText.researching(cat), "project"));
        parts.add(NodeAnnouncement.kinded(() -> String.join(", ", TechText.effects(cat)), "effects"));
        vt.announcements = parts;
        vt.searchText = () -> TechText.field(cat);
        vt.onActivate = () -> {
            AllocateTechUI owner = ui();
            if (owner.selectedTechCategory() != i) {
                GameControls.click(owner, arrayItem(owner, "catBox", i), 1, 0, "field header");
            }
        };
        vt.stateText = () -> Loc.get("ui", "tech.opened", "field", TechText.field(cat));
        // The header's box; the open field's has none (drawOpenTechCategory zeroes
        // it: not clickable), and then its title where the game draws it.
        vt.hotspot = new rotpa.module.game.Hotspot(rotpa.module.game.DrawnText.root(), () -> {
            java.awt.Shape box = arrayItem(ui, "catBox", i);
            if (GameControls.painted(box) && ui.isShowing()) {
                return javax.swing.SwingUtilities.convertRectangle(ui, box.getBounds(),
                        rotpa.module.game.DrawnText.root());
            }
            return rotpa.module.game.DrawnText.find(TechText.field(cat));
        });
        return vt;
    }

    // ---- the six fields ----

    private NodeVtable field(final int i) {
        final TechCategory cat = tree().category(i);
        NodeVtable vt = new NodeVtable();
        vt.controlType = ControlTypes.SLIDER;
        vt.subject = cat;
        List<NodeAnnouncement> parts = new ArrayList<NodeAnnouncement>();
        parts.add(new NodeAnnouncement(() -> TechText.field(cat), false, AnnouncementKinds.LABEL));
        parts.add(new NodeAnnouncement(() -> share(cat), true, AnnouncementKinds.VALUE));
        // What the slider row draws: the name, the bar, the level and the RP.
        // (The project is the field header's; the info panel is read only
        // while the game shows it, by the help overlay.)
        parts.add(NodeAnnouncement.kinded(() -> levelAndRp(cat), "research"));
        // Enter is the label's click: it locks or unlocks the field's share (as on the spending sliders).
        final java.util.function.Supplier<List<String>> hints = () -> rotpa.module.game.Hints.of()
                .add("hint.enter", Loc.get("ui", "empire.lock")).lines();
        parts.add(NodeAnnouncement.kinded(() -> String.join(". ", hints.get()), rotpa.module.game.Hints.KIND));
        vt.details = hints;
        vt.announcements = parts;
        vt.searchText = () -> TechText.field(cat);
        vt.onFocus = () -> {
            AllocateTechUI ui = ui();
            if (ui == null) {
                return;
            }
            // Only the hover: a field opens from its bar (Enter), not from its slider.
            Rectangle[] boxes = Reflect.get(ui, "sliderBox");
            if (boxes != null) {
                GameControls.hover(ui, boxes[i]);
            }
        };
        rotpa.module.game.Sliders.withEnds(vt);
        vt.onAdjust = (sign, large) -> {
            AllocateTechUI ui = ui();
            Polygon[] arrows = Reflect.get(ui, sign < 0 ? "leftArrow" : "rightArrow");
            if (arrows != null) {
                GameControls.click(ui, arrows[i], 1, 0, "research slider arrow");
            }
        };
        vt.onActivate = () -> {
            AllocateTechUI ui = ui();
            Rectangle[] labels = Reflect.get(ui, "labelBox");
            if (labels != null) {
                GameControls.click(ui, labels[i], 1, 0, "research field label");
            }
        };
        vt.stateText = () -> share(cat) + ", " + rp(cat);
        AllocateTechUI owner = ui();
        vt.hotspot = GameControls.spot(owner, () -> arrayItem(owner, "labelBox", i),
                () -> arrayItem(owner, "sliderBox", i), () -> arrayItem(owner, "leftArrow", i),
                () -> arrayItem(owner, "rightArrow", i));
        return vt;
    }

    private static java.awt.Shape arrayItem(Object owner, String field, int i) {
        Object arr = Reflect.get(owner, field);
        return arr == null ? null : (java.awt.Shape) java.lang.reflect.Array.get(arr, i);
    }

    private static String share(TechCategory cat) {
        int pct = Math.round(cat.allocationPct() * 100);
        return Loc.get("ui", cat.locked() ? "tech.share_locked" : "tech.share", "pct", pct);
    }

    private String rp(TechCategory cat) {
        AllocateTechUI ui = ui();
        float total = ui == null ? 0 : ui.totalPlanetaryResearch();
        return ui == null ? "" : ui.compactFmt(cat.currentResearch(total), 0, "NUM_FORMAT_RP");
    }

    // Drawn at the slider's right: the level above, the RP below.
    private String levelAndRp(TechCategory cat) {
        return GameText.t("TECH_LEVEL", rotp.ui.RotPUI.instance().shortFmt(cat.techLevel())) + ", " + rp(cat);
    }

    /**
     * The research bubble the field's header draws (AllocateTechUI.drawResearchBubble):
     * a gauge filled to this project's progress, or, once a discovery is
     * possible, the discovery chance it prints. Nothing when the field's
     * research is completed (the game draws no bubble).
     */
    private static String bubble(AllocateTechUI ui, TechCategory cat) {
        if (ui == null || cat.researchCompleted()) {
            return null;
        }
        float now = cat.upcomingDiscoveryChance(0);
        float next = cat.upcomingDiscoveryChance(ui.totalPlanetaryResearch());
        boolean showProgress = GameSession.instance().options().showTechProgress();
        if (next > 1) {
            String chance = Loc.get("ui", "tech.bubble.chance", "pct", (int) (100 * (next - 1)));
            if (showProgress && now <= 1) { // the fill under the printed chance
                return Loc.get("ui", "tech.bubble.now", "now", Math.round(100 * Math.max(0, now))) + ", " + chance;
            }
            return chance;
        }
        int nextPct = Math.round(100 * Math.max(0, next));
        if (showProgress) {
            return Loc.get("ui", "tech.bubble.progress", "now", Math.round(100 * Math.max(0, now)), "next", nextPct);
        }
        return Loc.get("ui", "tech.bubble.next", "next", nextPct);
    }

    // ---- the open field's tree ----

    private void buildTree(GraphBuilder b, AllocateTechUI ui) {
        // A grid, as the game draws the tree (owner's model, 2026-11-29): each
        // tier a column under its heading ("Free", "Tier 1", ...), read on
        // entering it; Up/Down through the column's cards, Left/Right to the
        // neighbouring column (the same row, or its last card). A tier not
        // available yet holds the game's "Not Available Yet." text.
        final int sel = ui.selectedTechCategory();
        final TechCategory cat = tree().category(sel);
        List<List<ControlId>> columns = new ArrayList<List<ControlId>>();
        List<TechTreeView.Tier> tiers = TechTreeView.tiers(cat);
        for (int t = 0; t < tiers.size(); t++) {
            final TechTreeView.Tier tier = tiers.get(t);
            final int columnIndex = t;
            List<ControlId> column = new ArrayList<ControlId>();
            b.pushContext(CompositeKey.of("tech", "tier", sel, tier.number), () -> tierName(tier.number));
            if (tier.unknown) {
                final String line = Loc.get("ui", "tech.tier_locked",
                        "title", GameText.t("TECH_NEXT_TIER_TITLE"), "desc", tier.unknownDesc);
                ControlId id = ControlId.structural(CompositeKey.of("tech", "tier-text", sel, tier.number));
                NodeVtable text = GameControls.text(() -> line);
                text.onFocus = () -> {
                    revealColumn(columnIndex); // scrolls by dragging the tree
                    GameControls.hover(ui, columnBox(columnIndex));
                };
                text.hotspot = new rotpa.module.game.Hotspot(ui, () -> columnBox(columnIndex));
                b.addNode(id, text);
                column.add(id);
            } else {
                for (int r = 0; r < tier.techs.size(); r++) {
                    Tech tech = tier.techs.get(r);
                    ControlId id = ControlId.referenced(tech, CompositeKey.of("tech", "tech", tech.id()));
                    NodeVtable vt = techNode(cat, tech, tier.asInfo);
                    final String pos = Loc.get("ui", "position", "index", r + 1, "count", tier.techs.size());
                    if (tier.techs.size() > 1) {
                        vt.announcements.add(NodeAnnouncement.kinded(() -> pos, AnnouncementKinds.POSITION));
                    }
                    b.addNode(id, vt);
                    column.add(id);
                }
            }
            b.popContext();
            if (!column.isEmpty()) {
                columns.add(column);
            }
        }
        for (int c = 0; c < columns.size(); c++) {
            List<ControlId> column = columns.get(c);
            for (int r = 0; r < column.size(); r++) {
                if (r > 0) {
                    b.connect(column.get(r), GraphDir.UP, column.get(r - 1));
                }
                if (r < column.size() - 1) {
                    b.connect(column.get(r), GraphDir.DOWN, column.get(r + 1));
                }
                if (c > 0) {
                    List<ControlId> left = columns.get(c - 1);
                    b.connect(column.get(r), GraphDir.LEFT, left.get(Math.min(r, left.size() - 1)));
                }
                if (c < columns.size() - 1) {
                    List<ControlId> right = columns.get(c + 1);
                    b.connect(column.get(r), GraphDir.RIGHT, right.get(Math.min(r, right.size() - 1)));
                }
            }
        }
    }

    private static String tierName(int number) {
        return number == 0 ? GameText.t("TECH_FREE_TECH") : GameText.t("TECH_CHOOSE_RESEARCH_TIER", String.valueOf(number));
    }

    // A tech's card as AllocateTechUI.drawTechBox draws it. The cards the
    // game offers as a choice right now (its yellow "Click to Research this
    // Technology" box: allowSelect) are buttons; the one in research is the
    // field's selected card; a learned one says so; one the game greys out
    // (not on this empire's tree, or past the tiers it can research) is
    // unavailable; the rest are text with their cost.
    private NodeVtable techNode(final TechCategory cat, final Tech tech, final boolean asInfo) {
        NodeVtable vt = new NodeVtable();
        vt.subject = tech;
        if (selectable(cat, tech, asInfo)) {
            vt.controlType = ControlTypes.BUTTON;
        }
        List<NodeAnnouncement> parts = new ArrayList<NodeAnnouncement>();
        parts.add(new NodeAnnouncement(tech::name, false, AnnouncementKinds.LABEL));
        parts.add(new NodeAnnouncement(() -> status(cat, tech, asInfo), true, AnnouncementKinds.VALUE));
        parts.add(new NodeAnnouncement(() -> tech.id().equals(cat.currentTech())
                ? Loc.get("ui", "state.selected") : null, true, AnnouncementKinds.SELECTED));
        // The description is drawn in the tech's box: part of the readout, not a tooltip.
        parts.add(NodeAnnouncement.kinded(tech::detail, "description").ownLine());
        parts.add(NodeAnnouncement.kinded(() -> String.join(". ",
                Hints.of().add("hint.backslash", Loc.get("ui", "tech.info_hint")).lines()), Hints.KIND));
        vt.announcements = parts;
        vt.searchText = tech::name;
        vt.onFocus = () -> reveal(tech);
        // The game's right click (or G, H, I) over a tech: its info panel.
        vt.onSecondary = () -> showInfo(tech);
        vt.hotspot = new rotpa.module.game.Hotspot(ui(), () -> drawnBox(tech));
        vt.onActivate = () -> {
            if (!selectable(cat, tech, asInfo)) {
                String status = status(cat, tech, asInfo);
                if (tech.id().equals(cat.currentTech())) {
                    status = status == null ? Loc.get("ui", "state.selected")
                            : status + ", " + Loc.get("ui", "state.selected");
                }
                // Nothing happened: read back, not an event for the log (owner, 2026-12-02).
                rotpa.module.Speech.say(status == null ? tech.name()
                        : Loc.get("ui", "tech.not_selectable", "tech", tech.name(), "status", status));
                return;
            }
            AllocateTechUI ui = ui();
            if (!ui.hotSeatCanEdit(TechText.player().id)) {
                rotpa.module.Speech.say(Loc.get("ui", "state.unavailable"));
                return;
            }
            cat.currentTech(tech);
            ui.refreshTechCategory(cat.index());
            Narrate.say(Events.RESULT, TechText.project(cat));
        };
        return vt;
    }

    private static boolean known(TechCategory cat, Tech tech) {
        return cat.knownTechs().contains(tech.id());
    }

    // drawTechBox's possible: drawn in white with its cost, not greyed.
    private static boolean possible(TechCategory cat, Tech tech, boolean asInfo) {
        return !asInfo && cat.possibleTechs().contains(tech.id());
    }

    // AllocateTechUI.drawTechBox's allowSelect: the field's project was chosen
    // this turn (TechCategory.researchStarted), so the game lets the player
    // switch it to another tech it can research.
    private static boolean selectable(TechCategory cat, Tech tech, boolean asInfo) {
        return !known(cat, tech) && cat.researchStarted() && possible(cat, tech, asInfo)
                && !tech.id().equals(cat.currentTech());
    }

    private static String status(TechCategory cat, Tech tech, boolean asInfo) {
        if (known(cat, tech)) {
            return Loc.get("ui", "tech.status.known");
        }
        if (!possible(cat, tech, asInfo)) {
            return Loc.get("ui", "state.unavailable");
        }
        return TechText.cost(cat, tech);
    }

    // Where the tree draws the tech's box on the panel, or null when scrolled out of view.
    private Rectangle drawnBox(Tech tech) {
        AllocateTechUI ui = ui();
        Map<RoundRectangle2D.Float, String> boxes = Reflect.get(ui, "techForGuide");
        Rectangle treeBox = Reflect.get(ui, "treeBox");
        Integer treeX = Reflect.get(ui, "treeX");
        Integer treeY = Reflect.get(ui, "treeY");
        if (boxes == null || treeBox == null || treeX == null || treeY == null) {
            return null;
        }
        for (Map.Entry<RoundRectangle2D.Float, String> e : boxes.entrySet()) {
            if (e.getValue().equals(tech.id())) {
                Rectangle r = e.getKey().getBounds();
                r.translate(treeBox.x - treeX, treeBox.y - treeY);
                return r.intersection(treeBox);
            }
        }
        return null;
    }

    // The hover mirror for a tech: scroll the game's tree so the tech's box
    // is in view (the game's own drag), then hover it.
    private void reveal(Tech tech) {
        AllocateTechUI ui = ui();
        if (ui == null || !ui.isShowing()) {
            return;
        }
        Map<RoundRectangle2D.Float, String> boxes = Reflect.get(ui, "techForGuide");
        Rectangle treeBox = Reflect.get(ui, "treeBox");
        Integer treeX = Reflect.get(ui, "treeX");
        Integer treeY = Reflect.get(ui, "treeY");
        if (boxes == null || treeBox == null || treeX == null || treeY == null || treeBox.width <= 0) {
            return;
        }
        RoundRectangle2D.Float box = null;
        for (Map.Entry<RoundRectangle2D.Float, String> e : boxes.entrySet()) {
            if (e.getValue().equals(tech.id())) {
                box = e.getKey();
            }
        }
        if (box == null) {
            return;
        }
        scrollTreeTo(ui, treeBox, treeX, box.x, box.width);
        Integer x = Reflect.get(ui, "treeX");
        if (x == null) {
            return;
        }
        Point p = new Point((int) (box.getCenterX() - x + treeBox.x), (int) (box.getCenterY() - treeY + treeBox.y));
        if (treeBox.contains(p)) {
            Mouse.hover(ui, p);
        }
    }

    // Scroll the game's tree (its own drag) so the image span x..x+w is centred.
    private static void scrollTreeTo(AllocateTechUI ui, Rectangle treeBox, int treeX, float x, float w) {
        int want = (int) Math.max(0, x - (treeBox.width - w) / 2);
        int delta = treeX - want; // dragTree(x): newX = treeX - x
        Point mid = new Point(treeBox.x + treeBox.width / 2, treeBox.y + treeBox.height / 2);
        int step = Math.max(1, treeBox.width / 2 - 10);
        for (int guard = 0; delta != 0 && guard < 50; guard++) {
            int d = Math.max(-step, Math.min(step, delta));
            Mouse.press(ui, mid);
            Mouse.drag(ui, new Point(mid.x + d, mid.y));
            delta -= d;
        }
    }

    // A tier column's span in the tree image (AllocateTechUI.initVisualTree:
    // each column a 100-wide gap then a 300-wide tier, scaled), scrolled into view.
    private void revealColumn(int column) {
        AllocateTechUI ui = ui();
        if (ui == null || !ui.isShowing()) {
            return;
        }
        Rectangle treeBox = Reflect.get(ui, "treeBox");
        Integer treeX = Reflect.get(ui, "treeX");
        if (treeBox == null || treeX == null || treeBox.width <= 0) {
            return;
        }
        int gap = ui.scaled(100);
        int tierW = ui.scaled(300);
        scrollTreeTo(ui, treeBox, treeX, column * (gap + tierW) + gap, tierW);
    }

    // The tier column's area on the panel, clipped to the tree's view (null when scrolled out).
    private Rectangle columnBox(int column) {
        AllocateTechUI ui = ui();
        Rectangle treeBox = ui == null ? null : Reflect.get(ui, "treeBox");
        Integer treeX = ui == null ? null : Reflect.get(ui, "treeX");
        if (treeBox == null || treeX == null) {
            return null;
        }
        int gap = ui.scaled(100);
        int tierW = ui.scaled(300);
        Rectangle r = new Rectangle(treeBox.x - treeX + column * (gap + tierW) + gap, treeBox.y, tierW, treeBox.height);
        Rectangle in = r.intersection(treeBox);
        return in.isEmpty() ? null : in;
    }

    // The info panel (AllocateTechUI.loadInfo), as the game's right click or
    // its G/H/I keys open it with the pointer over this tech: the game finds
    // the tech under the system pointer, which the mod's hover does not move,
    // so the tech is handed to the same method. The panels open as the game's
    // help overlay, read by its screen.
    private void showInfo(Tech tech) {
        AllocateTechUI ui = ui();
        if (ui == null) {
            return;
        }
        if (Invoke.call(ui, "loadInfo", new Class<?>[] {String.class}, tech == null ? null : tech.id())) {
            ui.repaint();
        } else {
            rotpa.module.Speech.say(Loc.get("ui", "state.unavailable"));
        }
    }

    // ---- the Research Points panel and the buttons ----

    private void buildSpending(GraphBuilder b, final AllocateTechUI ui) {
        b.addItem(ControlId.structural("tech.spending_desc"),
                drawnText(() -> GameText.t("TECH_EMPIRE_SPENDING_DESC")));
        b.addItem(ControlId.structural("tech.spending"), drawnText(this::spending));

        NodeVtable divert = GameControls.check(() -> GameText.t("TECH_EMPIRE_TECH_RESERVE_OPT"),
                () -> TechText.player().divertColonyExcessToResearch());
        divert.onActivate = () -> GameControls.click(ui(), Reflect.get(ui(), "techBox"), 1, 0, "divert check box");
        divert.hotspot = GameControls.spot(ui, () -> Reflect.get(ui, "techBox"));
        b.addItem(ControlId.structural("tech.divert"), divert);
    }

    private void buildEqualize(GraphBuilder b, final AllocateTechUI ui) {
        NodeVtable eq = GameControls.button(() -> GameText.t("TECH_EQUALIZE"), null,
                () -> Hints.of().add("hint.shift_enter", Loc.get("ui", "tech.equalize_shift")).lines());
        eq.onClick = (button, mods) -> {
            if (button == 1) {
                GameControls.click(ui(), Reflect.get(ui(), "equalizeButton"), 1, mods, "equalize button");
            }
        };
        eq.stateText = this::allShares;
        eq.hotspot = GameControls.spot(ui, () -> Reflect.get(ui, "equalizeButton"));
        b.addItem(ControlId.structural("tech.equalize"), eq);
    }

    private void buildButtons(GraphBuilder b, final AllocateTechUI ui) {
        NodeVtable free = GameControls.check(() -> Loc.get("ui", "tech.show_free"),
                () -> GameSession.instance().options().displayFreeTech());
        free.announcements = new ArrayList<NodeAnnouncement>(free.announcements);
        free.announcements.add(NodeAnnouncement.kinded(() -> GameControls.clean(
                GameText.t("SETTINGS_MOD_DISPLAY_FREE_TECH_DESC")), AnnouncementKinds.TOOLTIP));
        free.onActivate = () -> GameControls.key(ui(), KeyEvent.VK_F, 0);
        b.addItem(ControlId.structural("tech.free"), free);

        NodeVtable more = GameControls.button(() -> Loc.get("ui", "tech.more"), null, null);
        more.announcements = new ArrayList<NodeAnnouncement>(more.announcements);
        more.announcements.add(new NodeAnnouncement(AllocateScreen::moreValue, true, AnnouncementKinds.VALUE));
        more.onActivate = () -> GameControls.click(ui(), Reflect.get(ui(), "moreBox"), 1, 0, "more button");
        more.stateText = AllocateScreen::moreValue;
        more.hotspot = GameControls.spot(ui, () -> Reflect.get(ui, "moreBox"));
        b.addItem(ControlId.structural("tech.more"), more);

        NodeVtable help = GameControls.button(() -> Loc.get("ui", "button.help"), null,
                () -> Hints.of().add("hint.backslash", Loc.get("ui", "button.hotkeys")).lines());
        help.onClick = (button, mods) -> {
            if (button == 1 || button == 3) {
                GameControls.click(ui(), Reflect.get(ui(), "helpBox"), button, 0, "help button");
            }
        };
        help.hotspot = GameControls.spot(ui, () -> Reflect.get(ui, "helpBox"));
        b.addItem(ControlId.structural("tech.help"), help);

        NodeVtable exit = GameControls.button(() -> GameText.t("BUTTON_EXIT"), null, null);
        exit.onActivate = () -> {
            ExitButton button = GameControls.find(ui(), ExitButton.class);
            if (button != null) {
                rotpa.module.game.Mouse.click(button, Mouse.center(new Rectangle(button.getSize())), 1, 0);
            } else {
                ui().exit(true);
            }
        };
        ExitButton exitButton = GameControls.find(ui, ExitButton.class);
        if (exitButton != null) {
            exit.hotspot = GameControls.spot(exitButton);
        }
        b.addItem(ControlId.structural("tech.exit"), exit);
    }

    private String spending() {
        AllocateTechUI ui = ui();
        if (ui == null) {
            return "";
        }
        float research = 0;
        for (int i = 0; i < TechTree.NUM_CATEGORIES; i++) {
            research += tree().category(i).currentResearch(ui.totalPlanetaryResearch());
        }
        return ui.compactFmt(ui.totalPlanetaryResearchSpending, 0, "TECH_EMPIRE_DETAIL_1") + " "
                + ui.compactFmt(research, 0, "TECH_EMPIRE_DETAIL_2");
    }

    private String allShares() {
        List<String> shares = new ArrayList<String>();
        for (int i = 0; i < TechTree.NUM_CATEGORIES; i++) {
            TechCategory cat = tree().category(i);
            shares.add(TechText.field(cat) + " " + share(cat));
        }
        return String.join(", ", shares);
    }

    private static String moreValue() {
        String v = AllocateTechUI.moreTechBubbles.get();
        String key = v == null ? "NO" : v.toUpperCase();
        if (!Arrays.asList("NO", "FEW", "ALL").contains(key)) {
            key = "NO";
        }
        return Loc.get("ui", "tech.more." + key.toLowerCase());
    }

    // The game's hotkeys here (AllocateTechUI.keyPressed), for the key help.
    @Override
    public List<KeyOffer> keys() {
        final AllocateTechUI ui = ui();
        List<KeyOffer> keys = new ArrayList<KeyOffer>();
        if (ui == null) {
            return keys;
        }
        keys.add(new KeyOffer("tech.k.inc", Loc.get("ui", "key.digits", "n", 6), Loc.get("ui", "tech.key.inc"), null));
        keys.add(new KeyOffer("tech.k.dec", Loc.get("ui", "key.shift", "key", Loc.get("ui", "key.digits", "n", 6)),
                Loc.get("ui", "tech.key.dec"), null));
        keys.add(new KeyOffer("tech.k.lock", Loc.get("ui", "key.ctrl", "key", Loc.get("ui", "key.digits", "n", 6)),
                Loc.get("ui", "tech.key.lock"), null));
        keys.add(new KeyOffer("tech.k.eq", "=", GameText.t("TECH_EQUALIZE"),
                () -> GameControls.key(ui, KeyEvent.VK_EQUALS, 0)));
        keys.add(new KeyOffer("tech.k.free", "F", Loc.get("ui", "tech.show_free"),
                () -> GameControls.key(ui, KeyEvent.VK_F, 0)));
        return keys;
    }
}
