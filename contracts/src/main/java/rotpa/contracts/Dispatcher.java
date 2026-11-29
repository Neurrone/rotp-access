package rotpa.contracts;

import java.awt.Graphics;
import java.awt.event.KeyEvent;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * The permanent fan-out point between instrumented game code and everything
 * else. Byte Buddy Advice inlined into game methods calls ONLY this class (it
 * lives in the app classloader, so the instrumented bytecode never references
 * the collectible module loader: no reference edge, no classloader leak).
 *
 * <p>{@link #frame()} runs on the Swing EDT from the host's timer, about every
 * 30 ms. Everything that touches game state runs there: hooks on other threads
 * only queue ({@link #gameEvent}), and jobs from the dev server go through
 * {@link #post}.</p>
 */
public final class Dispatcher {
    private Dispatcher() {
    }

    private static volatile ModModule module;
    private static volatile Runnable frameHook; // host-owned per-frame work
    private static volatile boolean gameReady;
    private static final ConcurrentLinkedQueue<Runnable> JOBS = new ConcurrentLinkedQueue<Runnable>();
    private static final Map<String, FrameWait> WAITS = new ConcurrentHashMap<String, FrameWait>();
    private static volatile long frames;
    private static int tickFailures;
    private static int keyFailures;
    private static int paintFailures;

    /** A per-frame-evaluated condition registered by the dev server's /wait. */
    public interface FrameWait {
        /** @return true when satisfied; the wait is then removed. */
        boolean poll();

        /** Called (on the EDT) when poll() returned true. */
        void satisfied();
    }

    /** The game's classloader: under every launch (dev and launch4j) the system loader. */
    public static ClassLoader gameLoader() {
        return ClassLoader.getSystemClassLoader();
    }

    private static volatile Runnable readyHook;

    /** Host-owned: run once, on the game's thread, when the game's UI exists. */
    public static void setReadyHook(Runnable hook) {
        readyHook = hook;
    }

    /** Called by the hook on the end of {@code RotPUI.init}: the game's UI exists. */
    public static void markGameReady() {
        if (gameReady) {
            return;
        }
        gameReady = true;
        Runnable hook = readyHook;
        if (hook != null) {
            try {
                hook.run();
            } catch (Throwable t) {
                ModLog.error("ready hook failed", t);
            }
        }
    }

    public static boolean gameReady() {
        return gameReady;
    }

    /** The pump: runs on the EDT from the host's timer. */
    public static void frame() {
        frames++;
        Runnable job;
        while ((job = JOBS.poll()) != null) {
            try {
                job.run();
            } catch (Throwable t) {
                ModLog.error("posted job failed", t);
            }
        }
        if (!WAITS.isEmpty()) {
            Iterator<Map.Entry<String, FrameWait>> it = WAITS.entrySet().iterator();
            while (it.hasNext()) {
                FrameWait w = it.next().getValue();
                boolean done;
                try {
                    done = w.poll();
                } catch (Throwable t) {
                    ModLog.error("frame wait failed; removing", t);
                    it.remove();
                    continue;
                }
                if (done) {
                    it.remove();
                    w.satisfied();
                }
            }
        }
        ModModule m = module;
        if (m != null) {
            try {
                m.tick();
                tickFailures = 0;
            } catch (Throwable t) {
                // A tick that throws would throw every frame; log the first few
                // then go quiet so the log stays readable.
                if (tickFailures++ < 3) {
                    ModLog.error("module tick failed (" + tickFailures + ")", t);
                } else if (tickFailures == 4) {
                    ModLog.error("module tick still failing; suppressing further reports until it succeeds", null);
                }
            }
        }
        Runnable hook = frameHook;
        if (hook != null) {
            try {
                hook.run();
            } catch (Throwable t) {
                ModLog.error("frame hook failed", t);
            }
        }
    }

    /**
     * Every key event, before any component sees it (the host's
     * KeyboardFocusManager dispatcher). True = the mod consumed it.
     */
    public static boolean keyEvent(KeyEvent e) {
        ModModule m = module;
        if (m == null) {
            return false;
        }
        try {
            boolean consumed = m.keyEvent(e);
            keyFailures = 0;
            return consumed;
        } catch (Throwable t) {
            if (keyFailures++ < 3) {
                ModLog.error("module key handler failed on " + e, t);
            }
            return false;
        }
    }

    /**
     * Called from advice at the end of a hooked paint method: the mod draws its
     * outlines over the game's picture. where names the hooked method.
     */
    public static void paint(String where, Object component, Graphics g) {
        ModModule m = module;
        if (m == null || g == null) {
            return;
        }
        try {
            m.paint(where, component, g);
            paintFailures = 0;
        } catch (Throwable t) {
            if (paintFailures++ < 3) {
                ModLog.error("module paint failed in " + where, t);
            }
        }
    }

    private static int callFailures;

    /**
     * Called from advice on entry to a SYNC-hooked method: the module sees the
     * call as it happens (a combat stack's turn ending inside one EDT call
     * that runs many). The module must return at once off the EDT.
     */
    public static void gameCall(String method, Object self, Object[] args) {
        ModModule m = module;
        if (m == null) {
            return;
        }
        try {
            m.gameCall(method, self, args);
            callFailures = 0;
        } catch (Throwable t) {
            if (callFailures++ < 3) {
                ModLog.error("module game call failed in " + method, t);
            }
        }
    }

    /**
     * A hooked game method has returned (the SYNC_EXIT hooks): the module sees
     * the result as it happens, on the game's own thread, and may add to a
     * list the method built (the mod's settings button in the game's options).
     */
    public static void gameResult(String method, Object[] args, Object result) {
        ModModule m = module;
        if (m == null) {
            return;
        }
        try {
            m.gameResult(method, args, result);
            callFailures = 0;
        } catch (Throwable t) {
            if (callFailures++ < 3) {
                ModLog.error("module game result failed in " + method, t);
            }
        }
    }

    // ---- game events: hooked game calls, queued from any thread and drained
    // by the module on the EDT. Bounded so a runaway hook cannot hoard memory.

    private static final ConcurrentLinkedQueue<GameEvent> EVENTS = new ConcurrentLinkedQueue<GameEvent>();
    private static final AtomicInteger EVENT_COUNT = new AtomicInteger();
    private static final int EVENT_CAP = 20000;
    private static volatile boolean eventOverflowLogged;

    public static void gameEvent(String method, boolean exit, Object[] args, Object result) {
        if (EVENT_COUNT.incrementAndGet() > EVENT_CAP) {
            EVENT_COUNT.decrementAndGet();
            if (!eventOverflowLogged) {
                eventOverflowLogged = true;
                ModLog.error("game event queue full; dropping " + method + " and later events until drained", null);
            }
            return;
        }
        EVENTS.add(new GameEvent(method, exit, args, result, Thread.currentThread().getName()));
    }

    /** The oldest undrained game event, or null. */
    public static GameEvent pollGameEvent() {
        GameEvent e = EVENTS.poll();
        if (e != null) {
            EVENT_COUNT.decrementAndGet();
            eventOverflowLogged = false;
        }
        return e;
    }

    public static void post(Runnable job) {
        JOBS.add(job);
    }

    public static void addWait(String id, FrameWait wait) {
        WAITS.put(id, wait);
    }

    public static void removeWait(String id) {
        WAITS.remove(id);
    }

    public static void swap(ModModule newModule) {
        module = newModule;
    }

    public static ModModule current() {
        return module;
    }

    public static void setFrameHook(Runnable hook) {
        frameHook = hook;
    }

    public static long frameCount() {
        return frames;
    }
}
