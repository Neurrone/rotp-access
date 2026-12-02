package rotpa.host;

import java.lang.instrument.Instrumentation;

import net.bytebuddy.agent.builder.AgentBuilder;
import net.bytebuddy.asm.Advice;
import net.bytebuddy.asm.AsmVisitorWrapper;
import net.bytebuddy.description.method.MethodDescription;
import net.bytebuddy.matcher.ElementMatcher;
import net.bytebuddy.matcher.ElementMatchers;
import rotpa.contracts.ModLog;

/**
 * The -javaagent entry point. Installs the hooks before any game class loads,
 * then boots the host. Each hook only queues ({@link Advices}); the module does
 * the work on the EDT.
 */
public final class RotpaAgent {
    private RotpaAgent() {
    }

    public static void premain(String args, Instrumentation inst) {
        start(inst);
    }

    public static void agentmain(String args, Instrumentation inst) {
        start(inst);
    }

    private static void start(Instrumentation inst) {
        LogFile file = LogFile.open(); // first, so the start-up lines are on record too
        if (file != null) {
            ModLog.setSink(file::write);
        }
        keepAccessBridgeOut();
        markHome();
        ModLog.info("agent starting on java " + System.getProperty("java.version")
                + " (" + System.getProperty("java.vm.name") + ")");
        try {
            installHooks(inst);
        } catch (Throwable t) {
            ModLog.error("failed to install hooks; the mod will be inert", t);
            return;
        }
        try {
            new Host().boot();
        } catch (Throwable t) {
            ModLog.error("host boot failed", t);
        }
    }

    /**
     * The Java Access Bridge stays out of the game's process: the mod speaks
     * everything itself, and with the bridge loaded the screen reader also
     * announces the game's own focus changes ("panel", every time the game
     * takes focus back on a repaint). Set before the game starts AWT, which
     * reads the property once. -Drotpa.accessBridge=on keeps the bridge.
     */
    private static void keepAccessBridgeOut() {
        if ("on".equalsIgnoreCase(System.getProperty("rotpa.accessBridge"))) {
            ModLog.info("Java Access Bridge left on (-Drotpa.accessBridge=on)");
            return;
        }
        System.setProperty("javax.accessibility.assistive_technologies", "");
        ModLog.info("Java Access Bridge kept out of the game (-Drotpa.accessBridge=on keeps it)");
    }

    // The agent jar's folder (a player's <game>\mods\rotp-access) as rotpa.home,
    // where the module finds its sounds folder; a value already set is kept.
    private static void markHome() {
        if (System.getProperty("rotpa.home") != null) {
            return;
        }
        try {
            java.io.File jar = new java.io.File(
                    RotpaAgent.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            System.setProperty("rotpa.home", jar.getParentFile().getAbsolutePath());
        } catch (Exception e) {
            ModLog.error("cannot find the agent jar's folder; the mod's sounds will not be found", e);
        }
    }

    /** Hooked methods whose entry is queued as a game event (all overloads). */
    private static final String[][] ENTER = {
            {"rotp.model.game.GameSession", "loadSession"},
            {"rotp.ui.RotPUI", "processNotification"},
    };

    /** Hooked methods whose normal exit is queued as a game event (all overloads). */
    private static final String[][] EXIT = {
            {"rotp.model.game.GameSession", "writeSessionAtomically"},
            {"rotp.model.game.GameSession", "loadSession"},
            // Every hot-seat and play-by-email load (also the restore of the last safe checkpoint).
            {"rotp.model.game.GameSession", "restoreHotSeatEnvelope"},
            {"rotp.model.game.GameSession", "addAlert"},
            {"rotp.model.game.GameSession", "addAlertForEmpire"},
            {"rotp.model.game.GameSession", "dismissAlert"},
    };

    /**
     * Methods whose entry the module sees synchronously (Dispatcher.gameCall).
     * A combat stack's turn ends here; the AI's stack turns run one after
     * another inside one EDT call, and the narrator says each as it ends.
     */
    private static final String[][] SYNC = {
            {"rotp.model.combat.ShipCombatManager", "turnDone"},
            // The word the game draws over a stack an attack did not damage ("Miss",
            // "Deflected", "Immune"): the narrator says it as the game shows it.
            {"rotp.model.combat.CombatStack", "drawAttackResult"},
            // Every string the game draws through its text helper (its shadowed and
            // bordered strings call it too): the module records where (DrawnText).
            {"rotp.util.Base", "drawString"},
    };

    /**
     * Methods whose result the module sees as they return (Dispatcher.gameResult):
     * the lists the game builds for its main settings page and its in-game
     * rules page, where the module adds the ROTP Access settings button.
     */
    private static final String[][] SYNC_EXIT = {
            {"rotp.ui.options.MainOptions", "vanillaSettingsUI"},
            {"rotp.ui.options.RulesOptions", "rulesOptionsMap"},
    };

    /** Paint methods (taking a Graphics first) the module draws over. */
    private static final String[][] PAINT = {
            {"rotp.ui.RotPUI", "paint"},
            {"rotp.ui.main.GalaxyMapPanel", "paintComponent"},
            // Tactical combat: the AI's stack turns run on the EDT, painting as
            // they go; the combat narrator reads each stack turn's changes here.
            {"rotp.ui.combat.ShipBattleUI", "paintComponent"},
    };

    private static void installHooks(Instrumentation inst) {
        AgentBuilder builder = new AgentBuilder.Default()
                .disableClassFormatChanges()
                .with(AgentBuilder.RedefinitionStrategy.RETRANSFORMATION)
                .with(new AgentBuilder.Listener.Adapter() {
                    @Override
                    public void onError(String typeName, ClassLoader classLoader, net.bytebuddy.utility.JavaModule module,
                            boolean loaded, Throwable throwable) {
                        ModLog.error("hook install failed on " + typeName, throwable);
                    }
                });
        builder = hook(builder, "rotp.ui.RotPUI", ElementMatchers.named("init").and(ElementMatchers.takesArguments(0)),
                Advices.Ready.class);
        for (String[] h : ENTER) {
            builder = hook(builder, h[0], ElementMatchers.named(h[1]), Advices.Enter.class);
        }
        for (String[] h : EXIT) {
            builder = hook(builder, h[0], ElementMatchers.named(h[1]), Advices.Exit.class);
        }
        for (String[] h : SYNC) {
            builder = hook(builder, h[0], ElementMatchers.named(h[1]), Advices.Sync.class);
        }
        for (String[] h : SYNC_EXIT) {
            builder = hook(builder, h[0], ElementMatchers.named(h[1]), Advices.SyncExit.class);
        }
        for (String[] h : PAINT) {
            builder = hook(builder, h[0], ElementMatchers.named(h[1])
                    .and(ElementMatchers.takesArgument(0, java.awt.Graphics.class)), Advices.Paint.class);
        }
        builder.installOn(inst);
        ModLog.info("hooks installed: RotPUI.init (ready), " + ENTER.length + " entry, " + EXIT.length
                + " exit, " + SYNC.length + " sync, " + SYNC_EXIT.length + " sync exit, " + PAINT.length + " paint");
    }

    private static AgentBuilder hook(AgentBuilder builder, String type,
            ElementMatcher<? super MethodDescription> method, Class<?> advice) {
        final AsmVisitorWrapper visitor = Advice.to(advice).on(ElementMatchers.isMethod().and(method)
                .and(ElementMatchers.not(ElementMatchers.isAbstract())));
        return builder.type(ElementMatchers.named(type))
                // Not terminal: several hooks share a class, and every matching one applies.
                .transform((b, typeDescription, classLoader, module, protectionDomain) -> b.visit(visitor));
    }
}
