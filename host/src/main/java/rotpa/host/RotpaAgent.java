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
        for (String[] h : PAINT) {
            builder = hook(builder, h[0], ElementMatchers.named(h[1])
                    .and(ElementMatchers.takesArgument(0, java.awt.Graphics.class)), Advices.Paint.class);
        }
        builder.installOn(inst);
        ModLog.info("hooks installed: RotPUI.init (ready), " + ENTER.length + " entry, " + EXIT.length
                + " exit, " + PAINT.length + " paint");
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
