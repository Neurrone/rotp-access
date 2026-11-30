package rotpa.module.map;

import java.awt.Rectangle;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import rotp.model.Sprite;
import rotp.model.empires.Empire;
import rotp.model.galaxy.ShipFleet;
import rotp.model.galaxy.StarSystem;
import rotp.model.game.GameSession;
import rotp.model.ships.ShipDesign;
import rotp.ui.BasePanel;
import rotp.ui.RotPUI;
import rotp.ui.main.MainUI;
import rotp.ui.main.overlay.IMapOverlay;
import rotp.ui.main.overlay.MapOverlayAllocateSystems;
import rotp.ui.main.overlay.MapOverlayBombardPrompt;
import rotp.ui.main.overlay.MapOverlayBombardedNotice;
import rotp.ui.main.overlay.MapOverlayColonizePrompt;
import rotp.ui.main.overlay.MapOverlayShipsConstructed;
import rotp.ui.main.overlay.MapOverlaySystemsScouted;
import rotpa.contracts.ModLog;
import rotpa.core.graph.CompositeKey;
import rotpa.core.graph.ControlId;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.graph.NodeVtable;
import rotpa.core.loc.Loc;
import rotpa.core.nav.AccessScreen;
import rotpa.core.nav.ScreenManager;
import rotpa.module.Narrate;
import rotpa.module.Speech;
import rotpa.module.game.GameControls;
import rotpa.module.game.GameText;
import rotpa.module.game.Hotspot;
import rotpa.module.game.Reflect;
import rotpa.module.settings.Events;

/**
 * The map's mid-turn prompts and reports (MapOverlay*): colonize, bombard,
 * bombarded, systems scouted, ships constructed, new colonies to allocate.
 * Each page is read out and logged when it comes up (its text composed as
 * the overlay's paint composes it), its lines stay readable, and its
 * choices are buttons that run the overlay's own handlers. The turn waits
 * on these pages: an answer is sent once per page (a second press is
 * refused), and Escape is the overlay's own.
 */
public final class PromptScreens {
    private PromptScreens() {
    }

    public static void register(ScreenManager screens, GalaxyMap map) {
        screens.register(new Colonize());
        screens.register(new Bombard());
        screens.register(new Bombarded());
        screens.register(new Scouted());
        screens.register(new ShipsBuilt());
        screens.register(new Allocate(map));
        screens.register(new ColonizeNaming());
        screens.register(new GroundBattle());
    }

    /** Whether one of these screens reads the overlay (the map then does not announce its title). */
    static boolean reads(Object overlay) {
        return overlay instanceof MapOverlayColonizePrompt || overlay instanceof MapOverlayBombardPrompt
                || overlay instanceof MapOverlayBombardedNotice || overlay instanceof MapOverlaySystemsScouted
                || overlay instanceof MapOverlayShipsConstructed || overlay instanceof MapOverlayAllocateSystems
                // read by the diplomacy screens (EspionageMissionScreen, SpyReportScreen): their
                // notice already says the title, and a second one cut off the focus readout
                || overlay instanceof rotp.ui.main.overlay.MapOverlayEspionageMission
                || overlay instanceof rotp.ui.main.overlay.MapOverlaySpies;
    }

    // ---- the shared base ----

    abstract static class OverlayScreen<T extends IMapOverlay> extends AccessScreen {
        private final Class<T> type;
        private String announced;
        private Object occasion;
        private Object answered; // the occasion already answered

        OverlayScreen(Class<T> type) {
            this.type = type;
        }

        static MainUI main() {
            RotPUI ui = RotPUI.instance();
            BasePanel p = ui == null ? null : ui.selectedPanel();
            if (!(p instanceof MainUI) || ui.glassPane() != null || p.glassPane() != null || !p.isShowing()) {
                return null;
            }
            return (MainUI) p;
        }

        T overlay() {
            MainUI m = main();
            IMapOverlay o = m == null ? null : m.overlay();
            return type.isInstance(o) ? type.cast(o) : null;
        }

        @Override
        public boolean isActive() {
            T o = overlay();
            return o != null && GameMap.inGame() && shown(o);
        }

        /** The overlay is really up (not between init and its first answer, not already answered). */
        boolean shown(T o) {
            return true;
        }

        @Override
        public int layer() {
            return 30;
        }

        @Override
        public boolean allowsTypeahead() {
            return false;
        }

        @Override
        public boolean holdsNavKeys() {
            return true;
        }

        @Override
        public Object initialFocusStop() {
            return "choices";
        }

        /** What makes this page a page of its own (a new key re-opens the screen). */
        abstract String pageKey(T o);

        /** The page's text, line by line, as the overlay paints it. */
        abstract List<String> lines(T o);

        abstract void choices(GraphBuilder b, T o);

        @Override
        public Object occasion() {
            T o = overlay();
            if (o == null) {
                return occasion;
            }
            // With the turn: the same page next turn (the same fleet over the same
            // colony, asked again) is a new occasion, announced and answerable.
            String key = type.getSimpleName() + "|" + GameMap.galaxy().currentTurn() + "|" + pageKey(o);
            if (!key.equals(announced)) {
                announced = key;
                occasion = new Object();
                Narrate.say(Events.NOTICE, sentences(lines(o)));
            }
            return occasion;
        }

        @Override
        public void build(GraphBuilder b) {
            T o = overlay();
            if (o == null) {
                return;
            }
            b.beginStop("page");
            List<String> lines = lines(o);
            for (int i = 0; i < lines.size(); i++) {
                final String line = lines.get(i);
                NodeVtable vt = GameControls.text(() -> line);
                // Where the overlay draws it (painted over the map, so the latest drawing
                // of a name the map also shows is the overlay's).
                vt.hotspot = rotpa.module.game.DrawnText.spot(() -> line);
                b.addItem(ControlId.structural(CompositeKey.of(key(), "line", i)), vt);
            }
            b.beginStop("choices");
            choices(b, o);
        }

        /** A choice that answers the page: sent once, through the overlay's own handler. */
        void answer(GraphBuilder b, String id, Supplier<String> label, Hotspot spot, Runnable run) {
            NodeVtable vt = GameControls.button(label, null, null);
            vt.onActivate = () -> {
                if (answered != null && answered == occasion) {
                    Speech.say(Loc.get("ui", "prompt.answered"));
                    return;
                }
                answered = occasion;
                try {
                    run.run();
                } catch (RuntimeException e) {
                    ModLog.error(key() + ": answering " + id + " failed", e);
                    Speech.say(Loc.get("ui", "target.failed"));
                }
            };
            vt.hotspot = spot;
            b.addItem(ControlId.structural(CompositeKey.of(key(), id)), vt);
        }

        /** A choice that does not answer the page (a flag, the next system). */
        void button(GraphBuilder b, String id, Supplier<String> label, Hotspot spot, Runnable run) {
            NodeVtable vt = GameControls.button(label, null, null);
            vt.onActivate = run;
            vt.hotspot = spot;
            b.addItem(ControlId.structural(CompositeKey.of(key(), id)), vt);
        }

        /** The overlay's own key handler, with one of its hotkeys. */
        static void key(IMapOverlay o, int code) {
            char ch = code >= KeyEvent.VK_A && code <= KeyEvent.VK_Z ? (char) ('a' + code - KeyEvent.VK_A)
                    : KeyEvent.CHAR_UNDEFINED;
            o.handleKeyPress(new KeyEvent(RotPUI.instance(), KeyEvent.KEY_PRESSED, System.currentTimeMillis(), 0,
                    code, ch));
        }

        /** A sprite of the overlay as a hotspot (its box, in the map panel's coordinates). */
        static Hotspot sprite(Object overlay, String field) {
            MainUI m = main();
            return new Hotspot(m == null ? null : m.map(), () -> {
                Object s = Reflect.get(overlay, field);
                return s instanceof Sprite && ((Sprite) s).getBox() != null ? new Rectangle(((Sprite) s).getBox())
                        : null;
            });
        }

        /** "Click to continue": the ClickToContinueSprite takes a click anywhere on the map. */
        static Hotspot anywhere() {
            MainUI m = main();
            return m == null ? null : GameControls.spot(m.map());
        }

        static void flagButtons(OverlayScreen<?> scr, GraphBuilder b, Object overlay, final int sysId) {
            // The prompt's one flag (SystemFlagSprite): drawn in the system's flag colour;
            // left click next colour, right click previous, middle click reset.
            Empire pl = GameMap.player();
            List<String> hints = rotpa.module.game.Hints.of()
                    .add("hint.backslash", Loc.get("ui", "combat.prompt.flag_back"))
                    .add("hint.delete", Loc.get("ui", "action.flag.reset")).lines();
            NodeVtable vt = GameControls.button(() -> Loc.get("ui", "combat.prompt.flag"), null, () -> hints);
            List<rotpa.core.graph.NodeAnnouncement> parts = new ArrayList<rotpa.core.graph.NodeAnnouncement>(
                    vt.announcements);
            parts.add(1, rotpa.core.graph.NodeAnnouncement.kinded(() -> flagText(sysId),
                    rotpa.core.graph.AnnouncementKinds.VALUE));
            vt.announcements = parts;
            vt.onClick = (button, mods) -> {
                if (button == 2) {
                    pl.sv.resetFlagColor(sysId);
                } else {
                    pl.sv.toggleFlagColor(sysId, button == 3);
                }
                flagSaid(sysId);
            };
            vt.hotspot = sprite(overlay, "flagButton");
            b.addItem(ControlId.structural(CompositeKey.of(scr.key(), "flag")), vt);
        }

        private static String flagText(int sysId) {
            List<String> flags = Glance.flags(GameMap.galaxy().system(sysId));
            return flags.isEmpty() ? Loc.get("ui", "empire.flag.none") : String.join(", ", flags);
        }

        private static void flagSaid(int sysId) {
            MainUI m = main();
            if (m != null) {
                m.repaint();
            }
            List<String> flags = Glance.flags(GameMap.galaxy().system(sysId));
            Speech.say(flags.isEmpty() ? Loc.get("ui", "map.flag.none") : String.join(", ", flags));
        }
    }

    // ---- shared text ----

    /** Lines read as one passage: joined by full stops, without doubling a line's own. */
    static String sentences(List<String> lines) {
        List<String> out = new ArrayList<String>();
        for (String l : lines) {
            String t = l == null ? "" : l.trim();
            while (t.endsWith(".")) {
                t = t.substring(0, t.length() - 1);
            }
            if (!t.isEmpty()) {
                out.add(t);
            }
        }
        return String.join(". ", out);
    }

    /** The planet block of the colonize, bombard and scouting pages, top to bottom. */
    static List<String> planetInfo(StarSystem sys, String name, boolean descriptive) {
        Empire pl = GameMap.player();
        int id = sys.id;
        List<String> out = new ArrayList<String>();
        out.add(name);
        if (descriptive && pl.sv.isColonized(id)) {
            out.add(pl.sv.descriptiveName(id));
        }
        if (sys.planet().type().isAsteroids()) {
            out.add(GameText.t("MAIN_SCOUT_NO_PLANET"));
        } else {
            out.add(GameControls.clean(GameText.t("MAIN_SCOUT_TYPE", GameText.t(sys.planet().type().key()),
                    String.valueOf((int) sys.planet().maxSize()))));
        }
        if (pl.isEnvironmentHostile(sys)) {
            out.add(GameText.t("MAIN_SCOUT_HOSTILE_DESC"));
        } else if (pl.isEnvironmentFertile(sys)) {
            out.add(GameText.t("MAIN_SCOUT_FERTILE_DESC"));
        } else if (pl.isEnvironmentGaia(sys)) {
            out.add(GameText.t("MAIN_SCOUT_GAIA_DESC"));
        }
        if (pl.sv.isOrionArtifact(id)) {
            out.add(GameText.t("MAIN_SCOUT_ANCIENTS_DESC"));
        } else if (pl.sv.isArtifact(id)) {
            out.add(GameText.t("MAIN_SCOUT_ARTIFACTS_DESC"));
        }
        if (pl.sv.isUltraPoor(id)) {
            out.add(GameText.t("MAIN_SCOUT_ULTRA_POOR_DESC"));
        } else if (pl.sv.isPoor(id)) {
            out.add(GameText.t("MAIN_SCOUT_POOR_DESC"));
        } else if (pl.sv.isRich(id)) {
            out.add(GameText.t("MAIN_SCOUT_RICH_DESC"));
        } else if (pl.sv.isUltraRich(id)) {
            out.add(GameText.t("MAIN_SCOUT_ULTRA_RICH_DESC"));
        }
        return out;
    }

    private static int num(Object o, String field) {
        Integer v = Reflect.get(o, field);
        return v == null ? 0 : v;
    }

    // The bombard pages' data line: each value, with its change (or the yellow estimate before bombing).
    static List<String> damage(Object o, boolean bombarded, boolean estimates) {
        List<String> out = new ArrayList<String>();
        out.add(change(GameText.t("MAIN_BOMBARD_POPULATION", String.valueOf(num(o, "endPop"))),
                num(o, "endPop") - num(o, "pop"), estimates && !bombarded ? -num(o, "estKills") : null));
        out.add(change(GameText.t("MAIN_BOMBARD_FACTORIES", String.valueOf(num(o, "endFact"))),
                num(o, "endFact") - num(o, "fact"), estimates && !bombarded ? -num(o, "estFactoryKills") : null));
        out.add(change(GameText.t("MAIN_BOMBARD_BASES", String.valueOf(num(o, "endBases"))),
                num(o, "endBases") - num(o, "bases"), null));
        out.add(GameText.t("MAIN_BOMBARD_SHIELD", String.valueOf(num(o, "shield"))));
        return out;
    }

    private static String change(String value, int lost, Integer estimate) {
        if (lost < 0) {
            return value + " " + GameText.t("MAIN_BOMBARD_DMG", String.valueOf(lost));
        }
        if (estimate != null) {
            return Loc.get("ui", "prompt.estimate", "value", value,
                    "estimate", GameText.t("MAIN_BOMBARD_DMG", String.valueOf(estimate)));
        }
        return value;
    }

    // ---- colonize (MapOverlayColonizePrompt) ----

    static final class Colonize extends OverlayScreen<MapOverlayColonizePrompt> {
        Colonize() {
            super(MapOverlayColonizePrompt.class);
        }

        @Override
        public String key() {
            return "colonize-prompt";
        }

        @Override
        boolean shown(MapOverlayColonizePrompt o) {
            return o.drawSprites();
        }

        @Override
        String pageKey(MapOverlayColonizePrompt o) {
            ShipFleet fl = Reflect.get(o, "fleet");
            return Reflect.get(o, "sysId") + "|" + System.identityHashCode(fl);
        }

        @Override
        List<String> lines(MapOverlayColonizePrompt o) {
            int id = num(o, "sysId");
            StarSystem sys = GameMap.galaxy().system(id);
            Empire pl = GameMap.player();
            List<String> out = new ArrayList<String>();
            out.add(o.displayYearOrTurn()); // the year or turn the prompt draws at its left
            out.add(GameText.t("MAIN_COLONIZE_TITLE", pl.sv.name(id)));
            if (sys.hasPlague()) {
                out.add(GameControls.clean(GameText.t("MAIN_COLONIZE_PLAGUE")));
            }
            out.addAll(planetInfo(sys, pl.sv.name(id), false));
            out.add(GameText.t("MAIN_COLONIZE_PROMPT"));
            return out;
        }

        @Override
        void choices(GraphBuilder b, MapOverlayColonizePrompt o) {
            final int id = num(o, "sysId");
            answer(b, "yes", () -> GameText.t("MAIN_COLONIZE_YES"), sprite(o, "yesButton"), o::colonizeYes);
            answer(b, "no", () -> GameText.t("MAIN_COLONIZE_NO"), sprite(o, "noButton"), () -> {
                o.colonizeNo();
                Narrate.say(Events.RESULT, Loc.get("ui", "prompt.not_colonized",
                        "system", GameMap.player().sv.name(id)));
            });
            flagButtons(this, b, o, id);
        }
    }

    // ---- bombard (MapOverlayBombardPrompt) ----

    static final class Bombard extends OverlayScreen<MapOverlayBombardPrompt> {
        Bombard() {
            super(MapOverlayBombardPrompt.class);
        }

        @Override
        public String key() {
            return "bombard-prompt";
        }

        @Override
        String pageKey(MapOverlayBombardPrompt o) {
            ShipFleet fl = Reflect.get(o, "fleet");
            return Reflect.get(o, "sysId") + "|" + System.identityHashCode(fl) + "|" + Reflect.is(o, "bombarded");
        }

        @Override
        List<String> lines(MapOverlayBombardPrompt o) {
            Empire pl = GameMap.player();
            int id = num(o, "sysId");
            StarSystem sys = GameMap.galaxy().system(id);
            boolean bombarded = Reflect.is(o, "bombarded");
            List<String> out = new ArrayList<String>();
            String name = pl.sv.knownName(id);
            out.add(o.displayYearOrTurn()); // the year or turn the prompt draws at its left
            if (bombarded) {
                out.add(GameText.t("MAIN_BOMBARD_COMPLETE"));
            } else {
                ShipFleet fl = Reflect.get(o, "fleet");
                boolean war = fl != null && fl.empire().atWarWith(sys.empId());
                String title = GameText.t(war ? "MAIN_BOMBARD_TITLE" : "NEUTRAL_BOMBARD_TITLE", name);
                out.add(sys.empire() == null ? title : sys.empire().replaceTokens(title, "alien"));
                int transports = num(o, "transports");
                if (transports > 0) {
                    out.add(pl.replaceTokens(GameText.t("MAIN_BOMBARD_TROOPS", String.valueOf(transports)), "alien"));
                }
                out.add(GameText.t("MAIN_BOMBARD_PROMPT"));
            }
            out.addAll(damage(o, bombarded, true));
            if (sys.empire() == null) {
                out.add(GameText.t("MAIN_BOMBARD_DESTROYED"));
            }
            out.addAll(planetInfo(sys, name, false));
            return out;
        }

        @Override
        void choices(GraphBuilder b, MapOverlayBombardPrompt o) {
            if (Reflect.is(o, "bombarded")) {
                answer(b, "continue", () -> GameControls.clean(GameText.t("CLICK_CONTINUE")),
                        anywhere(), () -> main().advanceMap());
                return;
            }
            boolean target = GameSession.instance().options().targetBombardAllowedForPlayer();
            answer(b, "yes", () -> GameText.t(target ? "MAIN_BOMBARD_DROP_ALL" : "MAIN_BOMBARD_YES"),
                    sprite(o, "yesButton"), o::bombardYes);
            if (target) {
                answer(b, "target", () -> GameText.t("MAIN_BOMBARD_TARGET",
                        String.valueOf(GameSession.instance().options().selectedBombingTarget())),
                        sprite(o, "targetButton"), o::bombardTarget);
            }
            answer(b, "no", () -> GameText.t("MAIN_BOMBARD_NO"), sprite(o, "noButton"), o::bombardCancel);
            flagButtons(this, b, o, num(o, "sysId"));
        }
    }

    // ---- bombarded (MapOverlayBombardedNotice) ----

    static final class Bombarded extends OverlayScreen<MapOverlayBombardedNotice> {
        Bombarded() {
            super(MapOverlayBombardedNotice.class);
        }

        @Override
        public String key() {
            return "bombarded-notice";
        }

        @Override
        String pageKey(MapOverlayBombardedNotice o) {
            ShipFleet fl = Reflect.get(o, "fleet");
            return Reflect.get(o, "sysId") + "|" + System.identityHashCode(fl) + "|" + num(o, "endPop");
        }

        @Override
        List<String> lines(MapOverlayBombardedNotice o) {
            Empire pl = GameMap.player();
            int id = num(o, "sysId");
            StarSystem sys = GameMap.galaxy().system(id);
            Empire attacker = Reflect.get(o, "attacker");
            List<String> out = new ArrayList<String>();
            String title = GameText.t("MAIN_BOMBARDED_TITLE", pl.sv.knownName(id),
                    attacker == null ? "" : attacker.raceName());
            out.add(attacker == null ? title : attacker.replaceTokens(title, "alien"));
            out.add(o.displayYearOrTurn()); // the year or turn the notice draws beside its title
            out.addAll(damage(o, true, false));
            if (sys.empire() == null) {
                out.add(GameText.t("MAIN_BOMBARD_DESTROYED"));
            }
            out.addAll(planetInfo(sys, pl.sv.knownName(id), false));
            return out;
        }

        @Override
        void choices(GraphBuilder b, MapOverlayBombardedNotice o) {
            answer(b, "continue", () -> GameControls.clean(GameText.t("CLICK_CONTINUE")), anywhere(),
                    () -> main().advanceMap());
        }
    }

    // ---- systems scouted (MapOverlaySystemsScouted) ----

    static final class Scouted extends OverlayScreen<MapOverlaySystemsScouted> {
        Scouted() {
            super(MapOverlaySystemsScouted.class);
        }

        @Override
        public String key() {
            return "systems-scouted";
        }

        @Override
        boolean shown(MapOverlaySystemsScouted o) {
            List<StarSystem> list = Reflect.get(o, "orderedSystems");
            return o.drawSprites() && list != null && !list.isEmpty();
        }

        private static StarSystem current(MapOverlaySystemsScouted o) {
            List<StarSystem> list = Reflect.get(o, "orderedSystems");
            int i = num(o, "systemIndex");
            return list == null || i < 0 || i >= list.size() ? null : list.get(i);
        }

        @Override
        String pageKey(MapOverlaySystemsScouted o) {
            StarSystem s = current(o);
            List<StarSystem> list = Reflect.get(o, "orderedSystems");
            return (s == null ? -1 : s.id) + "|" + System.identityHashCode(list);
        }

        @Override
        List<String> lines(MapOverlaySystemsScouted o) {
            Empire pl = GameMap.player();
            StarSystem sys = current(o);
            List<String> out = new ArrayList<String>();
            out.add(o.displayYearOrTurn()); // the year or turn the notice draws at its left
            out.add(GameText.t("MAIN_SCOUT_TITLE"));
            if (sys == null) {
                return out;
            }
            List<StarSystem> scouts = Reflect.get(o, "scoutSystems");
            List<StarSystem> astro = Reflect.get(o, "astronomerSystems");
            if (scouts != null && scouts.contains(sys)) {
                out.add(GameText.t("MAIN_SCOUT_SUBTITLE_1"));
            } else if (astro != null && astro.contains(sys)) {
                out.add(GameText.t("MAIN_SCOUT_SUBTITLE_2"));
            } else {
                out.add(GameText.t("MAIN_SCOUT_SUBTITLE_3"));
            }
            out.addAll(planetInfo(sys, pl.sv.knownName(sys.id), true));
            List<StarSystem> list = Reflect.get(o, "orderedSystems");
            if (list != null && list.size() > 1) {
                out.add(GameText.t("MAIN_ALLOCATE_BRIEF_NUMBER", String.valueOf(num(o, "systemIndex") + 1),
                        String.valueOf(list.size())));
            }
            return out;
        }

        @Override
        void choices(GraphBuilder b, MapOverlaySystemsScouted o) {
            List<StarSystem> list = Reflect.get(o, "orderedSystems");
            if (list != null && list.size() > 1) {
                // In screen order: Previous, "1 of 3", Next.
                button(b, "prev", () -> GameText.t("MAIN_SCOUT_PREV_SYSTEM"), sprite(o, "prevSystemButton"),
                        () -> key(o, KeyEvent.VK_P));
                button(b, "next", () -> GameText.t("MAIN_SCOUT_NEXT_SYSTEM"), sprite(o, "nextSystemButton"),
                        () -> key(o, KeyEvent.VK_N));
            }
            answer(b, "close", () -> GameText.t("MAIN_SCOUT_CLOSE"), sprite(o, "continueButton"), o::advanceMap);
            StarSystem sys = current(o);
            if (sys != null) {
                flagButtons(this, b, o, sys.id);
            }
        }

        @Override
        public Object initialFocusStop() {
            return "choices";
        }
    }

    // ---- ships constructed (MapOverlayShipsConstructed) ----

    static final class ShipsBuilt extends OverlayScreen<MapOverlayShipsConstructed> {
        ShipsBuilt() {
            super(MapOverlayShipsConstructed.class);
        }

        @Override
        public String key() {
            return "ships-constructed";
        }

        @Override
        boolean shown(MapOverlayShipsConstructed o) {
            List<ShipDesign> designs = Reflect.get(o, "designs");
            return designs != null && !designs.isEmpty();
        }

        @Override
        String pageKey(MapOverlayShipsConstructed o) {
            return GameMap.galaxy().currentTurn() + "|" + GameSession.instance().shipsConstructed().hashCode();
        }

        @Override
        List<String> lines(MapOverlayShipsConstructed o) {
            List<String> out = new ArrayList<String>();
            out.add(o.displayYearOrTurn()); // the year or turn the notice draws
            out.add(GameText.t("MAIN_FLEET_PRODUCTION_TITLE"));
            List<ShipDesign> designs = Reflect.get(o, "designs");
            Map<ShipDesign, Integer> built = GameSession.instance().shipsConstructed();
            if (designs != null) {
                for (ShipDesign d : designs) {
                    Integer n = built.get(d);
                    out.add(Loc.get("ui", "prompt.built", "design", d.name(), "count", n == null ? 0 : n));
                }
            }
            return out;
        }

        @Override
        void choices(GraphBuilder b, MapOverlayShipsConstructed o) {
            answer(b, "continue", () -> GameControls.clean(GameText.t("CLICK_CONTINUE")), anywhere(),
                    () -> main().advanceMap());
        }
    }

    // ---- new colonies to allocate (MapOverlayAllocateSystems) ----

    static final class Allocate extends OverlayScreen<MapOverlayAllocateSystems> {
        private final GalaxyMap map;

        Allocate(GalaxyMap map) {
            super(MapOverlayAllocateSystems.class);
            this.map = map;
        }

        @Override
        public String key() {
            return "allocate-systems";
        }

        @Override
        boolean shown(MapOverlayAllocateSystems o) {
            List<StarSystem> list = Reflect.get(o, "orderedSystems");
            return o.drawSprites() && list != null && !list.isEmpty() && current(o) != null;
        }

        private static StarSystem current(MapOverlayAllocateSystems o) {
            List<StarSystem> list = Reflect.get(o, "orderedSystems");
            int i = num(o, "systemIndex");
            return list == null || i < 0 || i >= list.size() ? null : list.get(i);
        }

        @Override
        public Object initialFocusStop() {
            return "page";
        }

        @Override
        String pageKey(MapOverlayAllocateSystems o) {
            StarSystem s = current(o);
            return (s == null ? -1 : s.id) + "|" + System.identityHashCode(Reflect.get(o, "orderedSystems"));
        }

        @Override
        List<String> lines(MapOverlayAllocateSystems o) {
            List<String> out = new ArrayList<String>();
            StarSystem sys = current(o);
            List<StarSystem> list = Reflect.get(o, "orderedSystems");
            out.add(o.displayYearOrTurn()); // the year or turn the notice draws
            out.add(GameText.t("MAIN_ALLOCATE_TITLE"));
            if (sys == null || list == null) {
                return out;
            }
            out.add(GameText.t("MAIN_ALLOCATE_NOTICE_NUMBER", String.valueOf(num(o, "systemIndex") + 1),
                    String.valueOf(list.size())));
            Map<StarSystem, List<String>> reasons = Reflect.get(o, "systemsToAllocate");
            if (reasons != null && reasons.get(sys) != null) {
                for (String r : reasons.get(sys)) {
                    out.add(GameControls.clean(r).replaceFirst("^•\\s*", ""));
                }
            }
            out.add(GameText.t("MAIN_ALLOCATE_CHANGE_SPENDING"));
            return out;
        }

        @Override
        public void build(GraphBuilder b) {
            super.build(b);
            MapOverlayAllocateSystems o = overlay();
            StarSystem sys = o == null ? null : current(o);
            if (sys != null && sys.colony() != null && sys.empire() == GameMap.player()) {
                Examine.colonyPanel(b, map, sys); // the side panel stays editable here
            }
        }

        @Override
        void choices(GraphBuilder b, MapOverlayAllocateSystems o) {
            List<StarSystem> list = Reflect.get(o, "orderedSystems");
            if (list != null && list.size() > 1) {
                button(b, "next", () -> GameText.t("MAIN_ALLOCATE_NEXT_SYSTEM"), sprite(o, "nextSystemButton"),
                        o::nextSystem);
                button(b, "prev", () -> GameText.t("MAIN_ALLOCATE_PREV_SYSTEM"), sprite(o, "prevSystemButton"),
                        o::previousSystem);
            }
            answer(b, "close", () -> GameText.t("MAIN_ALLOCATE_CLOSE"), sprite(o, "continueButton"), o::advanceMap);
        }
    }
}
