package rotpa.module.combat;

import java.awt.event.KeyEvent;

import javax.swing.SwingUtilities;

import rotp.ui.combat.ShipBattleUI;
import rotpa.core.buffers.EventLog;
import rotpa.core.input.InputAction;
import rotpa.core.input.InputRegistry;
import rotpa.core.input.KeyChord;
import rotpa.core.map.Heading;
import rotpa.core.nav.GraphNavigator;
import rotpa.core.nav.ScreenManager;

/**
 * Space combat: the combat prompt, the tactical battle and its results
 * (docs/plan.md section 5). Wires the screens, the combat keys (keymap.md
 * "Tactical combat"; each live only on the battle screen) and the narrator.
 */
public final class Combat {
    private Combat() {
    }

    private static ShipBattleScreen battle;

    public static void install(ScreenManager screens, InputRegistry keys, EventLog events, GraphNavigator nav,
            rotpa.module.Buffers buffers) {
        CombatLog log = new CombatLog(events);
        Narrator narrator = new Narrator(log);
        battle = new ShipBattleScreen(nav, log, narrator);
        // The Combat buffer: this battle's play-by-play, right after the
        // control's own buffer; empty (so skipped) when no battle is on.
        buffers.add(1, "combat", log::lines).followLatest = true;
        screens.register(new CombatPromptScreen());
        screens.register(battle);
        registerKeys(keys, battle);
    }

    /** Per frame, on the EDT, after the screens. */
    public static void tick() {
        if (battle != null) {
            battle.tick();
        }
    }

    /**
     * After the battle screen painted (the host's paint hook). The AI's stack
     * turns run inside one EDT call, painting as they go: this is where each
     * is seen ending. Off the EDT (the game's auto-play thread) nothing is read.
     */
    public static void paint(Object component) {
        if (battle == null || !(component instanceof ShipBattleUI) || !SwingUtilities.isEventDispatchThread()) {
            return;
        }
        ShipBattleUI ui = (ShipBattleUI) component;
        battle.paintedBattle(ui);
    }

    /**
     * A SYNC-hooked game call (Dispatcher.gameCall): a stack's turn ending
     * (EDT only), or the game drawing an attack's result over a stack (any
     * thread: the game's auto-play fires on its own).
     */
    public static void gameCall(String method, Object self, Object[] args) {
        if (battle != null && method.endsWith("CombatStack.drawAttackResult") && args != null && args.length == 6
                && self instanceof rotp.model.combat.CombatStack && args[4] instanceof Float) {
            battle.attackResult((rotp.model.combat.CombatStack) self, (Float) args[4], (String) args[5]);
            return;
        }
        if (battle == null || !SwingUtilities.isEventDispatchThread() || args == null || args.length < 1
                || !method.endsWith("ShipCombatManager.turnDone")) {
            return;
        }
        if (args[0] instanceof rotp.model.combat.CombatStack) {
            battle.turnDone((rotp.model.combat.CombatStack) args[0]);
        }
    }

    private static void registerKeys(InputRegistry keys, final ShipBattleScreen s) {
        heading(keys, s, Heading.NORTH, KeyEvent.VK_UP, "key.up");
        heading(keys, s, Heading.SOUTH, KeyEvent.VK_DOWN, "key.down");
        heading(keys, s, Heading.WEST, KeyEvent.VK_LEFT, "key.left");
        heading(keys, s, Heading.EAST, KeyEvent.VK_RIGHT, "key.right");
        keys.register(InputAction.of("combat.active", "help.combat.active")
                .bind(KeyChord.of(KeyEvent.VK_SLASH, "key.slash"))
                .when(s::live).handle(d -> s.speakActive()));
        keys.register(InputAction.of("combat.active.jump", "help.combat.active_jump")
                .bind(KeyChord.of(KeyEvent.VK_SLASH, "key.slash").ctrl())
                .when(s::live).handle(d -> s.jumpActive()));
        keys.register(InputAction.of("combat.position", "help.combat.position")
                .bind(KeyChord.of(KeyEvent.VK_C, "key.c").shift())
                .when(s::gridFocused).handle(d -> s.speakPosition()));
        keys.register(InputAction.of("combat.preview", "help.combat.preview")
                .bind(KeyChord.of(KeyEvent.VK_SPACE, "key.space"))
                .when(s::gridFocused).handle(d -> s.preview()));
        keys.register(InputAction.of("combat.scan.category.prev", "help.combat.scan_category_prev")
                .bind(KeyChord.of(KeyEvent.VK_PAGE_UP, "key.page_up").ctrl())
                .when(s::live).handle(d -> s.scan(CombatScanner.CATEGORY, -1)));
        keys.register(InputAction.of("combat.scan.category.next", "help.combat.scan_category_next")
                .bind(KeyChord.of(KeyEvent.VK_PAGE_DOWN, "key.page_down").ctrl())
                .when(s::live).handle(d -> s.scan(CombatScanner.CATEGORY, 1)));
        keys.register(InputAction.of("combat.scan.item.prev", "help.combat.scan_item_prev")
                .bind(KeyChord.of(KeyEvent.VK_PAGE_UP, "key.page_up").alt())
                .when(s::live).handle(d -> s.scan(CombatScanner.ITEM, -1)));
        keys.register(InputAction.of("combat.scan.item.next", "help.combat.scan_item_next")
                .bind(KeyChord.of(KeyEvent.VK_PAGE_DOWN, "key.page_down").alt())
                .when(s::live).handle(d -> s.scan(CombatScanner.ITEM, 1)));
        keys.register(InputAction.of("combat.scan.jump", "help.combat.scan_jump")
                .bind(KeyChord.of(KeyEvent.VK_HOME, "key.home").alt())
                .when(s::live).handle(d -> s.scanJump()));
    }

    private static void heading(InputRegistry keys, final ShipBattleScreen s, final Heading h, int code,
            String name) {
        keys.register(InputAction.of("combat.next." + h.name().toLowerCase(), "help.combat.next_occupied")
                .bind(KeyChord.of(code, name).shift())
                .when(s::gridFocused).handle(d -> s.nextOccupied(h)));
    }
}
