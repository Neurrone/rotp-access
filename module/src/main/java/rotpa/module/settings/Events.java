package rotpa.module.settings;

import java.util.Arrays;
import java.util.List;

/**
 * Every event the mod speaks through the event log, by key: each has its own
 * "spoken" and "kept in the log" settings ({@code part.event.<key>} labels in
 * the locale). A new kind of event is a new key here.
 */
public final class Events {
    private Events() {
    }

    /** The game's own notices: a screen or prompt it opened, a message it showed. */
    public static final String NOTICE = "notice";
    /** A map alert (GameSession alerts). */
    public static final String ALERT = "alert";
    /** The turn changed: the turn summary. */
    public static final String TURN = "turn";
    /** A result of the player's own action, read back from the game. */
    public static final String RESULT = "result";

    /** Research news: a tech discovered, traded, plundered or stolen, and the research prompts. */
    public static final String TECH = "tech";

    /** What happened in a space battle: each stack's turn, the results. */
    public static final String COMBAT = "combat";

    public static final List<String> ALL = Arrays.asList(NOTICE, ALERT, TURN, RESULT, TECH, COMBAT);
}
