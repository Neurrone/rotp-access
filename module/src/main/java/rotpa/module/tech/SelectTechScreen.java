package rotpa.module.tech;

import java.awt.Point;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import rotp.model.tech.Tech;
import rotp.model.tech.TechCategory;
import rotp.ui.tech.SelectNewTechUI;
import rotp.util.AdviceBox;
import rotpa.core.graph.AnnouncementKinds;
import rotpa.core.graph.CompositeKey;
import rotpa.core.graph.ControlId;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.graph.NodeAnnouncement;
import rotpa.core.graph.NodeVtable;
import rotpa.core.loc.Loc;
import rotpa.module.Narrate;
import rotpa.module.game.GameControls;
import rotpa.module.game.GameText;
import rotpa.module.game.Mouse;
import rotpa.module.game.Reflect;
import rotpa.module.screens.GameScreen;
import rotpa.module.settings.Events;

/**
 * The "choose the next research" prompt (SelectNewTechUI), which holds the
 * turn until answered. Its question is spoken and logged when it comes up;
 * the techs on offer are a list, each with its cost and description as the
 * prompt draws them, between the box's title and its footer note. Enter commits
 * the choice through the game's own path (the prompt's console entry, which
 * is its click handler's selectTech) and the turn resumes; the field's new
 * project is read back.
 *
 * <p>In hot seat the research choice is this same prompt, shown on the
 * hot-seat cover (HotSeatDecisionPanels.research) with the decision's Save
 * checkpoint under it; read the same way, the checkpoint a stop of its own.</p>
 */
final class SelectTechScreen extends GameScreen {
    private Object announced;

    SelectTechScreen() {
        super(SelectNewTechUI.class);
    }

    @Override
    public String key() {
        return "select-tech";
    }

    @Override
    public int layer() {
        // On the hot-seat cover: over the cover's own screen.
        return onCover() ? 56 : 10;
    }

    private boolean onCover() {
        return !(panel() instanceof SelectNewTechUI) && rotpa.module.multiplayer.HotSeatScreen.research() != null;
    }

    @Override
    public boolean holdsNavKeys() {
        return true; // the prompt's own Up/Down scroll past its list's end
    }

    private SelectNewTechUI ui() {
        rotp.ui.BasePanel p = panel();
        return p instanceof SelectNewTechUI ? (SelectNewTechUI) p : rotpa.module.multiplayer.HotSeatScreen.research();
    }

    @Override
    public boolean isActive() {
        SelectNewTechUI ui = ui();
        if (ui == null || !(ui.isShowing() || stranded(ui)) || ui.category() == null) {
            return false;
        }
        Boolean finished = Reflect.get(ui, "finished");
        return (finished == null || !finished) && (onCover() || super.isActive());
    }

    // The game's F1 here toggles its On-demand Advisor (SelectNewTechUI.keyPressed,
    // whatever the "show advisor" option); the mod's F1 shadows it, so the key
    // help offers it as a row (owner ruling on the advisor). Not on the
    // hot-seat cover, where the prompt does not take the game's keys.
    @Override
    public List<rotpa.core.nav.KeyOffer> keys() {
        List<rotpa.core.nav.KeyOffer> keys = new ArrayList<rotpa.core.nav.KeyOffer>();
        if (!onCover() && ui() != null) {
            keys.add(new rotpa.core.nav.KeyOffer("game.advisor", Loc.get("ui", "key.f1"),
                    Loc.get("ui", "help.advisor"),
                    () -> rotpa.module.game.GameKeys.press(java.awt.event.KeyEvent.VK_F1, 0)));
        }
        return keys;
    }

    private List<String> offered() {
        List<String> ids = Reflect.get(ui(), "availableTechs");
        return ids == null ? new ArrayList<String>() : ids;
    }

    // Each prompt builds a new list of techs on offer: its identity is the occasion.
    @Override
    public Object occasion() {
        List<String> ids = Reflect.get(ui(), "availableTechs");
        if (ids != null && ids != announced) {
            announced = ids;
            Narrate.queue(Events.TECH, question());
        }
        return ids;
    }

    private String question() {
        TechCategory cat = ui().category();
        String q = GameText.t(cat.researchKey());
        if (offered().size() > 1) {
            q = q + " " + GameText.t("TECH_CAN_CHANGE");
        }
        return q;
    }

    @Override
    public void build(GraphBuilder b) {
        SelectNewTechUI ui = ui();
        if (ui == null) {
            return;
        }
        TechCategory cat = ui.category();
        List<String> ids = offered();
        b.beginStop("techs");
        // The box's title (the question) above the list and, when there is a
        // choice, its "can change" note below: spoken together on arrival,
        // and reachable here with the arrows.
        final String title = GameText.t(cat.researchKey());
        NodeVtable head = GameControls.text(() -> title);
        head.hotspot = rotpa.module.game.DrawnText.spot(() -> title);
        b.addItem(ControlId.structural(CompositeKey.of("select-tech", "title")), head);
        ControlId first = null;
        for (int i = 0; i < ids.size(); i++) {
            Tech tech = TechText.tech(ids.get(i));
            if (tech != null) {
                ControlId id = ControlId.referenced(tech, CompositeKey.of("select-tech", tech.id()));
                b.addItem(id, node(cat, tech, i));
                if (first == null) {
                    first = id;
                }
            }
        }
        if (ids.size() > 1) {
            NodeVtable foot = GameControls.text(() -> GameText.t("TECH_CAN_CHANGE"));
            foot.hotspot = rotpa.module.game.DrawnText.spot(() -> GameText.t("TECH_CAN_CHANGE"));
            b.addItem(ControlId.structural(CompositeKey.of("select-tech", "footer")), foot);
        }
        if (first != null) {
            b.setStart(first);
        }
        if (onCover()) {
            b.beginStop("checkpoint");
            rotpa.module.multiplayer.HotSeatScreen.footer(b, ui);
        }
    }

    private NodeVtable node(final TechCategory cat, final Tech tech, final int index) {
        NodeVtable vt = new NodeVtable();
        vt.subject = tech;
        vt.controlType = rotpa.core.graph.ControlTypes.BUTTON; // Enter chooses it, as a click does
        List<NodeAnnouncement> parts = new ArrayList<NodeAnnouncement>();
        parts.add(new NodeAnnouncement(tech::name, false, AnnouncementKinds.LABEL));
        parts.add(new NodeAnnouncement(() -> GameText.t("TECH_CHOOSE_RESEARCH_COST",
                rotp.ui.RotPUI.instance().shortFmt(cat.costForTech(tech))), false, AnnouncementKinds.VALUE));
        // The description is drawn in the tech's box: part of the readout, not a tooltip.
        parts.add(NodeAnnouncement.kinded(() -> detail(cat, tech), "description").ownLine());
        vt.announcements = parts;
        vt.searchText = tech::name;
        // The tech's info box (Tech.getTechInfo) is drawn only by the
        // On-demand Advisor while it is on and the tech hovered; AdvisorWatch
        // speaks it then. Not in the buffer otherwise.
        vt.onFocus = () -> reveal(tech.id());
        SelectNewTechUI owner = ui();
        vt.hotspot = new rotpa.module.game.Hotspot(owner, () -> {
            Map<String, AdviceBox> boxes = Reflect.get(owner, "techBoxes");
            Rectangle list = Reflect.get(owner, "techListBox");
            AdviceBox box = boxes == null ? null : boxes.get(tech.id());
            return box == null || list == null ? null : box.intersection(list);
        });
        vt.onActivate = () -> choose(cat, tech, index);
        return vt;
    }

    // SelectNewTechUI.paintToImage's description: the detail, plus the
    // top-tier or obsolete note.
    private static String detail(TechCategory cat, Tech tech) {
        String detail = tech.detail();
        if (tech.quintile() == cat.maxResearchableQuintile()) {
            detail = detail + " " + GameText.t("TECH_TOP_TIER_DETAIL");
        } else if (tech.isObsolete(TechText.player())) {
            detail = detail + " " + GameText.t("TECH_OBSOLETE_DETAIL");
        }
        return detail;
    }

    private void choose(TechCategory cat, Tech tech, int index) {
        SelectNewTechUI ui = ui();
        List<String> ids = offered();
        if (ui == null || index >= ids.size() || !ids.get(index).equals(tech.id())) {
            rotpa.contracts.ModLog.error("research choice out of step with the prompt: " + tech.id(), null);
            rotpa.module.Speech.say(Loc.get("ui", "state.unavailable"));
            return;
        }
        ui.softClick();
        ui.consoleEntry(String.valueOf(index + 1));
        if (tech.id().equals(cat.currentTech())) {
            Narrate.say(Events.RESULT, TechText.researching(cat));
        } else {
            Narrate.say(Events.RESULT, Loc.get("ui", "tech.chosen", "tech", tech.name()));
        }
    }

    // The hover mirror: scroll the prompt's list (its wheel) until the box
    // is in view, then hover it.
    private void reveal(String id) {
        SelectNewTechUI ui = ui();
        if (ui == null || !ui.isShowing()) {
            return;
        }
        Map<String, AdviceBox> boxes = Reflect.get(ui, "techBoxes");
        Rectangle list = Reflect.get(ui, "techListBox");
        if (boxes == null || list == null || list.width <= 0) {
            return;
        }
        Point inList = new Point(list.x + list.width / 2, list.y + list.height / 2);
        for (int guard = 0; guard < 100; guard++) {
            AdviceBox box = boxes.get(id);
            if (box == null) {
                return;
            }
            Integer before = Reflect.get(ui, "techsY");
            if (box.y < list.y) {
                Mouse.wheel(ui, inList, -1, 0);
            } else if (box.y + box.height > list.y + list.height && box.height < list.height) {
                Mouse.wheel(ui, inList, 1, 0);
            } else {
                Mouse.hover(ui, Mouse.center(box));
                return;
            }
            Integer after = Reflect.get(ui, "techsY");
            if (before == null || before.equals(after)) {
                return; // the list scrolls no further
            }
            ui.paintImmediately(0, 0, ui.getWidth(), ui.getHeight()); // the boxes move only when painted
        }
    }
}
