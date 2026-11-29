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
import rotpa.core.graph.NodeAnnouncement;
import rotpa.core.graph.NodeVtable;
import rotpa.core.loc.Loc;
import rotpa.core.nav.KeyOffer;
import rotpa.module.Narrate;
import rotpa.module.game.GameControls;
import rotpa.module.game.GameText;
import rotpa.module.game.Hints;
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

    @Override
    public Object initialFocusStop() {
        return "fields";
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
        b.beginStop("fields");
        for (int i = 0; i < TechTree.NUM_CATEGORIES; i++) {
            b.addItem(ControlId.structural(CompositeKey.of("tech", "field", i)), field(i));
        }
        b.beginStop("tree");
        buildTree(b, ui);
        b.beginStop("headers");
        for (int i = 0; i < TechTree.NUM_CATEGORIES; i++) {
            b.addItem(ControlId.structural(CompositeKey.of("tech", "header", i)), header(ui, i));
        }
        b.beginStop("summary");
        buildSummary(b, ui);
    }

    // A field's header bar on the left (AllocateTechUI.drawCategorySummary):
    // its project and level effects; clicking a closed one opens that field's tree.
    private NodeVtable header(final AllocateTechUI ui, final int i) {
        final TechCategory cat = tree().category(i);
        NodeVtable vt = new NodeVtable();
        vt.controlType = ControlTypes.BUTTON;
        List<NodeAnnouncement> parts = new ArrayList<NodeAnnouncement>();
        parts.add(new NodeAnnouncement(() -> TechText.field(cat), false, AnnouncementKinds.LABEL));
        parts.add(new NodeAnnouncement(() -> ui().selectedTechCategory() == i ? Loc.get("ui", "state.expanded")
                : Loc.get("ui", "state.collapsed"), true, AnnouncementKinds.VALUE));
        parts.add(new NodeAnnouncement(() -> TechText.project(cat), true, AnnouncementKinds.TOOLTIP));
        parts.add(NodeAnnouncement.kinded(() -> String.join(", ", TechText.effects(cat)), "effects"));
        vt.announcements = parts;
        vt.searchText = () -> TechText.field(cat);
        vt.details = () -> {
            List<String> lines = new ArrayList<String>();
            lines.add(TechText.project(cat));
            lines.addAll(TechText.effects(cat));
            return lines;
        };
        vt.onActivate = () -> {
            AllocateTechUI owner = ui();
            if (owner.selectedTechCategory() != i) {
                GameControls.click(owner, arrayItem(owner, "catBox", i), 1, 0, "field header");
            }
        };
        vt.stateText = () -> Loc.get("ui", "tech.opened", "field", TechText.field(cat));
        vt.hotspot = GameControls.spot(ui, () -> arrayItem(ui, "catBox", i));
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
        parts.add(new NodeAnnouncement(() -> TechText.project(cat), true, AnnouncementKinds.TOOLTIP));
        parts.add(NodeAnnouncement.kinded(() -> rpAndLevel(cat), "research"));
        vt.announcements = parts;
        vt.searchText = () -> TechText.field(cat);
        vt.details = () -> {
            List<String> lines = new ArrayList<String>();
            lines.add(TechText.project(cat));
            lines.add(rpAndLevel(cat));
            lines.addAll(TechText.effects(cat));
            lines.addAll(TechText.fieldInfo(cat, null));
            lines.add(Loc.get("ui", "tech.lock_hint"));
            return lines;
        };
        vt.onFocus = () -> {
            AllocateTechUI ui = ui();
            if (ui == null) {
                return;
            }
            ui.selectTechCategory(i);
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
        vt.stateText = () -> TechText.field(cat) + " " + share(cat) + ", " + rp(cat);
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

    private String rpAndLevel(TechCategory cat) {
        return rp(cat) + ", " + GameText.t("TECH_LEVEL", rotp.ui.RotPUI.instance().shortFmt(cat.techLevel()));
    }

    // ---- the open field's tree ----

    private void buildTree(GraphBuilder b, AllocateTechUI ui) {
        final int sel = ui.selectedTechCategory();
        final TechCategory cat = tree().category(sel);
        for (TechTreeView.Tier tier : TechTreeView.tiers(cat)) {
            if (tier.unknown) {
                final String line = Loc.get("ui", "tech.tier_locked", "tier", tierName(tier.number),
                        "title", GameText.t("TECH_NEXT_TIER_TITLE"), "desc", tier.unknownDesc);
                b.addItem(ControlId.structural(CompositeKey.of("tech", "tier", sel, tier.number)),
                        GameControls.text(() -> line));
                continue;
            }
            b.pushContext(CompositeKey.of("tech", "tier", sel, tier.number), () -> tierName(tier.number));
            for (Tech tech : tier.techs) {
                b.addItem(ControlId.referenced(tech, CompositeKey.of("tech", "tech", tech.id())),
                        techNode(cat, tech, tier.asInfo));
            }
            b.popContext();
        }
    }

    private static String tierName(int number) {
        return number == 0 ? GameText.t("TECH_FREE_TECH") : GameText.t("TECH_CHOOSE_RESEARCH_TIER", String.valueOf(number));
    }

    private NodeVtable techNode(final TechCategory cat, final Tech tech, final boolean asInfo) {
        NodeVtable vt = new NodeVtable();
        vt.subject = tech;
        List<NodeAnnouncement> parts = new ArrayList<NodeAnnouncement>();
        parts.add(new NodeAnnouncement(tech::name, false, AnnouncementKinds.LABEL));
        parts.add(new NodeAnnouncement(() -> status(cat, tech, asInfo), true, AnnouncementKinds.VALUE));
        parts.add(new NodeAnnouncement(tech::detail, false, AnnouncementKinds.TOOLTIP).ownLine());
        vt.announcements = parts;
        vt.selected = () -> tech.id().equals(cat.currentTech());
        vt.searchText = tech::name;
        vt.details = () -> {
            List<String> lines = new ArrayList<String>(TechText.info(tech));
            lines.addAll(TechText.fieldInfo(cat, tech));
            return lines;
        };
        vt.onFocus = () -> reveal(tech);
        vt.hotspot = new rotpa.module.game.Hotspot(ui(), () -> drawnBox(tech));
        vt.onActivate = () -> {
            if (!selectable(cat, tech, asInfo)) {
                Narrate.say(Events.RESULT, Loc.get("ui", "tech.not_selectable", "tech", tech.name(),
                        "status", status(cat, tech, asInfo)));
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

    private static boolean possible(TechCategory cat, Tech tech, boolean asInfo) {
        return !asInfo && (cat.possibleTechs().contains(tech.id()) || known(cat, tech));
    }

    // AllocateTechUI.drawTechBox's allowSelect.
    private static boolean selectable(TechCategory cat, Tech tech, boolean asInfo) {
        return !known(cat, tech) && cat.researchStarted() && possible(cat, tech, asInfo)
                && !tech.id().equals(cat.currentTech());
    }

    private static String status(TechCategory cat, Tech tech, boolean asInfo) {
        if (known(cat, tech)) {
            return Loc.get("ui", "tech.status.known");
        }
        if (tech.id().equals(cat.currentTech())) {
            return Loc.get("ui", "tech.status.current", "cost", TechText.cost(cat, tech));
        }
        if (!possible(cat, tech, asInfo)) {
            return Loc.get("ui", "tech.status.out_of_reach");
        }
        String cost = TechText.cost(cat, tech);
        if (selectable(cat, tech, asInfo)) {
            return cost + ", " + GameText.t("TECH_CHANGE_RESEARCH");
        }
        return cost;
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
        int want = (int) Math.max(0, box.x - (treeBox.width - box.width) / 2);
        int delta = treeX - want; // dragTree(x): newX = treeX - x
        Point mid = new Point(treeBox.x + treeBox.width / 2, treeBox.y + treeBox.height / 2);
        int step = Math.max(1, treeBox.width / 2 - 10);
        for (int guard = 0; delta != 0 && guard < 50; guard++) {
            int d = Math.max(-step, Math.min(step, delta));
            Mouse.press(ui, mid);
            Mouse.drag(ui, new Point(mid.x + d, mid.y));
            delta -= d;
        }
        Integer x = Reflect.get(ui, "treeX");
        if (x == null) {
            return;
        }
        Point p = new Point((int) (box.getCenterX() - x + treeBox.x), (int) (box.getCenterY() - treeY + treeBox.y));
        if (treeBox.contains(p)) {
            Mouse.hover(ui, p);
        }
    }

    // ---- spending summary and buttons ----

    private void buildSummary(GraphBuilder b, final AllocateTechUI ui) {
        b.addItem(ControlId.structural("tech.spending"), GameControls.text(this::spending));

        NodeVtable divert = GameControls.check(() -> GameText.t("TECH_EMPIRE_TECH_RESERVE_OPT"),
                () -> TechText.player().divertColonyExcessToResearch());
        divert.onActivate = () -> GameControls.click(ui(), Reflect.get(ui(), "techBox"), 1, 0, "divert check box");
        divert.hotspot = GameControls.spot(ui, () -> Reflect.get(ui, "techBox"));
        b.addItem(ControlId.structural("tech.divert"), divert);

        NodeVtable eq = GameControls.button(() -> GameText.t("TECH_EQUALIZE"), null,
                () -> Hints.of().add("hint.shift_enter", Loc.get("ui", "tech.equalize_shift")).lines());
        eq.announcements = new ArrayList<NodeAnnouncement>(eq.announcements);
        eq.announcements.add(new NodeAnnouncement(() -> GameText.t("TECH_EMPIRE_BALANCED_DESC"), false,
                AnnouncementKinds.TOOLTIP));
        eq.onClick = (button, mods) -> {
            if (button == 1) {
                GameControls.click(ui(), Reflect.get(ui(), "equalizeButton"), 1, mods, "equalize button");
            }
        };
        eq.stateText = this::allShares;
        eq.hotspot = GameControls.spot(ui, () -> Reflect.get(ui, "equalizeButton"));
        b.addItem(ControlId.structural("tech.equalize"), eq);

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
        return GameText.t("TECH_EMPIRE_SPENDING") + ": "
                + ui.compactFmt(ui.totalPlanetaryResearchSpending, 0, "TECH_EMPIRE_DETAIL_1") + " "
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
