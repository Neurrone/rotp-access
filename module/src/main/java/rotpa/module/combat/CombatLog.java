package rotpa.module.combat;

import java.util.ArrayList;
import java.util.List;

import rotpa.core.buffers.EventLog;
import rotpa.module.settings.Events;

/**
 * What happened in the current battle, in order: the player's stacks' turns,
 * every action of either side as narrated, and the results. Spoken as combat
 * events (the Combat event's own speak setting), kept here for the Combat
 * review buffer, which exists only while a battle is on, and cleared when the
 * battle ends or a new one starts. Only the results also go to the general
 * log, so it is not flooded with the play-by-play.
 */
final class CombatLog {
    private final EventLog events;
    private final List<String> lines = new ArrayList<String>();

    CombatLog(EventLog events) {
        this.events = events;
    }

    /** A line of the battle: spoken, kept for the Combat buffer. */
    void say(String text, boolean interrupt) {
        if (text == null || text.trim().isEmpty()) {
            return;
        }
        events.announce(Events.COMBAT, text, interrupt);
        lines.add(text);
    }

    /** The results: spoken, kept for the Combat buffer and in the general log. */
    void sayResult(String text) {
        if (text == null || text.trim().isEmpty()) {
            return;
        }
        events.say(Events.COMBAT, text, false);
        lines.add(text);
    }

    /** A line for the Combat buffer only (already spoken another way). */
    void keep(String text) {
        lines.add(text);
    }

    List<String> lines() {
        return new ArrayList<String>(lines);
    }

    void clear() {
        lines.clear();
    }
}
