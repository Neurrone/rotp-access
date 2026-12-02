package rotpa.core.buffers;

import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;

import rotpa.contracts.speech.SpeechPipeline;
import rotpa.contracts.speech.TextFilter;
import rotpa.core.settings.Announcements;

/**
 * What happened, as it was spoken: the lines the game's own events produce
 * (a banner, a roll's results, a die's outcome, a phase turning over, a
 * notification) are heard once and gone, so whoever speaks one says it
 * through here and it is kept for the log buffer to review. Echoes of the
 * player's own navigation (a focus readout, "selected", a typed character)
 * are not events and go straight to the pipeline. Bounded: the oldest lines
 * fall off. A line repeated back to back (the same refusal banner on every
 * retry) is kept once. Every line names its event ({@link Announcements#event}),
 * whose settings say whether it is spoken and whether it is kept.
 */
public final class EventLog {
    private static final int CAPACITY = 300;

    private final SpeechPipeline speech;
    private final Announcements announcements;
    private final LinkedList<String> lines = new LinkedList<String>();

    public EventLog(SpeechPipeline speech, Announcements announcements) {
        this.speech = speech;
        this.announcements = announcements;
    }

    /** Speak the line of event as {@link SpeechPipeline#speak} would, and keep it, as its settings say. */
    public void say(String event, String text, boolean interrupt) {
        announce(event, text, interrupt);
        keep(event, text);
    }

    /** Speak only, as the event's settings say: a summary whose parts are kept as lines of their own. */
    public void announce(String event, String text, boolean interrupt) {
        if (text != null && announcements.announces(event)) {
            speech.speak(text, interrupt);
        }
    }

    /** Keep only, as the event's settings say: one item of a summary spoken whole. */
    public void keep(String event, String text) {
        if (text == null) {
            return; // every part of the line was silenced
        }
        if (!announcements.logs(event) || TextFilter.clean(text).isEmpty()
                || (!lines.isEmpty() && lines.getLast().equals(text))) {
            return;
        }
        if (pendingHead != null) {
            String head = pendingHead;
            pendingHead = null;
            add(head);
        }
        add(text);
    }

    private void add(String text) {
        lines.add(text);
        if (lines.size() > CAPACITY) {
            lines.removeFirst();
            dropped++;
        }
    }

    // Lines fallen off the front since the log was last cleared or restored.
    private long dropped;

    /**
     * The serial of the oldest line {@link #lines} returns: a line's serial
     * (this plus its index) stays its own as older lines fall off, so a
     * position in the log survives the log growing.
     */
    public long firstSerial() {
        return dropped;
    }

    // Bumped whenever the log is replaced wholesale (cleared, or another player's restored).
    private int epoch;

    /** Which log this is: a clear or restore starts a new one, whose serials mean other lines. */
    public int epoch() {
        return epoch;
    }

    // A header that goes in before the next kept line, and only if one is kept.
    private String pendingHead;

    /**
     * Head the next kept line with this one (a turn's "Turn 7:"), so a span
     * that keeps nothing leaves no header behind. Null drops a pending one.
     */
    public void headNext(String header) {
        pendingHead = header;
    }

    /** Oldest first; the log buffer follows the latest. */
    public List<String> lines() {
        return new ArrayList<String>(lines);
    }

    public void clear() {
        lines.clear();
        dropped = 0;
        epoch++;
        pendingHead = null;
    }

    /** Replace the kept lines (oldest first): another player's log, or one restored from a save. */
    public void restore(List<String> saved) {
        lines.clear();
        dropped = 0;
        epoch++;
        pendingHead = null;
        int from = Math.max(0, saved.size() - CAPACITY);
        lines.addAll(saved.subList(from, saved.size()));
    }
}
