package rotpa.module.design;

import java.awt.Component;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import rotp.model.game.GameSession;
import rotp.model.game.GovernorOptions;
import rotp.model.ships.ShipComponent;
import rotp.model.ships.ShipDesign;
import rotp.model.ships.ShipDesignLab;
import rotp.ui.BasePanel;
import rotp.ui.ExitButton;
import rotp.ui.RotPUI;
import rotp.ui.design.DesignUI;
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
import rotpa.module.Speech;
import rotpa.module.game.Dropdown;
import rotpa.module.game.GameControls;
import rotpa.module.game.GameText;
import rotpa.module.game.Hints;
import rotpa.module.game.Mouse;
import rotpa.module.game.Reflect;
import rotpa.module.screens.GameScreen;
import rotpa.module.settings.Events;

/**
 * The ship design screen (DesignUI, the map's Designs button or D). Three
 * sections: the design slots (the prototype and the six slots, each with
 * its copy and default-design controls); the selected design, one row per
 * part (hull size, image, tint, engine, computer, armor, shield, ECM,
 * maneuver, four weapon banks with their counts, three specials), then its
 * stats and engines as the screen draws them; and the screen's buttons with
 * the auto-design actions. A part is changed with Left/Right (the game's
 * own wheel step on it) or Enter, which opens the game's picker for it;
 * after every change the part's new value and the design's running totals
 * are read back. A deployed design is read only, as on screen, apart from
 * its automation buttons, rename and scrap.
 */
final class DesignScreen extends GameScreen {
    private final Dropdown tints;

    DesignScreen(rotpa.core.nav.GraphNavigator nav) {
        super(DesignUI.class);
        tints = new Dropdown(nav, ControlId.structural("design.tint"));
    }

    @Override
    public String key() {
        return "design";
    }

    // Set while one of the screen's own dialogs is up: coming back from it
    // is not opening the screen, so its name is not said again over the
    // dialog's result.
    private boolean inDialog;

    @Override
    public String screenName() {
        if (inDialog) {
            inDialog = false;
            return null;
        }
        return GameText.t("SHIP_DESIGN_TITLE");
    }

    @Override
    public Object initialFocusStop() {
        return "slots";
    }

    // DesignUI's Up/Down fall through into its O key (the options panel):
    // never hand it an arrow.
    @Override
    public boolean holdsNavKeys() {
        return true;
    }

    // Stays active (under them) while its own pickers and dialogs are up, so
    // focus is where it was when they close; what they did is read back then.
    @Override
    public boolean isActive() {
        BasePanel p = panel();
        if (p == null || !p.isShowing()) {
            return false;
        }
        BasePanel glass = RotPUI.instance().glassPane();
        if (glass == null || !glass.isVisible()) {
            DesignResults.settle();
            return true;
        }
        boolean ours = glass instanceof rotp.ui.design.DesignSelectionUI || glass instanceof rotp.ui.design.ConfirmScrapUI
                || glass.getClass().getName().equals("rotp.ui.design.ConfirmCreateUI")
                || glass instanceof rotp.ui.game.HelpUI; // its help: focus stays where it was
        inDialog = ours;
        return ours;
    }

    // ---- game handles ----

    private DesignUI ui() {
        return (DesignUI) panel();
    }

    private BasePanel config() {
        return Reflect.get(ui(), "configPanel");
    }

    private ShipDesign des() {
        return Reflect.call(config(), "shipDesign");
    }

    private int selectedSlot() {
        Integer s = Reflect.get(ui(), "selectedSlot");
        return s == null ? 0 : s;
    }

    private static ShipDesignLab lab() {
        return GameSession.instance().galaxy().player().shipLab();
    }

    private <T> T area(String field) {
        return Reflect.get(ui(), field);
    }

    private <T> T area(String field, int i) {
        Object arr = Reflect.get(ui(), field);
        if (arr == null) {
            return null;
        }
        @SuppressWarnings("unchecked")
        T t = (T) java.lang.reflect.Array.get(arr, i);
        return t;
    }

    // A part's hotspot: its field with the arrows beside it.
    private rotpa.module.game.Hotspot partSpot(String areaField) {
        int colon = areaField.indexOf(':');
        String base = colon < 0 ? areaField : areaField.substring(0, colon);
        final int idx = colon < 0 ? -1 : Integer.parseInt(areaField.substring(colon + 1));
        final String stem = base.endsWith("Area") ? base.substring(0, base.length() - 4) : base;
        return GameControls.spot(config(), () -> partArea(areaField),
                () -> idx < 0 ? (Shape) area(stem + "Decr") : (Shape) area(stem + "Decr", idx),
                () -> idx < 0 ? (Shape) area(stem + "Incr") : (Shape) area(stem + "Incr", idx));
    }

    private Component slotPanel(int i) {
        return area("designPanels", i);
    }

    private BasePanel slotTitlePanel() {
        for (Component c : allChildren(ui())) {
            if (c.getClass().getSimpleName().equals("SlotTitlePanel")) {
                return (BasePanel) c;
            }
        }
        return null;
    }

    private BasePanel titlePanel() {
        for (Component c : allChildren(ui())) {
            if (c.getClass().getSimpleName().equals("DesignTitlePanel")) {
                return (BasePanel) c;
            }
        }
        return null;
    }

    private static List<Component> allChildren(java.awt.Container c) {
        List<Component> out = new ArrayList<Component>();
        if (c == null) {
            return out;
        }
        for (Component child : c.getComponents()) {
            out.add(child);
            if (child instanceof java.awt.Container) {
                out.addAll(allChildren((java.awt.Container) child));
            }
        }
        return out;
    }

    @Override
    public void build(GraphBuilder b) {
        DesignUI ui = ui();
        ShipDesign des = ui == null ? null : des();
        if (des == null) {
            return;
        }
        b.beginStop("slots");
        b.pushContext(CompositeKey.of("design", "slots"), () -> GameText.t("SHIP_DESIGN_SLOTS"));
        buildSlots(b);
        b.popContext();
        buildDesign(b, des);
        b.beginStop("buttons");
        buildButtons(b, des);
    }

    // ---- slots ----

    private void buildSlots(GraphBuilder b) {
        final BasePanel title = slotTitlePanel();
        b.startRow("slot:-1");
        NodeVtable proto = slotNode(-1);
        proto.onActivate = () -> {
            if (title != null) {
                GameControls.click(title, (Shape) Reflect.get(title, "prototypeBox"), 1, 0, "prototype slot");
            }
        };
        if (title != null) {
            proto.hotspot = GameControls.spot(title, () -> (Shape) Reflect.get(title, "prototypeBox"));
        }
        b.addItem(ControlId.structural(CompositeKey.of("design", "slot", -1)), proto);
        if (title != null && GameControls.painted(Reflect.get(title, "copyButton"))) {
            NodeVtable copy = copyNode(-1);
            copy.onActivate = () -> copyInto(title, Reflect.get(title, "copyButton"),
                    lab().prototypeDesign());
            copy.hotspot = GameControls.spot(title, () -> (Shape) Reflect.get(title, "copyButton"));
            b.addItem(ControlId.structural(CompositeKey.of("design", "copy", -1)), copy);
        }
        b.endRow();
        for (int i = 0; i < ShipDesignLab.MAX_DESIGNS; i++) {
            final int slot = i;
            final Component panel = slotPanel(i);
            if (panel == null) {
                continue;
            }
            b.startRow("slot:" + i);
            NodeVtable vt = slotNode(i);
            vt.onActivate = () -> GameControls.click(panel,
                    new Rectangle(panel.getWidth() * 3 / 4, panel.getHeight() / 2, 1, 1), 1, 0, "design slot");
            vt.hotspot = GameControls.spot(panel);
            b.addItem(ControlId.structural(CompositeKey.of("design", "slot", i)), vt);
            Rectangle copyArea = area("copyButtonArea", i);
            if (GameControls.painted(copyArea)) {
                NodeVtable copy = copyNode(i);
                copy.onActivate = () -> copyInto(panel, area("copyButtonArea", slot), lab().design(slot));
                copy.hotspot = GameControls.spot(panel, () -> (Shape) area("copyButtonArea", slot));
                b.addItem(ControlId.structural(CompositeKey.of("design", "copy", i)), copy);
            }
            b.addItem(ControlId.structural(CompositeKey.of("design", "default", i)), defaultNode(i, panel));
            b.endRow();
        }
    }

    private NodeVtable slotNode(final int slot) {
        NodeVtable vt = new NodeVtable();
        vt.controlType = ControlTypes.RADIO;
        List<NodeAnnouncement> parts = new ArrayList<NodeAnnouncement>();
        parts.add(new NodeAnnouncement(() -> slotName(slot), true, AnnouncementKinds.LABEL));
        parts.add(new NodeAnnouncement(() -> selectedSlot() == slot ? Loc.get("ui", "state.selected") : null, true,
                AnnouncementKinds.SELECTED));
        // What the slot draws beside its ship: part of the readout, not a tooltip.
        // (Its help text is the On-demand Advisor's, read by AdvisorWatch while it is on.)
        parts.add(NodeAnnouncement.kinded(() -> slotSummary(slot), "summary"));
        vt.announcements = parts;
        vt.searchText = () -> slotName(slot);
        vt.selected = () -> selectedSlot() == slot;
        vt.stateText = () -> Loc.get("ui", "design.selected", "design", designTitle());
        return vt;
    }

    private String slotName(int slot) {
        if (slot < 0) {
            return GameText.t("SHIP_DESIGN_PROTOTYPE");
        }
        ShipDesign d = lab().design(slot);
        return d.active() ? d.name() : GameText.t("SHIP_DESIGN_AVAILABLE");
    }

    // What the slot draws beside its ship: the counts of a deployed design,
    // the invitation of an empty slot, the automation tags.
    private String slotSummary(int slot) {
        if (slot < 0) {
            return "";
        }
        ShipDesign d = lab().design(slot);
        List<String> parts = new ArrayList<String>();
        if (!d.active()) {
            parts.add(GameText.t(slot == selectedSlot() ? "SHIP_DESIGN_AVAILABLE_DESC2" : "SHIP_DESIGN_AVAILABLE_DESC"));
        } else {
            int[] total = Reflect.get(ui(), "shipCounts");
            int[] orbit = Reflect.get(ui(), "orbitCounts");
            int[] transit = Reflect.get(ui(), "inTransitCounts");
            int[] building = Reflect.get(ui(), "constructionCounts");
            int id = d.id();
            if (total != null && orbit != null && transit != null) {
                parts.add(GameText.t("SHIP_DESIGN_SLOT_DESC") + " " + total[id]);
                parts.add(GameText.t("SHIP_DESIGN_SLOT_DESC2") + " " + orbit[id]);
                parts.add(GameText.t("SHIP_DESIGN_SLOT_DESC3") + " " + transit[id]);
            }
            if (building != null && building[id] > 0) {
                parts.add(GameText.t("SHIP_DESIGN_SLOT_DESC4") + " " + building[id]);
            }
        }
        if (d.isDefaultDesign()) {
            parts.add(Loc.get("ui", "design.default"));
        }
        GovernorOptions gov = GameSession.instance().getGovernorOptions();
        if (d.isAutoScout()) {
            parts.add(autoTag("SHIP_DESIGN_AUTO_SCOUT", d.autoScoutShipCount(), d.isDefaultAutoScoutShipCount(),
                    gov.isAutoScout()));
        }
        if (d.isAutoAttack()) {
            parts.add(autoTag("SHIP_DESIGN_AUTO_ATTACK", d.autoAttackShipCount(), d.isDefaultAutoAttackShipCount(),
                    gov.isAutoAttack()));
        }
        if (d.isAutoColonize()) {
            parts.add(autoTag("SHIP_DESIGN_AUTO_COLONIZE", d.autoColonizeShipCount(),
                    d.isDefaultAutoColonizeShipCount(), gov.isAutoColonize()));
        }
        return String.join(", ", parts);
    }

    // The slot's automation icon: the ship count, in the colours for "the
    // governor's count" against "this design's own", and governor on or off.
    private static String autoTag(String labelKey, int count, boolean governorCount, boolean governorOn) {
        return Loc.plural("ui", "design.auto_tag", count, "label", GameText.t(labelKey),
                "source", Loc.get("ui", governorCount ? "design.auto_governor_count" : "design.auto_own_count"),
                "governor", Loc.get("ui", governorOn ? "design.governor_on" : "design.governor_off"));
    }

    private NodeVtable copyNode(final int from) {
        // Its help (SHIP_DESIGN_COPY_HELP) is the On-demand Advisor's only.
        return GameControls.button(() -> GameText.t("SHIP_DESIGN_COPY_BUTTON"), null, null);
    }

    private void copyInto(Component panel, Shape area, ShipDesign source) {
        if (!GameControls.click(panel, area, 1, 0, "copy button")) {
            return;
        }
        // An edit of the design being drawn up: spoken, not logged.
        Narrate.announce(Events.RESULT, Loc.get("ui", "design.copied", "design", designTitle()) + ". "
                + DesignText.totals(des()));
    }

    private NodeVtable defaultNode(final int slot, final Component panel) {
        Supplier<String> label = () -> GameText.t(lab().design(slot).isDefaultDesign()
                ? "SHIP_DESIGN_UNSET_DEFAULT" : "SHIP_DESIGN_SET_DEFAULT");
        NodeVtable vt = GameControls.button(label, null, () -> {
            ShipDesign d = lab().design(slot);
            return !d.isDefaultDesign() && d.canReplaceDefault()
                    ? Hints.of().add("hint.shift_enter", GameText.t("SHIP_DESIGN_SWAP_DEFAULT")).lines()
                    : new ArrayList<String>();
        });
        vt.onClick = (button, mods) -> {
            if (button != 1) {
                return;
            }
            Object slotPanel = slotPanel(slot);
            GameControls.click(panel, (Shape) Reflect.get(slotPanel, "defaultDesignArea"), 1,
                    mods & InputEvent.SHIFT_DOWN_MASK, "default design marker");
        };
        vt.hotspot = GameControls.spot(panel, () -> (Shape) Reflect.get(slotPanel(slot), "defaultDesignArea"));
        // The game writes the marker's label beside it only while it is hovered.
        vt.onFocus = () -> GameControls.hover(panel, (Shape) Reflect.get(slotPanel(slot), "defaultDesignArea"));
        vt.stateText = () -> Loc.get("ui", lab().design(slot).isDefaultDesign() ? "design.is_default" : "design.not_default",
                "design", slotName(slot));
        return vt;
    }

    // ---- the selected design ----

    private String designTitle() {
        ShipDesign d = des();
        if (selectedSlot() < 0) {
            return GameText.t("SHIP_DESIGN_PROTOTYPE_TITLE");
        }
        return d.active() ? d.name() : GameText.t("SHIP_DESIGN_NEW");
    }

    /**
     * The selected design in the screen's sections, each a stop (owner,
     * 2026-12-02): the summary box under the design's name (size, picture,
     * range to available space), Combat Stats, Engines (its type picker and
     * figures), Components (computer to maneuver), Weapons, Special Devices.
     * A part reads its whole row: "Maneuver, Class 1, Combat Speed 1, Space
     * 1.9, Power 2.0, Cost 0.7".
     */
    private void buildDesign(GraphBuilder b, final ShipDesign des) {
        final boolean editable = !des.active();
        List<String> stats = DesignText.stats(des);

        b.beginStop("design.summary");
        b.pushContext(CompositeKey.of("design", "summary"), this::designTitle);
        b.addItem(ControlId.structural("design.size"), part("size", () -> GameText.t("SHIP_DESIGN_SIZE_LABEL"),
                () -> des().sizeDesc(), "sizeFieldArea", false, null));
        if (editable) {
            imageNode(b);
            tint(b);
        }
        for (int i = 0; i < 5 && i < stats.size(); i++) {
            final int n = i;
            b.addItem(ControlId.structural(CompositeKey.of("design", "stat", i)),
                    stat(() -> DesignText.stats(des()).get(n), "combatStatsArea"));
        }
        b.popContext();

        b.beginStop("design.combat");
        b.pushContext(CompositeKey.of("design", "combat"), () -> GameText.t("SHIP_DESIGN_COMBAT_STATS_TITLE"));
        for (int i = 5; i < stats.size(); i++) {
            final int n = i;
            b.addItem(ControlId.structural(CompositeKey.of("design", "stat", i)),
                    stat(() -> DesignText.stats(des()).get(n), "combatStatsArea"));
        }
        b.popContext();

        b.beginStop("design.engines");
        b.pushContext("design.engines", () -> GameText.t("SHIP_DESIGN_ENGINES_TITLE"));
        b.addItem(ControlId.structural("design.engines_desc"),
                stat(() -> GameText.t("SHIP_DESIGN_ENGINES_DESC"), "engineStatsArea"));
        // The engine's type is the panel's picker ("Type, dropdown, Retros"), then its figures.
        b.addItem(ControlId.structural("design.engine"), part("engine",
                () -> GameText.t("SHIP_DESIGN_ENGINE_TYPE"), () -> DesignText.name(des().engine()), "engineFieldArea",
                true, () -> DesignText.engines(des())));
        List<String> engines = DesignText.engines(des);
        for (int i = 1; i < engines.size(); i++) {
            final int n = i;
            b.addItem(ControlId.structural(CompositeKey.of("design", "enginestat", i)),
                    stat(() -> DesignText.engines(des()).get(n), "engineStatsArea"));
        }
        b.popContext();

        b.beginStop("design.components");
        b.pushContext("design.components", () -> Loc.get("ui", "design.components"));
        component(b, "computer", "SHIP_DESIGN_COMPUTER_TITLE", "computerFieldArea", () -> des().computer(),
                "SHIP_DESIGN_COMPUTER_SPACE", false, "SHIP_DESIGN_HELP_3A");
        component(b, "armor", "SHIP_DESIGN_ARMOR_TITLE", "armorFieldArea", () -> des().armor(),
                "SHIP_DESIGN_COMPUTER_SPACE", true, "SHIP_DESIGN_HELP_3B");
        component(b, "shield", "SHIP_DESIGN_SHIELD_TITLE", "shieldsFieldArea", () -> des().shield(),
                "SHIP_DESIGN_COMPUTER_SPACE", false, "SHIP_DESIGN_HELP_3C");
        component(b, "ecm", "SHIP_DESIGN_ECM_TITLE", "ecmFieldArea", () -> des().ecm(),
                "SHIP_DESIGN_MANEUVER_SPACE", false, "SHIP_DESIGN_HELP_3D");
        component(b, "maneuver", "SHIP_DESIGN_MANEUVER_TITLE", "maneuverFieldArea", () -> des().maneuver(),
                "SHIP_DESIGN_MANEUVER_SPACE", false, "SHIP_DESIGN_HELP_3E");
        b.popContext();

        b.beginStop("design.weapons");
        b.pushContext("design.weapons", () -> GameText.t("SHIP_DESIGN_WEAPON_TITLE"));
        for (int i = 0; i < ShipDesign.maxWeapons; i++) {
            final int bank = i;
            b.addItem(ControlId.structural(CompositeKey.of("design", "weapon", i)), part("weapon" + i,
                    () -> Loc.get("ui", "design.weapon_bank", "label", GameText.t("SHIP_DESIGN_WEAPON_TITLE"),
                            "n", bank + 1),
                    () -> DesignText.name(des().weapon(bank)), () -> DesignText.weaponLine(des(), bank),
                    "weaponFieldArea:" + i, true, () -> DesignText.weapon(des(), bank)));
            // Its own row, below the type: Left/Right adjust both, so they cannot share one.
            b.addItem(ControlId.structural(CompositeKey.of("design", "count", i)), countNode(bank));
        }
        b.popContext();

        b.beginStop("design.specials");
        b.pushContext("design.specials", () -> GameText.t("SHIP_DESIGN_SPECIAL_TITLE"));
        for (int i = 0; i < ShipDesign.maxSpecials; i++) {
            final int slot = i;
            b.addItem(ControlId.structural(CompositeKey.of("design", "special", i)), part("special" + i,
                    () -> Loc.get("ui", "design.special_slot", "label", GameText.t("SHIP_DESIGN_SPECIAL_TITLE"),
                            "n", slot + 1),
                    () -> DesignText.name(des().special(slot)), () -> DesignText.specialLine(des(), slot),
                    "specialsFieldArea:" + i, true, () -> DesignText.special(des(), slot)));
        }
        b.popContext();
    }

    private NodeVtable stat(Supplier<String> line, String areaField) {
        NodeVtable vt = GameControls.text(line);
        vt.hotspot = GameControls.spot(config(), () -> (Shape) area(areaField));
        return vt;
    }

    private void component(GraphBuilder b, String id, final String titleKey, String areaField,
            final Supplier<ShipComponent> comp, final String spaceKey, final boolean plainCost, final String helpKey) {
        b.addItem(ControlId.structural("design." + id), part(id, () -> GameText.t(titleKey),
                () -> DesignText.name(comp.get()), () -> DesignText.rowLine(des(), comp.get(), spaceKey, plainCost),
                areaField, true,
                () -> DesignText.row(des(), comp.get(), spaceKey, plainCost)));
    }

    // The game's area for a part: "field" or "field:index" for the banks.
    private Shape partArea(String areaField) {
        int colon = areaField.indexOf(':');
        if (colon < 0) {
            return area(areaField);
        }
        return area(areaField.substring(0, colon), Integer.parseInt(areaField.substring(colon + 1)));
    }

    /**
     * One part of the design: its label and value; Left/Right the game's wheel
     * step over it; Enter opens the game's picker (opens: the part has one).
     * Read only once the design is deployed.
     */
    private NodeVtable part(final String id, final Supplier<String> label, final Supplier<String> value,
            final String areaField, final boolean opens, final Supplier<List<String>> details) {
        return part(id, label, value, null, areaField, opens, details);
    }

    // desc: the short description the row draws beside the part ("Attack Level 2"), or null.
    private NodeVtable part(final String id, final Supplier<String> label, final Supplier<String> value,
            final Supplier<String> desc, final String areaField, final boolean opens,
            final Supplier<List<String>> details) {
        NodeVtable vt = new NodeVtable();
        vt.controlType = des().active() ? ControlTypes.TEXT : (opens ? ControlTypes.DROPDOWN : ControlTypes.SLIDER);
        List<NodeAnnouncement> parts = new ArrayList<NodeAnnouncement>();
        parts.add(new NodeAnnouncement(label, false, AnnouncementKinds.LABEL));
        parts.add(new NodeAnnouncement(value, true, AnnouncementKinds.VALUE));
        if (desc != null) { // drawn in the row beside the part: readout, not a tooltip
            parts.add(NodeAnnouncement.kinded(desc, "description"));
        }
        vt.announcements = parts;
        vt.searchText = label;
        vt.details = details;
        vt.onFocus = () -> GameControls.hover(config(), partArea(areaField));
        vt.hotspot = partSpot(areaField);
        if (des().active()) {
            return vt;
        }
        vt.onAdjust = (sign, large) -> {
            String before = value.get();
            if (!GameControls.wheel(config(), partArea(areaField), sign, 0, label.get())) {
                return;
            }
            if (before.equals(value.get())) {
                Speech.say(Loc.get("ui", sign < 0 ? "design.first" : "design.last", "value", before));
            }
        };
        // Not after Enter: that opens the picker, which reads itself.
        vt.stateText = () -> RotPUI.instance().glassPane() != null ? "" : changed(label.get(), value.get());
        if (opens) {
            // A dropdown: Enter opens the game's picker; Left and Right do nothing (owner, 2026-12-01).
            vt.onAdjust = rotpa.module.game.Dropdown.NO_ARROWS;
            vt.onActivate = () -> {
                DesignResults.expect(() -> changed(label.get(), value.get()));
                GameControls.click(config(), partArea(areaField), 1, 0, label.get());
                if (RotPUI.instance().glassPane() == null) {
                    DesignResults.clear();
                }
            };
        }
        return vt;
    }

    private String changed(String label, String value) {
        return Loc.get("ui", "design.changed", "label", label, "value", value, "totals", DesignText.totals(des()));
    }

    // A weapon bank's count: Left/Right the wheel (one); Enter / Backslash
    // the game's up and down arrows, which take Shift (5), Ctrl (20) and
    // both (100).
    private NodeVtable countNode(final int bank) {
        final Supplier<String> label = () -> Loc.get("ui", "design.weapon_count", "label",
                GameText.t("SHIP_DESIGN_COUNT_LABEL"), "n", bank + 1);
        final Supplier<String> value = () -> String.valueOf(des().wpnCount(bank));
        NodeVtable vt = new NodeVtable();
        vt.controlType = des().active() ? ControlTypes.TEXT : ControlTypes.SLIDER;
        List<NodeAnnouncement> parts = new ArrayList<NodeAnnouncement>();
        parts.add(new NodeAnnouncement(label, false, AnnouncementKinds.LABEL));
        parts.add(new NodeAnnouncement(value, true, AnnouncementKinds.VALUE));
        vt.announcements = parts;
        vt.searchText = label;
        vt.details = () -> DesignText.weapon(des(), bank);
        vt.onFocus = () -> GameControls.hover(config(), (Shape) area("weaponCountArea", bank));
        vt.hotspot = partSpot("weaponCountArea:" + bank);
        if (des().active()) {
            return vt;
        }
        final Supplier<List<String>> hints = () -> Hints.of()
                .add("hint.enter", Loc.get("ui", "design.count_up"))
                .add("hint.backslash", Loc.get("ui", "design.count_down")).lines();
        parts.add(NodeAnnouncement.kinded(() -> String.join(". ", hints.get()), Hints.KIND));
        vt.details = () -> {
            List<String> l = DesignText.weapon(des(), bank);
            l.addAll(hints.get());
            return l;
        };
        rotpa.module.game.Sliders.withEnds(vt);
        vt.onAdjust = (sign, large) -> {
            if (des().weapon(bank).isNone()) {
                Speech.say(Loc.get("ui", "design.no_weapon"));
                return;
            }
            // The count's wheel runs the other way: up adds.
            GameControls.wheel(config(), (Shape) area("weaponCountArea", bank), -sign, 0, label.get());
        };
        vt.onClick = (button, mods) -> {
            if (button == 2) {
                return;
            }
            if (des().weapon(bank).isNone()) {
                Speech.say(Loc.get("ui", "design.no_weapon"));
                return;
            }
            GameControls.click(config(), (Shape) area(button == 1 ? "weaponCountIncr" : "weaponCountDecr", bank), 1,
                    mods & (InputEvent.SHIFT_DOWN_MASK | InputEvent.CTRL_DOWN_MASK), label.get());
        };
        vt.stateText = () -> changed(label.get(), value.get());
        return vt;
    }

    // The ship image: the game's arrows cycle its six pictures round
    // (ShipDesign.nextImage), so it is a dropdown of the six, "3 of 6";
    // choosing one steps the game's right arrow until it is current.
    private void imageNode(GraphBuilder b) {
        final int count = 6; // ShipDesign.seq: i % 6
        rotpa.module.game.CycleChoice.build(b, ControlId.structural("design.image"),
                () -> Loc.get("ui", "design.image"), () -> imageName(des().seq()),
                GameControls.spot(config(), () -> (Shape) area("shipImageArea"),
                        () -> (Shape) area("shipImageDecr"), () -> (Shape) area("shipImageIncr")),
                () -> GameControls.hover(config(), (Shape) area("shipImageArea")),
                new rotpa.module.game.CycleChoice.Source<Integer>() {
                    @Override
                    public List<Integer> choices() {
                        List<Integer> out = new ArrayList<Integer>();
                        for (int i = 0; i < count; i++) {
                            out.add(i);
                        }
                        return out;
                    }

                    @Override
                    public Integer current() {
                        return des().seq();
                    }

                    @Override
                    public boolean step() {
                        return GameControls.click(config(), (Shape) area("shipImageIncr"), 1, 0, "ship image arrow");
                    }

                    @Override
                    public String name(Integer i) {
                        return Loc.get("ui", "design.image_n", "n", i + 1);
                    }
                }, null);
    }

    private static String imageName(int seq) {
        return Loc.get("ui", "design.of", "n", seq + 1, "count", 6);
    }

    // The tint: the game's colour squares (shipColorArea), each clicked on
    // its own, no wheel. A dropdown (owner ruling on drawn choices): closed it
    // reads the current tint; open, one choice per square, named by its
    // closest common colour (the first square is no tint).
    private void tint(GraphBuilder b) {
        final BasePanel cfg = config();
        final Supplier<String> label = () -> GameText.t("SHIP_DESIGN_COLORS");
        List<Dropdown.Option> options = new ArrayList<Dropdown.Option>();
        rotpa.module.game.Hotspot all = new rotpa.module.game.Hotspot(cfg,
                () -> {
                    Shape s = area("shipColorArea", Math.max(0, tintIndex()));
                    return s == null ? null : s.getBounds();
                });
        for (int i = 0; i < ShipDesign.shipColors.length; i++) {
            final int c = i;
            final Supplier<Rectangle> square = () -> {
                Shape s = area("shipColorArea", c);
                return s == null ? null : s.getBounds();
            };
            all = all.with(square);
            options.add(new Dropdown.Option(ControlId.structural(CompositeKey.of("design", "tint", c)),
                    () -> tintName(c), () -> tintIndex() == c,
                    (button, mods) -> {
                        if (button == 1) {
                            GameControls.click(cfg, square.get(), 1, 0, "tint box");
                        }
                    },
                    () -> GameControls.hover(cfg, square.get()), new rotpa.module.game.Hotspot(cfg, square)));
        }
        tints.build(b, label, () -> tintName(tintIndex()), all,
                () -> GameControls.hover(cfg, (Shape) area("shipColorArea", Math.max(0, tintIndex()))),
                null, null, options);
    }

    private static String tintName(int i) {
        int id = ShipDesign.shipColors[Math.max(0, Math.min(ShipDesign.shipColors.length - 1, i))];
        // Named as the game's own colour ids name them (ImageColorizer).
        switch (id) {
            case rotp.util.ImageColorizer.YELLOW: return Loc.get("ui", "color.yellow");
            case rotp.util.ImageColorizer.ORANGE: return Loc.get("ui", "color.orange");
            case rotp.util.ImageColorizer.PURPLE: return Loc.get("ui", "color.purple");
            case rotp.util.ImageColorizer.AQUA: return Loc.get("ui", "color.aqua");
            case rotp.util.ImageColorizer.WHITE: return Loc.get("ui", "color.white");
            case rotp.util.ImageColorizer.GRAY: return Loc.get("ui", "color.grey");
            case rotp.util.ImageColorizer.RED: return Loc.get("ui", "color.red");
            case rotp.util.ImageColorizer.GREEN: return Loc.get("ui", "color.green");
            case rotp.util.ImageColorizer.BLUE: return Loc.get("ui", "color.blue");
            case rotp.util.ImageColorizer.LIGHT_BLUE: return Loc.get("ui", "color.light_blue");
            default: return Loc.get("ui", "design.tint_none");
        }
    }

    private int tintIndex() {
        int c = des().shipColor();
        for (int i = 0; i < ShipDesign.shipColors.length; i++) {
            if (ShipDesign.shipColors[i] == c) {
                return i;
            }
        }
        return 0;
    }

    // ---- buttons ----

    private void buildButtons(GraphBuilder b, ShipDesign des) {
        int slot = selectedSlot();
        if (des.active()) {
            autoToggle(b, "scout", "SHIP_DESIGN_AUTO_SCOUT", "scoutButtonArea", "SHIP_DESIGN_HELP_4H");
            if (des.isArmed()) {
                autoToggle(b, "attack", "SHIP_DESIGN_AUTO_ATTACK", "attackButtonArea", "SHIP_DESIGN_HELP_4I");
            }
            if (des.hasColonySpecial()) {
                autoToggle(b, "colonize", "SHIP_DESIGN_AUTO_COLONIZE", "colonizeButtonArea", "SHIP_DESIGN_HELP_4J");
            }
            NodeVtable rename = GameControls.button(() -> GameText.t("SHIP_DESIGN_RENAME_BUTTON"), null, null);
            rename.onActivate = () -> {
                GameControls.click(config(), (Shape) area("renameButtonArea"), 1, 0, "rename button");
            };
            rename.hotspot = GameControls.spot(config(), () -> (Shape) area("renameButtonArea"));
            b.addItem(ControlId.structural("design.rename"), rename);
            if (lab().canScrapADesign()) {
                NodeVtable scrap = GameControls.button(() -> GameText.t("SHIP_DESIGN_SCRAP_BUTTON"), null, null);
                scrap.onActivate = () -> {
                    ShipDesign target = des();
                    String name = target.name();
                    GameControls.click(config(), (Shape) area("scrapButtonArea"), 1, 0, "scrap button");
                    if (RotPUI.instance().glassPane() == null && !target.active()) {
                        // No ships of it: the game scraps at once, without asking.
                        Narrate.say(Events.RESULT, Loc.get("ui", "design.scrapped", "design", name));
                    }
                };
                scrap.hotspot = GameControls.spot(config(), () -> (Shape) area("scrapButtonArea"));
                b.addItem(ControlId.structural("design.scrap"), scrap);
            }
        } else {
            NodeVtable clear = GameControls.button(() -> GameText.t("SHIP_DESIGN_CLEAR_BUTTON"), null,
                    () -> Hints.of().add("hint.ctrl_enter", Loc.get("ui", "design.clear_weapons")).lines());
            clear.onClick = (button, mods) -> {
                if (button == 1) {
                    GameControls.click(config(), (Shape) area("clearButtonArea"), 1,
                            mods & InputEvent.CTRL_DOWN_MASK, "clear button");
                }
            };
            clear.stateText = () -> Loc.get("ui", "design.cleared", "totals", DesignText.totals(des()));
            clear.hotspot = GameControls.spot(config(), () -> (Shape) area("clearButtonArea"));
            b.addItem(ControlId.structural("design.clear"), clear);

            NodeVtable auto = GameControls.button(() -> GameText.t("SHIP_DESIGN_AUTO_BUTTON"), null,
                    () -> Hints.of().add("hint.shift_enter", Loc.get("ui", "design.auto_size")).lines());
            auto.announcements = new ArrayList<NodeAnnouncement>(auto.announcements);
            auto.onClick = (button, mods) -> {
                if (button == 1) {
                    GameControls.click(config(), (Shape) area("autoButtonArea"), 1, mods & InputEvent.SHIFT_DOWN_MASK,
                            "auto button");
                }
            };
            auto.stateText = this::designSummary;
            auto.hotspot = GameControls.spot(config(), () -> (Shape) area("autoButtonArea"));
            b.addItem(ControlId.structural("design.auto"), auto);

            if (GameControls.painted(area("createButtonArea"))) {
                NodeVtable deploy = GameControls.button(() -> GameText.t("SHIP_DESIGN_DEPLOY_BUTTON"),
                        () -> des().validConfiguration(), null);
                deploy.onActivate = () -> {
                    if (!des().validConfiguration()) {
                        Speech.say(Loc.get("ui", "design.invalid", "totals", DesignText.totals(des())));
                        return;
                    }
                    GameControls.click(config(), (Shape) area("createButtonArea"), 1, 0, "deploy button");
                };
                deploy.hotspot = GameControls.spot(config(), () -> (Shape) area("createButtonArea"));
                b.addItem(ControlId.structural("design.deploy"), deploy);
            } else if (slot < 0) {
                b.addItem(ControlId.structural("design.noslot"),
                        GameControls.text(() -> GameText.t("SHIP_DESIGN_PROTOTYPE_DESC")));
            }
            // The auto-design hotkeys (Alt+letter, Shift for a new hull size), as actions.
            for (Map.Entry<Character, String> e : autoDesigns().entrySet()) {
                final char letter = e.getKey();
                final String name = e.getValue();
                NodeVtable vt = GameControls.button(() -> name, null,
                        () -> Hints.of().add("hint.shift_enter", Loc.get("ui", "design.auto_size")).lines());
                vt.onClick = (button, mods) -> {
                    if (button != 1) {
                        return;
                    }
                    int m = InputEvent.ALT_DOWN_MASK | (mods & InputEvent.SHIFT_DOWN_MASK);
                    GameControls.key(ui(), KeyEvent.VK_A + (letter - 'A'), m);
                };
                vt.stateText = this::designSummary;
                b.addItem(ControlId.structural(CompositeKey.of("design", "autodesign", String.valueOf(letter))), vt);
            }
        }
        NodeVtable options = GameControls.button(() -> GameText.t("SETTINGS_MOD_AUTO_SEND_FLEET_UI"), null, null);
        options.onActivate = () -> GameControls.key(ui(), KeyEvent.VK_O, 0);
        b.addItem(ControlId.structural("design.options"), options);

        final BasePanel title = titlePanel();
        if (title != null) {
            NodeVtable help = GameControls.button(() -> Loc.get("ui", "button.help"), null,
                    () -> Hints.of().add("hint.backslash", Loc.get("ui", "button.hotkeys")).lines());
            help.onClick = (button, mods) -> {
                if (button == 1 || button == 3) {
                    GameControls.click(title, (Shape) Reflect.get(title, "helpBox"), button, 0, "help button");
                }
            };
            help.hotspot = GameControls.spot(title, () -> (Shape) Reflect.get(title, "helpBox"));
            b.addItem(ControlId.structural("design.help"), help);
        }
        NodeVtable exit = GameControls.button(() -> GameText.t("BUTTON_EXIT"), null, null);
        exit.onActivate = () -> {
            ExitButton button = GameControls.find(ui(), ExitButton.class);
            if (button != null) {
                Mouse.click(button, new Point(button.getWidth() / 2, button.getHeight() / 2), 1, 0);
            }
        };
        ExitButton exitButton = GameControls.find(ui(), ExitButton.class);
        if (exitButton != null) {
            exit.hotspot = GameControls.spot(exitButton);
        }
        b.addItem(ControlId.structural("design.exit"), exit);
    }

    // An automation button of a deployed design, as a toggle (Enter switches
    // it; Delete binds its count to the governor's and switches it on;
    // Backslash switches the governor's own automation), then, while it is on
    // (the game draws the count on the design then), its ship count as a
    // slider: Left/Right the game's wheel over the button, one ship a notch,
    // Shift five.
    private void autoToggle(GraphBuilder b, final String id, final String labelKey, final String areaField,
            final String helpKey) {
        final Supplier<Boolean> on = () -> {
            ShipDesign d = des();
            return "scout".equals(id) ? d.isAutoScout() : "attack".equals(id) ? d.isAutoAttack() : d.isAutoColonize();
        };
        final Supplier<String> state = () -> {
            GovernorOptions gov = GameSession.instance().getGovernorOptions();
            String onOff = Loc.get("ui", on.get() ? "state.checked" : "state.unchecked");
            boolean govOn = "scout".equals(id) ? gov.isAutoScout()
                    : "attack".equals(id) ? gov.isAutoAttack() : gov.isAutoColonize();
            return Loc.get("ui", "design.auto_state_off", "state", onOff,
                    "governor", Loc.get("ui", govOn ? "design.governor_on" : "design.governor_off"));
        };
        final Supplier<String> count = () -> {
            ShipDesign d = des();
            int n = "scout".equals(id) ? d.autoScoutShipCount()
                    : "attack".equals(id) ? d.autoAttackShipCount() : d.autoColonizeShipCount();
            boolean govCount = "scout".equals(id) ? d.isDefaultAutoScoutShipCount()
                    : "attack".equals(id) ? d.isDefaultAutoAttackShipCount() : d.isDefaultAutoColonizeShipCount();
            return Loc.plural("ui", "design.auto_count_value", n,
                    "source", Loc.get("ui", govCount ? "design.auto_governor_count" : "design.auto_own_count"));
        };
        final Supplier<List<String>> hints = () -> Hints.of()
                .add("hint.delete", Loc.get("ui", "design.auto_bind"))
                .add("hint.backslash", Loc.get("ui", "design.auto_governor")).lines();
        NodeVtable vt = new NodeVtable();
        vt.controlType = ControlTypes.TOGGLE;
        vt.announcements = new ArrayList<NodeAnnouncement>(Arrays.asList(
                new NodeAnnouncement(() -> GameText.t(labelKey), false, AnnouncementKinds.LABEL),
                new NodeAnnouncement(state, true, AnnouncementKinds.VALUE),
                NodeAnnouncement.kinded(() -> String.join(". ", hints.get()), Hints.KIND)));
        vt.details = hints; // its help text (helpKey) is the On-demand Advisor's only
        vt.onFocus = () -> GameControls.hover(config(), (Shape) area(areaField));
        vt.hotspot = GameControls.spot(config(), () -> (Shape) area(areaField));
        vt.onClick = (button, mods) -> GameControls.click(config(), (Shape) area(areaField), button, 0,
                GameText.t(labelKey));
        vt.stateText = state;
        b.addItem(ControlId.structural("design.auto." + id), vt);
        if (on.get()) {
            NodeVtable cvt = new NodeVtable();
            cvt.controlType = ControlTypes.SLIDER;
            cvt.announcements = new ArrayList<NodeAnnouncement>(Arrays.asList(
                    new NodeAnnouncement(() -> Loc.get("ui", "design.auto_count", "label", GameText.t(labelKey)),
                            false, AnnouncementKinds.LABEL),
                    new NodeAnnouncement(count, true, AnnouncementKinds.VALUE)));
            cvt.onFocus = vt.onFocus;
            cvt.hotspot = vt.hotspot;
            // The game's wheel over the button: one ship a notch, Shift five.
            cvt.onAdjust = (sign, large) -> GameControls.wheel(config(), (Shape) area(areaField), -sign,
                    large ? InputEvent.SHIFT_DOWN_MASK : 0, GameText.t(labelKey));
            cvt.stateText = count;
            b.addItem(ControlId.structural("design.autocount." + id), cvt);
        }

        // The governor's own count for this automation: the game's Alt+wheel
        // over the same button (GovernorOptions.autoScout/autoColony/autoAttack).
        final String govKey = "scout".equals(id) ? "GOVERNOR_AUTO_SCOUT_COUNT"
                : "attack".equals(id) ? "GOVERNOR_AUTO_ATTACK_COUNT" : "GOVERNOR_AUTO_COLONY_COUNT";
        final Supplier<String> govCount = () -> {
            GovernorOptions gov = GameSession.instance().getGovernorOptions();
            int n = "scout".equals(id) ? gov.getAutoScoutShipCount()
                    : "attack".equals(id) ? gov.getAutoAttackShipCount() : gov.getAutoColonyShipCount();
            return String.valueOf(n);
        };
        // "Governor's Scout Count", the game's "Scout Count: %1" without its value.
        final Supplier<String> govLabel = () -> Loc.get("ui", "design.governor_count_value", "count",
                GameText.t(govKey, "").replaceAll("[:\\s]+$", ""));
        NodeVtable gvt = new NodeVtable();
        gvt.controlType = ControlTypes.SLIDER;
        gvt.announcements = new ArrayList<NodeAnnouncement>(Arrays.asList(
                new NodeAnnouncement(govLabel, false, AnnouncementKinds.LABEL),
                new NodeAnnouncement(govCount, true, AnnouncementKinds.VALUE)));
        gvt.onFocus = vt.onFocus;
        gvt.hotspot = vt.hotspot;
        gvt.onAdjust = (sign, large) -> GameControls.wheel(config(), (Shape) area(areaField), -sign,
                InputEvent.ALT_DOWN_MASK | (large ? InputEvent.SHIFT_DOWN_MASK : 0), govCount.get());
        gvt.stateText = govCount;
        b.addItem(ControlId.structural("design.autogov." + id), rotpa.module.game.Sliders.withEnds(gvt));
    }

    // The design as it now stands, after an auto design: its parts and totals.
    private String designSummary() {
        ShipDesign d = des();
        List<String> parts = new ArrayList<String>();
        parts.add(d.sizeDesc());
        for (int i = 0; i < ShipDesign.maxWeapons; i++) {
            if (!d.weapon(i).isNone()) {
                parts.add(d.wpnCount(i) + " " + d.weapon(i).name());
            }
        }
        for (int i = 0; i < ShipDesign.maxSpecials; i++) {
            if (!d.special(i).isNone()) {
                parts.add(d.special(i).name());
            }
        }
        return String.join(", ", parts) + ". " + DesignText.totals(d);
    }

    // The auto-design actions and their names, from the game's own hotkey
    // help ("(Shift) Alt-B : Auto build Bomber ship").
    private static Map<Character, String> autoDesigns() {
        Map<Character, String> out = new LinkedHashMap<Character, String>();
        for (String line : GameControls.lines(GameText.t("SHIP_DESIGN_HELP_HK"))) {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("Alt-([A-Z])\\s*:\\s*(.+)$").matcher(line);
            if (m.find()) {
                out.put(m.group(1).charAt(0), m.group(2).trim());
            }
        }
        if (out.isEmpty()) {
            rotpa.contracts.ModLog.error("no auto-design keys found in SHIP_DESIGN_HELP_HK", null);
        }
        return out;
    }

    @Override
    public List<KeyOffer> keys() {
        List<KeyOffer> keys = new ArrayList<KeyOffer>();
        final DesignUI ui = ui();
        if (ui == null || des() == null) {
            return keys;
        }
        rotpa.core.nav.KeyOffer advisorRow = rotpa.module.game.GameKeys.advisor();
        if (advisorRow != null) {
            keys.add(advisorRow);
        }
        if (des().active()) {
            keys.add(new KeyOffer("design.k.r", "R", GameText.t("SHIP_DESIGN_RENAME_BUTTON"),
                    () -> GameControls.key(ui, KeyEvent.VK_R, 0)));
            if (lab().canScrapADesign()) {
                keys.add(new KeyOffer("design.k.s", "S", GameText.t("SHIP_DESIGN_SCRAP_BUTTON"),
                        () -> GameControls.key(ui, KeyEvent.VK_S, 0)));
            }
        } else {
            keys.add(new KeyOffer("design.k.d", "D", GameText.t("SHIP_DESIGN_DEPLOY_BUTTON"),
                    () -> GameControls.key(ui, KeyEvent.VK_D, 0)));
            keys.add(new KeyOffer("design.k.c", "C", GameText.t("SHIP_DESIGN_CLEAR_BUTTON"),
                    () -> GameControls.key(ui, KeyEvent.VK_C, 0)));
        }
        keys.add(new KeyOffer("design.k.o", "O", GameText.t("SETTINGS_MOD_AUTO_SEND_FLEET_UI"),
                () -> GameControls.key(ui, KeyEvent.VK_O, 0)));
        return keys;
    }
}
