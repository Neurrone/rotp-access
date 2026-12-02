package rotpa.module;

import java.awt.Graphics;
import java.awt.event.KeyEvent;

import rotpa.contracts.Dispatcher;
import rotpa.contracts.GameEvent;
import rotpa.contracts.HostServices;
import rotpa.contracts.ModLog;
import rotpa.contracts.ModModule;
import rotpa.core.buffers.EventLog;
import rotpa.core.input.InputRegistry;
import rotpa.core.loc.Loc;
import rotpa.core.nav.GraphDefaults;
import rotpa.core.nav.GraphNavigator;
import rotpa.core.nav.NavAction;
import rotpa.core.nav.ScreenManager;
import rotpa.module.screens.HelpScreen;
import rotpa.module.settings.ModSettings;

/**
 * The reloadable module, where day-to-day feature work goes. Wires the graph
 * navigator, the screen stack, the key table and the buffers over the game,
 * and drains the game events the host's hooks queue. The class name is a
 * fixed contract with the host's ModuleLoader. Everything here runs on the EDT.
 */
public class RotpaModule implements ModModule {
    private HostServices host;
    private GraphNavigator nav;
    private ScreenManager screens;
    private RotpaInput input;
    private HelpScreen help;
    private Buffers buffers;
    private EventLog events;
    private ModState state;
    private rotpa.module.map.GalaxyMap map;
    private boolean paintFailed;
    private boolean greeted;

    @Override
    public void load(HostServices h) {
        this.host = h;
        // Core reloads with the module: a copy resolved from a permanent
        // loader would shadow every rebuilt one, and reloads would change nothing.
        if (GraphNavigator.class.getClassLoader() != RotpaModule.class.getClassLoader()) {
            throw new IllegalStateException("rotpa.core resolved from " + GraphNavigator.class.getClassLoader()
                    + ", not the module loader; core must ship in the module jar only");
        }
        GraphDefaults.install();
        Locales.load(); // before anything speaks
        ModSettings settings = ModSettings.load();
        nav = new GraphNavigator(h.speech());
        nav.onTabWrap(rotpa.module.game.Cues::tabWrapped);
        rotpa.module.game.CycleChoice.install(nav);
        screens = new ScreenManager(nav, h.speech());
        Speech.install(h.speech());
        screens.register(new rotpa.module.screens.MainMenuScreen(nav));
        rotpa.module.screens.FrontEndScreens.register(screens, nav);
        screens.register(new rotpa.module.screens.GalaxySetupScreen(nav));
        screens.register(new rotpa.module.screens.OptionsScreen(nav));
        screens.register(new rotpa.module.screens.DialogScreen(nav));
        screens.register(new rotpa.module.screens.DropdownScreen(nav));
        screens.register(new rotpa.module.screens.HelpOverlayScreen());
        help = new HelpScreen(h, nav);
        screens.register(help);
        events = new EventLog(h.speech(), settings.announcements);
        Narrate.install(events);
        rotpa.module.tech.TechScreens.register(screens);
        rotpa.module.design.DesignScreens.register(screens, nav);
        // A hot-seat hand-off stops speech: nothing more of the seat before is heard (plan 3.5).
        state = new ModState(events, () -> host.speech().stop());
        screens.register(new rotpa.module.multiplayer.HotSeatScreen(nav));
        rotpa.module.diplo.DiploScreens.register(screens, events);
        buffers = new Buffers(nav, events, h.speech());
        map = new rotpa.module.map.GalaxyMap(state::map, h.speech(), events, nav);
        screens.register(map.screen());
        screens.register(map.picker());
        screens.register(map.eventList());
        rotpa.module.map.PromptScreens.register(screens, map);
        rotpa.module.empire.EmpireScreens.register(screens, nav, map);
        InputRegistry keys = RotpaKeys.build(help, buffers, nav, h.speech());
        rotpa.module.map.MapKeys.register(keys, map);
        rotpa.module.empire.EmpireScreens.registerKeys(keys);
        rotpa.module.find.FindKeys.register(keys, map);
        rotpa.module.tech.TechScreens.registerKeys(keys, nav);
        help.setKeys(keys);
        rotpa.module.combat.Combat.install(screens, keys, events, nav, buffers);
        rotpa.module.extras.Extras.install(screens, keys, nav, h.speech());
        // The player's rebindings, over the complete table.
        rotpa.module.keys.KeyBindings.install(keys, settings.settings);
        input = new RotpaInput(screens, nav, help, keys, h.speech(), state);
        if (h.speech().isMuted()) {
            muteGameSound();
        }
        ModLog.info("module generation " + h.generation() + " loaded, version " + ModVersion.current());
        if (h.generation() > 1) {
            h.speech().speak(Loc.get("ui", "module_reloaded", "generation", h.generation()), true);
        } else {
            // Said once the first screen has been read (its title interrupts
            // speech), and kept in the log buffer.
            gameWarning = GameCheck.warning();
        }
    }

    // The game-release warning, until the first screen is up (GameCheck).
    private String gameWarning;

    @Override
    public void tick() {
        if (rotp.ui.RotPUI.instance() == null) {
            return;
        }
        if (gameWarning != null && screens.current() != null) {
            events.say(rotpa.module.settings.Events.NOTICE, gameWarning, false);
            gameWarning = null;
        }
        Locales.tick(); // follow the game's live language option
        if (!greeted) {
            greeted = true;
            host.speech().speak(Loc.get("ui", "greeting", "version", ModVersion.current()), false);
        }
        state.tick();
        rotpa.module.settings.page.ModPages.tick();
        drainGameEvents();
        state.flushSaves(); // after the drain: a load in it is applied first
        if (!state.enabled()) {
            return;
        }
        rotpa.module.game.TextEdit.tick();
        if (!covered()) {
            try {
                map.turnTick(); // before the screens: see GalaxyMap.turnTick
            } catch (Throwable t) {
                ModLog.error("turn watch tick failed", t);
            }
        }
        screens.tick();
        rotpa.module.screens.DropdownScreen.tick();
        if (covered()) {
            // The hot-seat cover is up: only its panel is read; nothing of the
            // game beneath it (the map, a battle's narration, the advisor).
            help.tick();
            buffers.tick();
            return;
        }
        rotpa.module.combat.Combat.tick();
        rotpa.module.extras.Extras.tick();
        help.tick();
        buffers.tick();
        tickMap();
        tickHover();
    }

    private rotpa.core.graph.ControlId hoverFocus;

    // Focus landing on a control with no hover of its own: the mouse rests
    // where the game draws it (its hotspot), as a player's mouse would, so
    // the game shows its hover highlight and tooltip, and the on-demand
    // advisor its help (owner, 2026-11-30: universal). A control with no
    // drawn place (a line of the mod's, a hotkey offered as a button): the
    // last hover goes.
    private void tickHover() {
        rotpa.core.graph.GraphNode n = nav.focusedNode();
        rotpa.core.graph.ControlId id = n == null ? null : n.id;
        long hovers = rotpa.module.game.Mouse.hovers();
        boolean hoveredItself = hovers != hoversSeen; // its onFocus hovered (a sprite, a pane's title)
        hoversSeen = hovers;
        if (id == null || id.equals(hoverFocus)) {
            hoverFocus = id;
            return;
        }
        hoverFocus = id;
        if (hoveredItself) {
            return;
        }
        if (rotpa.module.game.Hotspot.isPassive(n.vtable.hotspot)) {
            return; // the map cursor's cell: no hover (only Enter changes the side panel)
        }
        // An onFocus that only scrolls (a tech card revealed) still gets the hover.
        if (rotpa.module.game.Mouse.hoverAt(n.vtable.hotspot)) {
            hoversSeen = rotpa.module.game.Mouse.hovers();
        } else if (n.vtable.onFocus == null) {
            rotpa.module.game.Mouse.leave();
        }
    }

    // Mouse.hovers() at the end of the last tick.
    private long hoversSeen;

    private void tickMap() {
        try {
            map.tick();
        } catch (Throwable t) {
            ModLog.error("galaxy map tick failed", t);
        }
    }

    // A muted launch (dev and test runs) is silent all through: the game's
    // music and sound effects go too. SoundManager's own runtime switch, not
    // the player's saved sound options. The music is stopped first: once
    // sound is disabled, stopAmbience does nothing.
    // Dev verb /mute (body "off" or "on"): a muted launch made audible for the
    // owner to test in, without a restart; "on" mutes it again.
    private String mute(String arg) {
        boolean on = !"off".equalsIgnoreCase(arg == null ? "" : arg.trim());
        host.speech().setMuted(on);
        rotp.util.sound.SoundManager sound = rotp.util.sound.SoundManager.current();
        if (on) {
            muteGameSound();
        } else {
            // Effects play at once; the music starts with the next screen's own ambience.
            rotpa.module.game.Reflect.set(sound, "soundsDisabled", false);
            ModLog.info("speech and game sound unmuted (dev /mute off)");
            host.speech().speak(Loc.get("ui", "mod.on"), true);
        }
        return on ? "muted: speech and game sound" : "unmuted: speech and game sound";
    }

    private static void muteGameSound() {
        rotp.util.sound.SoundManager sound = rotp.util.sound.SoundManager.current();
        sound.stopAmbience();
        sound.disableSounds();
        ModLog.info("game sound muted with speech (ROTPA_NO_SPEECH)");
    }

    private void drainGameEvents() {
        GameEvent e;
        while ((e = Dispatcher.pollGameEvent()) != null) {
            try {
                gameEvent(e);
            } catch (Throwable t) {
                ModLog.error("handling game event " + e + " failed", t);
            }
        }
    }

    private void gameEvent(GameEvent e) {
        switch (e.method) {
            case "rotp.model.game.GameSession.writeSessionAtomically":
                if (e.exit) {
                    state.saved((java.io.File) e.arg(0));
                }
                return;
            case "rotp.model.game.GameSession.restoreHotSeatEnvelope":
                // Every hot-seat load (Load Game, Continue, restore the last safe checkpoint).
                if (e.exit) {
                    state.loaded((java.io.File) e.arg(0));
                }
                return;
            case "rotp.model.game.GameSession.loadSession":
                // The file overload (dir, name, startUp); the session overload
                // restarts a game in memory and has no file. A hot-seat save
                // loads through restoreHotSeatEnvelope, read there.
                if (e.exit && e.args.length == 3 && !rotp.model.game.GameSession.instance().isHotSeat()) {
                    String dir = (String) e.arg(0);
                    String name = (String) e.arg(1);
                    state.loaded(dir.isEmpty() ? new java.io.File(name) : new java.io.File(dir, name));
                }
                return;
            case "rotp.model.game.GameSession.addAlert":
            case "rotp.model.game.GameSession.addAlertForEmpire":
                // Under the hot-seat cover the alert is no seated player's
                // news (it reaches its owner in their reports).
                if (state.enabled() && !covered()) {
                    map.gameEvent(e);
                }
                return;
            default:
                ModLog.info("game event: " + e);
        }
    }

    @Override
    public boolean keyEvent(KeyEvent e) {
        if (DevDriver.injecting()) {
            return false; // the dev driver already ran this event through the mod
        }
        return input.keyEvent(e);
    }

    @Override
    public void paint(String where, Object component, Graphics g) {
        if (state != null && state.enabled() && !covered()) {
            try {
                map.paint(where, component, g);
            } catch (Throwable t) {
                if (!paintFailed) {
                    paintFailed = true; // once: paint runs every frame
                    ModLog.error("map paint failed", t);
                }
            }
            rotpa.module.combat.Combat.paint(component);
            rotpa.module.extras.Extras.paint(where, component, g);
        }
    }

    @Override
    public void gameResult(String method, Object[] args, Object result) {
        rotpa.module.settings.page.ModPages.gameResult(method, result);
    }

    @Override
    public void gameCall(String method, Object self, Object[] args) {
        if ("rotp.util.Base.drawString".equals(method)) {
            if (args != null && args.length == 4) {
                rotpa.module.game.DrawnText.drawn(args[0], args[1], args[2], args[3]);
            }
            return;
        }
        // Hot seat resolves battles under the cover: nothing of them is narrated there.
        if (state != null && state.enabled() && !covered()) {
            rotpa.module.combat.Combat.gameCall(method, self, args);
        }
    }

    // The hot-seat cover is up: the game beneath is no one's to hear (plan 3.5).
    private static boolean covered() {
        return rotpa.module.multiplayer.HotSeatScreen.covered();
    }

    @Override
    public void dispose() {
        // The host owns the dispatcher and the pump, and both reach the module
        // only through the Dispatcher. The one thing put into the game is the
        // settings pages (AllSubUI and the label table): taken out here.
        try {
            rotpa.module.settings.page.ModPages.uninstall();
        } catch (Throwable t) {
            ModLog.error("removing the settings pages failed", t);
        }
    }

    @Override
    public String devCommand(String command, String arg) {
        try {
            switch (command) {
                case "input":
                    return arg == null ? "body: a key verb" : DevDriver.input(arg, input);
                case "screenshot":
                    return DevDriver.screenshot(arg);
                case "gui":
                    return DevDriver.gameState() + "access screen: "
                            + (screens.current() == null ? "none" : screens.current().key()) + "\n" + nav.devDump();
                case "mapcoverage":
                    return rotpa.module.map.MapCoverage.report();
                case "coverage":
                    return Coverage.report(nav);
                case "buffers":
                    return buffers.devDump();
                case "mute":
                    return mute(arg);
                case "hoveraudit":
                    return DevDriver.hoverAudit(nav);
                case "drawn":
                    return String.valueOf(rotpa.module.game.DrawnText.find(arg));
                case "nav":
                    if (arg == null) {
                        return "body: a NavAction";
                    }
                    try {
                        NavAction action = NavAction.valueOf(arg.trim().toUpperCase());
                        return "nav " + action + " consumed=" + nav.onAction(action);
                    } catch (IllegalArgumentException e) {
                        return "unknown nav action: " + arg;
                    }
                default:
                    return null;
            }
        } catch (Exception e) {
            ModLog.error("dev command " + command + " failed", e);
            return "[error] " + e;
        }
    }
}
