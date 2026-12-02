package rotpa.module;

import rotpa.contracts.ModLog;
import rotpa.core.buffers.EventLog;

/**
 * The event log for code with no other path to it (a screen that announces
 * what the game just showed, a control that confirms what an action did):
 * each line is spoken and kept as its event's settings say
 * ({@link rotpa.module.settings.Events}). Installed at module load; a reload
 * installs the new generation's.
 */
public final class Narrate {
    private Narrate() {
    }

    private static EventLog log;

    static void install(EventLog events) {
        log = events;
    }

    /** An event line that supersedes what is being said (a prompt opening, an action's result). */
    public static void say(String event, String text) {
        say(event, text, true);
    }

    /** An event line queued behind what is being said. */
    public static void queue(String event, String text) {
        say(event, text, false);
    }

    /**
     * Spoken as the event's settings say, but not kept: the same notice read
     * again (a paged prompt gone round to a page already logged).
     */
    public static void announce(String event, String text) {
        announce(event, text, true);
    }

    /**
     * Spoken only, as the event's settings say: a readback that is not an
     * event (an edit on a screen, a replay's position, a refusal). See
     * docs/decisions.md for what the log keeps.
     */
    public static void announce(String event, String text, boolean interrupt) {
        if (log == null) {
            ModLog.error("event before the module's log was installed: " + event + ": " + text, null);
            return;
        }
        log.announce(event, text, interrupt);
    }

    /** Kept only, as the event's settings say: a notice whose spoken form is shorter than its log line. */
    public static void keep(String event, String text) {
        if (log == null) {
            ModLog.error("event before the module's log was installed: " + event + ": " + text, null);
            return;
        }
        log.keep(event, text);
    }

    private static void say(String event, String text, boolean interrupt) {
        if (log == null) {
            ModLog.error("event before the module's log was installed: " + event + ": " + text, null);
            return;
        }
        log.say(event, text, interrupt);
    }
}
