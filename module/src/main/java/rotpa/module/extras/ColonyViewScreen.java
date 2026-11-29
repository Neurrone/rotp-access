package rotpa.module.extras;

import java.awt.Rectangle;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import rotp.model.empires.Empire;
import rotp.model.galaxy.ShipFleet;
import rotp.model.galaxy.StarSystem;
import rotp.model.game.GameSession;
import rotp.model.ships.ShipDesign;
import rotp.ui.planets.ColonyViewUI;
import rotpa.core.graph.CompositeKey;
import rotpa.core.graph.ControlId;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.graph.NodeVtable;
import rotpa.core.loc.Loc;
import rotpa.core.nav.KeyOffer;
import rotpa.module.game.GameControls;
import rotpa.module.game.GameText;
import rotpa.module.game.Hotspot;
import rotpa.module.game.Reflect;
import rotpa.module.screens.GameScreen;

/**
 * The colony view (ColonyViewUI, the colony's action list "Colony view"): a
 * picture of the colony, read as what it shows. Its title (the system) and
 * subtitle (the planet type), the rows of figures it draws (one per 10
 * population, one per 10 factories in rows of the colony's robotic controls,
 * one per 10 missile bases), the stargate, and the ships in orbit, design by
 * design with their counts, grouped as the game colours them (the owner's,
 * allied, at peace, no treaty, at war). Z (the game's) shows the landscape
 * alone; any click, Escape or Space returns to the map.
 */
final class ColonyViewScreen extends GameScreen {
    ColonyViewScreen() {
        super(ColonyViewUI.class);
    }

    @Override
    public String key() {
        return "colony-view";
    }

    private ColonyViewUI ui() {
        return (ColonyViewUI) panel();
    }

    @Override
    public boolean isActive() {
        ColonyViewUI ui = ui();
        return panelUncovered() && !Boolean.TRUE.equals(Reflect.get(ui, "exited")) && system() != null;
    }

    private StarSystem system() {
        Integer id = Reflect.get(ui(), "sysId");
        return id == null ? null : GameSession.instance().galaxy().system(id);
    }

    @Override
    public Object occasion() {
        return system();
    }

    @Override
    public String screenName() {
        StarSystem s = system();
        if (s == null || s.empire() == null) {
            return null;
        }
        return Loc.get("ui", "map.then", "first", s.name(), "then", subtitle(s));
    }

    private static String subtitle(StarSystem s) {
        return GameText.t(s.planet().type().description(s.empire()));
    }

    private boolean landscapeOnly() {
        return Boolean.TRUE.equals(Reflect.get(ui(), "landscapeOnly"));
    }

    private int field(String name) {
        Integer n = Reflect.get(ui(), name);
        return n == null ? 0 : n;
    }

    @Override
    public void build(GraphBuilder b) {
        final ColonyViewUI ui = ui();
        final StarSystem s = system();
        if (ui == null || s == null || s.empire() == null) {
            return;
        }
        if (landscapeOnly()) {
            // ColonyViewUI.createImage(true): the landscape alone, no title, figures or ships.
            line(b, "landscape", () -> Loc.get("ui", "colony_view.landscape_only"));
        } else {
            line(b, "title", s::name);
            line(b, "subtitle", () -> subtitle(s));
            line(b, "population", () -> Loc.plural("ui", "colony_view.population", field("speciesNum")));
            line(b, "factories", () -> Loc.plural("ui", "colony_view.factories", field("factoryNum"),
                    "rows", field("factoryRows")));
            if (field("missileNum") > 0) {
                line(b, "bases", () -> Loc.plural("ui", "colony_view.bases", field("missileNum")));
            }
            if (s.hasStargate(s.empire())) {
                line(b, "stargate", () -> Loc.get("ui", "colony_view.stargate"));
            }
            fleets(b, s);
        }
        NodeVtable exit = GameControls.button(() -> Loc.get("ui", "colony_view.exit"), null, null);
        exit.hotspot = new Hotspot(ui, () -> new Rectangle(0, 0, ui.getWidth(), ui.getHeight()));
        exit.onActivate = () -> GameControls.click(ui, new Rectangle(ui.getWidth() / 2, ui.getHeight() / 2, 1, 1),
                1, 0, "colony view");
        b.addItem(ControlId.structural(CompositeKey.of("colony-view", "exit")), exit);
    }

    // Every line is part of the one picture the panel paints (createImage): its hotspot is the panel.
    private void line(GraphBuilder b, String id, java.util.function.Supplier<String> text) {
        NodeVtable vt = GameControls.text(text);
        ColonyViewUI ui = ui();
        vt.hotspot = new Hotspot(ui, () -> new Rectangle(0, 0, ui.getWidth(), ui.getHeight()));
        b.addItem(ControlId.structural(CompositeKey.of("colony-view", id)), vt);
    }

    // ColonyViewUI.createImage's fleet groups, in its drawing order.
    private void fleets(GraphBuilder b, StarSystem s) {
        List<ShipFleet> fleets = s.orbitingFleets();
        if (fleets == null || fleets.isEmpty()) {
            return;
        }
        Empire owner = s.empire();
        String[] groups = {"own", "allied", "peace", "other", "war"};
        for (String g : groups) {
            for (ShipFleet fl : new ArrayList<ShipFleet>(fleets)) {
                Empire e = fl.empire();
                if (!group(owner, e).equals(g)) {
                    continue;
                }
                List<String> ships = ships(fl, owner);
                if (ships.isEmpty()) {
                    continue;
                }
                String text = Loc.get("ui", "colony_view.fleet", "group", Loc.get("ui", "colony_view.group." + g),
                        "empire", e.raceName(), "ships", String.join(", ", ships));
                line(b, "fleet-" + System.identityHashCode(fl), () -> text);
            }
        }
    }

    private static String group(Empire owner, Empire e) {
        if (e == owner) {
            return "own";
        }
        if (owner.alliedWith(e.id)) {
            return "allied";
        }
        if (e.atPeaceWith(owner.id)) {
            return "peace";
        }
        if (e.noTreatyWith(owner.id)) {
            return "other";
        }
        return e.atWarWith(owner.id) ? "war" : "none"; // the game draws such a fleet in no group
    }

    // ColonyViewUI.drawShip: each visible design's name and count.
    private static List<String> ships(ShipFleet fl, Empire owner) {
        int[] visible = fl.visibleShips(owner.id);
        int num = 0;
        for (int cnt : visible) {
            if (cnt > 0) {
                num++;
            }
        }
        List<String> out = new ArrayList<String>();
        for (int i = 0; i < num; i++) {
            ShipDesign d = fl.visibleDesign(owner.id, i);
            if (d != null) {
                out.add(Loc.get("ui", "colony_view.ship", "name", d.name(), "count", fl.num(d.id())));
            }
        }
        return out;
    }

    @Override
    public List<KeyOffer> keys() {
        ColonyViewUI ui = ui();
        if (ui == null) {
            return Collections.emptyList();
        }
        List<KeyOffer> out = new ArrayList<KeyOffer>();
        out.add(new KeyOffer("colony-view.z", "Z", Loc.get("ui", "colony_view.key.z"),
                () -> GameControls.key(ui, KeyEvent.VK_Z, 0)));
        out.add(new KeyOffer("colony-view.space", "Space", Loc.get("ui", "colony_view.exit"),
                () -> GameControls.key(ui, KeyEvent.VK_SPACE, 0)));
        // The game's F1 (shadowed by the mod's key help): its help bubble, read by the help overlay.
        out.add(new KeyOffer("colony-view.help", "F1", Loc.get("ui", "races.help"), ui::showHelp));
        return out;
    }
}
