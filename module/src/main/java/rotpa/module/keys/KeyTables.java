package rotpa.module.keys;

import static java.awt.event.KeyEvent.*;
import static rotpa.core.input.GameKeys.ALT;
import static rotpa.core.input.GameKeys.BARE;
import static rotpa.core.input.GameKeys.CTRL;
import static rotpa.core.input.GameKeys.SHIFT;

import rotpa.contracts.ModLog;
import rotpa.core.input.GameKeys;
import rotpa.core.input.InputAction;
import rotpa.core.input.KeyContexts;

/**
 * What a rebinding is checked against (docs/keymap.md "Rules"): where each
 * mod key is live ({@link #contexts}, {@link #contextOf}) and the game's own
 * hotkeys on each screen ({@link #game}), transcribed from
 * docs/chord-conflicts.md, which is the source of truth: a correction there
 * is a correction here.
 *
 * <p>Situations are where the player can be: a front-end screen, the main
 * map's cursor, its side panel, a map prompt, the Systems and Fleets screens'
 * map and panels, the History replay, the combat grid and the rest of the
 * combat screen, and every other in-game screen.</p>
 */
public final class KeyTables {
    private KeyTables() {
    }

    public static final String FRONT = "front";
    public static final String MAP_CURSOR = "map_cursor";
    public static final String MAP_PANEL = "map_panel";
    public static final String MAP_PROMPT = "map_prompt";
    public static final String EMPIRE_MAP = "empire_map";
    public static final String EMPIRE_PANEL = "empire_panel";
    public static final String HISTORY = "history";
    public static final String COMBAT_GRID = "combat_grid";
    public static final String COMBAT = "combat";
    public static final String OTHER = "other";

    private static final String[] ALL = {
            FRONT, MAP_CURSOR, MAP_PANEL, MAP_PROMPT, EMPIRE_MAP, EMPIRE_PANEL, HISTORY, COMBAT_GRID, COMBAT, OTHER,
    };

    // Each context is also a group of the settings page's key list ("keys.context.<id>").
    public static final String EVERYWHERE = "everywhere";
    public static final String LISTS = "lists";
    public static final String SLIDERS = "sliders";
    public static final String IN_GAME = "in_game";
    public static final String MAP = "map";
    public static final String MAP_EXAMINE = "map_examine";
    public static final String MAP_TARGET = "map_target";
    public static final String EMPIRE = "empire";
    public static final String FLEETS_MAP = "fleets_map";
    public static final String HISTORY_MAP = "history_map";
    public static final String BATTLE = "battle";
    public static final String BATTLE_GRID = "battle_grid";

    /** The contexts in the order the settings page lists them. */
    public static final String[] CONTEXT_ORDER = {
            EVERYWHERE, LISTS, SLIDERS, IN_GAME, MAP, MAP_EXAMINE, MAP_TARGET, EMPIRE, FLEETS_MAP, HISTORY_MAP,
            BATTLE, BATTLE_GRID,
    };

    public static KeyContexts contexts() {
        return new KeyContexts()
                .define(EVERYWHERE, ALL)
                .define(LISTS, ALL)
                // A slider is never focused on a map cursor or the combat grid.
                .define(SLIDERS, FRONT, MAP_PANEL, MAP_PROMPT, EMPIRE_PANEL, COMBAT, OTHER)
                .define(IN_GAME, MAP_CURSOR, MAP_PANEL, MAP_PROMPT, EMPIRE_MAP, EMPIRE_PANEL, HISTORY, COMBAT_GRID,
                        COMBAT, OTHER)
                // The galaxy map's cursor, also on the Systems and Fleets screens' maps.
                .define(MAP, MAP_CURSOR, EMPIRE_MAP)
                .define(MAP_EXAMINE, MAP_PANEL)
                .define(MAP_TARGET, MAP_CURSOR)
                .define(EMPIRE, EMPIRE_PANEL)
                // The Fleets screen's map (the Systems screen's shares the situation: checked as live there too).
                .define(FLEETS_MAP, EMPIRE_MAP)
                .define(HISTORY_MAP, HISTORY)
                .define(BATTLE, COMBAT_GRID, COMBAT)
                .define(BATTLE_GRID, COMBAT_GRID);
    }

    /** The context of a mod key, by its id. An id no rule covers is logged and checked as live everywhere. */
    public static String contextOf(InputAction a) {
        String id = a.id;
        if (id.equals("mod.toggle") || id.equals("help") || id.startsWith("buffer.")) {
            return EVERYWHERE;
        }
        if (id.startsWith("nav.") || id.startsWith("click.")) {
            return LISTS;
        }
        if (id.startsWith("adjust.")) {
            return SLIDERS;
        }
        if (id.startsWith("glance.") || id.equals("tech.info")) {
            return IN_GAME;
        }
        if (id.equals("map.examine.leave")) {
            return MAP_EXAMINE;
        }
        if (id.equals("map.target.preview")) {
            return MAP_TARGET;
        }
        if (id.startsWith("map.")) {
            return MAP;
        }
        if (id.startsWith("empire.")) {
            return EMPIRE;
        }
        if (id.startsWith("fleets.")) {
            return FLEETS_MAP;
        }
        if (id.startsWith("history.")) {
            return HISTORY_MAP;
        }
        if (id.equals("combat.position") || id.equals("combat.preview") || id.startsWith("combat.next.")) {
            return BATTLE_GRID;
        }
        if (id.startsWith("combat.")) {
            return BATTLE;
        }
        if (WARNED.add(id)) {
            ModLog.error("key " + id + " has no context in KeyTables; checked as live everywhere", null);
        }
        return EVERYWHERE;
    }

    private static final java.util.Set<String> WARNED = java.util.Collections.newSetFromMap(
            new java.util.concurrent.ConcurrentHashMap<String, Boolean>());

    private static final int SA = SHIFT | ALT;
    private static final int CA = CTRL | ALT;

    /** The game's hotkeys, per screen (docs/chord-conflicts.md and keymap.md "Game hotkeys"). */
    public static GameKeys game() {
        GameKeys g = new GameKeys();
        // Almost every screen: Alt+L reloads the labels (debug), Ctrl+Alt+E / F reload English / French.
        for (String s : ALL) {
            g.screen("keys.screen.any", s).mods(VK_L, ALT).mods(VK_E, CA).mods(VK_F, CA);
        }

        // The main map: MapOverlayNone, then the side panel (EmpireSystemPanel,
        // FleetPanel, RallyPointPanel, TransportDeploymentPanel).
        g.screen("keys.screen.map", MAP_CURSOR, MAP_PANEL)
                .mods(VK_F1, BARE, SHIFT, CTRL)
                .any(VK_F2, VK_F3, VK_F5, VK_F6, VK_F7, VK_F8, VK_F9, VK_F10, VK_F11, VK_F12)
                .bare(VK_UP, VK_DOWN, VK_LEFT, VK_RIGHT, VK_EQUALS, VK_PLUS, VK_ESCAPE, VK_ENTER)
                .mods(VK_MINUS, BARE, ALT)
                .any(VK_ADD, VK_SUBTRACT, VK_DIVIDE, VK_MULTIPLY, VK_NUMPAD7, VK_NUMPAD8, VK_NUMPAD9, VK_U, VK_I)
                // Colony spending sliders 1-5: bare, Shift decrease, Ctrl lock, Alt smart max;
                // the transport panel's Shift+1.
                .any(VK_1, VK_2, VK_3, VK_4, VK_5)
                // Flag loops 7 and 8: Shift reversed, Ctrl same colour; Alt ignored.
                .mods(VK_7, BARE, SHIFT, CTRL).mods(VK_8, BARE, SHIFT, CTRL)
                // Fleet ship-count presets, modifiers ignored.
                .bare(VK_6, VK_9, VK_0)
                .bare(VK_G, VK_D, VK_C, VK_O, VK_Y, VK_N, VK_Q, VK_H)
                .mods(VK_L, BARE, ALT)
                .mods(VK_S, BARE, SHIFT)
                .any(VK_F)
                .mods(VK_E, BARE, ALT, CTRL).mods(VK_R, BARE, ALT, CTRL)
                .mods(VK_T, BARE, CTRL)
                .mods(VK_A, CTRL)
                .mods(VK_W, BARE, ALT)
                .mods(VK_B, BARE, SHIFT)
                .mods(VK_HOME, BARE, ALT)
                .mods(VK_PAGE_UP, BARE, SHIFT).mods(VK_PAGE_DOWN, BARE, SHIFT).mods(VK_SPACE, BARE, SHIFT)
                .any(VK_TAB)
                .mods(VK_SLASH, SHIFT) // '?': help
                .mods(VK_NUMBER_SIGN, BARE, ALT).mods(VK_DEAD_TILDE, BARE, ALT);

        // The map prompts (IMapOverlay and its overlays); most take every key.
        g.screen("keys.screen.prompts", MAP_PROMPT)
                .mods(VK_F1, BARE, SHIFT, CTRL)
                .mods(VK_HOME, BARE, ALT)
                .bare(VK_Y, VK_N, VK_ESCAPE, VK_ENTER, VK_P, VK_C, VK_M, VK_T, VK_W, VK_H, VK_I, VK_L)
                .mods(VK_F, BARE, SHIFT)
                .mods(VK_E, BARE, SHIFT, CTRL).mods(VK_A, BARE, SHIFT, CTRL).mods(VK_S, BARE, SHIFT, CTRL)
                .bare(VK_R)
                .mods(VK_TAB, BARE, SHIFT)
                .bare(VK_1, VK_2, VK_3, VK_4, VK_5, VK_6);

        // Systems and Fleets screens.
        g.screen("keys.screen.systems", EMPIRE_MAP, EMPIRE_PANEL)
                .mods(VK_HOME, BARE, ALT)
                .mods(VK_TAB, BARE, SHIFT)
                .mods(VK_F, BARE, SHIFT)
                .bare(VK_Y, VK_ESCAPE, VK_UP, VK_DOWN, VK_LEFT, VK_RIGHT)
                .mods(VK_EQUALS, SHIFT)
                .mods(VK_MINUS, BARE, ALT)
                .mods(VK_F1, BARE, SHIFT)
                .mods(VK_SLASH, SHIFT);
        g.screen("keys.screen.fleets", EMPIRE_MAP, EMPIRE_PANEL)
                .mods(VK_F1, BARE, SHIFT)
                .mods(VK_SLASH, SHIFT)
                .bare(VK_ESCAPE, VK_UP, VK_DOWN, VK_LEFT, VK_RIGHT)
                .mods(VK_EQUALS, SHIFT)
                .mods(VK_MINUS, BARE, ALT);

        // History: digits set the replay pace (Shift: times ten).
        g.screen("keys.screen.history", HISTORY)
                .mods(VK_1, BARE, SHIFT).mods(VK_2, BARE, SHIFT).mods(VK_3, BARE, SHIFT).mods(VK_4, BARE, SHIFT)
                .mods(VK_5, BARE, SHIFT).mods(VK_6, BARE, SHIFT).mods(VK_7, BARE, SHIFT).mods(VK_8, BARE, SHIFT)
                .mods(VK_9, BARE, SHIFT).mods(VK_0, BARE, SHIFT)
                .bare(VK_UP, VK_DOWN, VK_LEFT, VK_RIGHT, VK_B, VK_F, VK_P, VK_R, VK_E, VK_F1, VK_ESCAPE)
                .mods(VK_EQUALS, SHIFT)
                .mods(VK_MINUS, BARE, ALT);

        // Tactical combat (ShipBattleUI).
        g.screen("keys.screen.combat", COMBAT_GRID, COMBAT)
                .bare(VK_1, VK_2, VK_3, VK_4, VK_5, VK_6, VK_7, VK_8)
                .bare(VK_UP, VK_DOWN, VK_LEFT, VK_RIGHT, VK_C, VK_N, VK_R, VK_E, VK_ESCAPE)
                .mods(VK_A, BARE, SHIFT, CTRL)
                .mods(VK_F9, ALT).mods(VK_F10, ALT).mods(VK_F11, ALT);

        // The front end: main menu, game setup, load and save, the options pages.
        g.screen("keys.screen.main_menu", FRONT)
                .bare(VK_H, VK_F1, VK_C, VK_ESCAPE, VK_R, VK_T, VK_O, VK_M, VK_E, VK_X, VK_Z, VK_PAGE_UP,
                        VK_PAGE_DOWN, VK_HOME)
                .mods(VK_MINUS, CTRL).mods(VK_EQUALS, CTRL)
                .mods(VK_N, BARE, CTRL).mods(VK_L, BARE, CTRL).mods(VK_S, BARE, CTRL)
                .mods(VK_B, CTRL)
                .mods(VK_V, ALT);
        g.screen("keys.screen.setup", FRONT)
                .bare(VK_B, VK_F, VK_T, VK_N, VK_R, VK_G, VK_ENTER, VK_ESCAPE)
                .mods(VK_M, BARE, SHIFT, CTRL)
                .mods(VK_F, ALT).mods(VK_M, ALT).mods(VK_R, ALT);
        String[] loadSave = {FRONT, OTHER};
        g.screen("keys.screen.load_save", loadSave)
                .mods(VK_LEFT, CTRL).mods(VK_RIGHT, CTRL)
                .bare(VK_UP, VK_DOWN, VK_TAB, VK_C, VK_L, VK_ENTER, VK_ESCAPE);
        g.screen("keys.screen.options", loadSave)
                .mods(VK_C, CTRL).mods(VK_J, CTRL).mods(VK_L, CTRL).mods(VK_R, CTRL)
                .mods(VK_A, BARE, SHIFT)
                .bare(VK_ESCAPE)
                .mods(VK_F1, BARE, SHIFT);

        // The other in-game screens.
        g.screen("keys.screen.planets", OTHER)
                .bare(VK_UP, VK_DOWN, VK_LEFT, VK_RIGHT)
                .mods(VK_TAB, BARE, SHIFT)
                .mods(VK_F, BARE, SHIFT)
                .mods(VK_HOME, BARE, ALT)
                .mods(VK_B, BARE, SHIFT)
                .any(VK_1, VK_2, VK_3, VK_4, VK_5, VK_Z, VK_S, VK_D, VK_W, VK_E, VK_R, VK_G)
                .mods(VK_A, CTRL)
                .bare(VK_Q, VK_Y, VK_F12, VK_ESCAPE);
        g.screen("keys.screen.tech", OTHER)
                .any(VK_1, VK_2, VK_3, VK_4, VK_5, VK_6)
                .bare(VK_UP, VK_DOWN, VK_LEFT, VK_RIGHT, VK_EQUALS, VK_A, VK_F, VK_G, VK_H, VK_I, VK_ENTER, VK_S,
                        VK_PAGE_UP, VK_PAGE_DOWN, VK_F1, VK_ESCAPE);
        g.screen("keys.screen.design", OTHER)
                .bare(VK_UP, VK_DOWN, VK_S, VK_R, VK_D, VK_O, VK_ESCAPE)
                .mods(VK_C, BARE, CTRL)
                .mods(VK_A, ALT, SA).mods(VK_B, ALT, SA).mods(VK_E, ALT, SA).mods(VK_F, ALT, SA)
                .mods(VK_G, ALT, SA).mods(VK_H, ALT, SA).mods(VK_I, ALT, SA).mods(VK_M, ALT, SA)
                .mods(VK_P, ALT, SA)
                .mods(VK_SLASH, SHIFT)
                .mods(VK_HOME, BARE).mods(VK_END, BARE);
        g.screen("keys.screen.races", OTHER)
                .bare(VK_UP, VK_DOWN, VK_A, VK_M, VK_R, VK_D, VK_S, VK_H, VK_ESCAPE)
                .mods(VK_TAB, BARE, SHIFT);
        // Prompts and small screens: diplomacy replies, espionage, council,
        // discovery, ground battle, colony view, sabotage, race intro, rename.
        g.screen("keys.screen.small", OTHER)
                .bare(VK_1, VK_2, VK_3, VK_4, VK_5, VK_6, VK_T, VK_Y, VK_N, VK_S, VK_C, VK_Z, VK_B, VK_SPACE,
                        VK_ENTER, VK_ESCAPE, VK_F1);
        return g;
    }
}
