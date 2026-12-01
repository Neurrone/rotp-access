package rotpa.module;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import rotpa.contracts.speech.SpeechPipeline;
import rotpa.core.buffers.Buffer;
import rotpa.core.buffers.BufferControls;
import rotpa.core.buffers.BufferManager;
import rotpa.core.buffers.EventLog;
import rotpa.core.buffers.NodeLines;
import rotpa.core.graph.ControlId;
import rotpa.core.loc.Loc;
import rotpa.core.nav.GraphNavigator;

/**
 * The mod's review buffers (Ctrl plus arrows): what a focus announcement
 * leaves out, stepped line by line. In cycling order: the focused control's
 * own lines; then the log of what happened, which follows its latest line.
 * Screens add domain buffers (the selected system, fleet, combat stack) with
 * {@link #addFocusFed} or {@link #add}. Every buffer reads live on each
 * keypress; a focus change re-homes review to the control's own buffer.
 */
public final class Buffers {
    public static final String CONTROL = "control";
    public static final String LOG = "log";

    private final GraphNavigator nav;
    private final BufferManager manager = new BufferManager();
    private final List<Buffer> focusFed = new ArrayList<Buffer>();
    private ControlId homed;
    private Object homedSubject;
    public final BufferControls controls;

    Buffers(final GraphNavigator nav, final EventLog events, SpeechPipeline speech) {
        this.nav = nav;
        this.controls = new BufferControls(manager, speech);
        // The control's own lines, then what the on-demand advisor shows for it
        // (spoken as it appears; kept here to review while the game shows it).
        addFocusFed(CONTROL, () -> {
            List<String> lines = new ArrayList<String>(NodeLines.lines(nav.focusedNode()));
            lines.addAll(rotpa.module.extras.AdvisorWatch.shownLines());
            return lines;
        });
        add(LOG, events::lines).followLatest = true;
    }

    /** A buffer whose subject is the focused control: it rewinds when focus moves. */
    public Buffer addFocusFed(String key, Supplier<List<String>> source) {
        Buffer buffer = add(key, source);
        focusFed.add(buffer);
        return buffer;
    }

    /** A buffer placed at a position in the cycling order (1 = right after the control's own). */
    public Buffer add(int index, final String key, Supplier<List<String>> source) {
        return manager.add(index, new Buffer(key, () -> Loc.get("ui", "buffer." + key)).source(source));
    }

    public Buffer add(final String key, Supplier<List<String>> source) {
        return manager.add(new Buffer(key, () -> Loc.get("ui", "buffer." + key)).source(source));
    }

    // The review keys read in the list's own order, oldest to newest:
    // Ctrl+Up is the line before, Ctrl+Down the line after, Ctrl+Home the
    // first and Ctrl+End the last (in the log, the latest event). A Buffer
    // steps relative to its home line instead, which for a log is the last.

    /** Ctrl+Up (-1) / Ctrl+Down (+1): the line before or after, in list order. An edge re-reads and plays the miss click. */
    void step(int dir, SpeechPipeline speech) {
        Buffer buffer = manager.current();
        if (buffer != null) {
            boolean awayFromHome = buffer.followLatest ? dir < 0 : dir > 0;
            boolean moved = awayFromHome ? buffer.moveNext() : buffer.movePrevious();
            if (!moved) {
                rotpa.module.game.Cues.bufferEdge(); // the first or last line: the game's miss click too
            }
        }
        speakLine(buffer, speech);
    }

    /** Ctrl+Home (first) / Ctrl+End (last), in list order. */
    void edge(boolean first, SpeechPipeline speech) {
        Buffer buffer = manager.current();
        if (buffer != null) {
            boolean home = buffer.followLatest ? !first : first;
            if (home) {
                buffer.moveHome();
            } else {
                while (buffer.moveNext()) {
                    // walk to the far end
                }
            }
        }
        speakLine(buffer, speech);
    }

    private static void speakLine(Buffer buffer, SpeechPipeline speech) {
        String line = buffer != null ? buffer.currentLine() : null;
        speech.speak(line != null ? line : Loc.get("ui", "buffer.none"), true);
    }

    /** Per frame: a focus or subject change (by key or by the game moving things) re-homes review. */
    void tick() {
        ControlId id = nav.focusedId();
        // The subject too: one control can concern something else in place
        // (the galactic map's node concerns the cursor's cell).
        Object subject = nav.focusedSubject();
        if (java.util.Objects.equals(id, homed) && java.util.Objects.equals(subject, homedSubject)) {
            return;
        }
        homed = id;
        homedSubject = subject;
        for (Buffer buffer : focusFed) {
            buffer.reset();
        }
        manager.setCurrent(CONTROL);
    }

    /** The dev driver's view: every buffer with its lines, the cursor marked. */
    String devDump() {
        StringBuilder sb = new StringBuilder();
        Buffer current = manager.current();
        for (Buffer buffer : manager.buffers()) {
            List<String> lines = buffer.lines();
            sb.append(buffer == current ? "> " : "  ").append(buffer.key).append(" (").append(lines.size())
                    .append(")\n");
            for (int i = 0; i < lines.size(); i++) {
                sb.append(buffer == current && i == buffer.position() ? "    * " : "      ")
                        .append(lines.get(i)).append('\n');
            }
        }
        return sb.toString();
    }
}
