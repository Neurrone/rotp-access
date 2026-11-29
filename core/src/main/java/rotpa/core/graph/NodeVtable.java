package rotpa.core.graph;

import java.util.List;
import java.util.function.Supplier;

/**
 * The behaviors of a control, as data. {@link #announcements} is required (its
 * parts compose the spoken focus readout; the first part is the control's
 * label for search/dedupe purposes); the rest are optional — a null slot means
 * the control doesn't have that behavior and the navigator speaks its "nothing
 * there" feedback instead.
 */
public final class NodeVtable {
    /** Horizontal value adjust (a slider). */
    public interface Adjust {
        /** sign is -1 (decrease) / +1 (increase); large = coarse step. */
        void adjust(int sign, boolean large);
    }

    /**
     * Required, at least one part. Parts marked live re-speak on change while
     * focused. When {@link #controlType} is set, the type's common parts merge
     * in and the type's kind order applies; otherwise parts speak in
     * declaration order.
     */
    public List<NodeAnnouncement> announcements;

    /** The control's type (registry value). Null = an untyped one-off. */
    public ControlType controlType;

    /**
     * Optional. The readout the control speaks as, when it is not its control
     * type's: a unit's row reads as a combatant, not a button. Keys the
     * player's order and on/off settings for its parts.
     */
    public String readout;

    /**
     * Optional. The domain object the control CONCERNS: the combatant a row or
     * a sheet line is about, the item in a slot. The glance keys and the
     * subject-fed review buffers read it, so they answer from any control
     * that concerns a unit, whatever screen declared it. Not identity — that
     * is {@link ControlId#reference}, which follows focus across rebuilds.
     */
    public Object subject;

    /**
     * Optional. What the control carries beyond its focus line, one line per
     * tooltip, for the control review buffer to step through. Read live on
     * every buffer keypress; a line is never several tooltips joined.
     */
    public Supplier<List<String>> details;

    /**
     * Optional. The control's tooltip, one line per entry: read after its
     * readout when focus lands on it while the player has tooltips read
     * (otherwise only in the UI buffer, right after the head line). Only what
     * the game itself shows as the control's tooltip; {@link #details} are
     * never read automatically.
     */
    public Supplier<List<String>> tooltip;

    /**
     * Optional. Whether this is the selected member of its stop, for a control
     * that does not SAY so: where entering the stop lands, exactly as a
     * non-empty {@link AnnouncementKinds#SELECTED} part does for one that
     * speaks it. A tab uses this: moving onto a tab selects it, so "selected"
     * would be said of every tab the player ever hears.
     */
    public java.util.function.BooleanSupplier selected;

    /**
     * Optional. The text field this control is: while it is focused, the
     * navigator echoes its edits and reads its caret moves
     * ({@link rotpa.core.text.TextEcho}). Its announcements carry the text as
     * it stands when focus lands, never live.
     */
    public rotpa.core.text.TextField textField;

    /** A mouse click the mod forwards to the game: button 1 left, 2 middle, 3 right. */
    public interface Click {
        /** modifiers: java.awt.event.InputEvent *_DOWN_MASK bits held with the key. */
        void click(int button, int modifiers);
    }

    /**
     * Optional. The control's clicks, for a control whose game handler reads
     * the mouse button and the modifiers held (Enter = left, Delete = middle,
     * Backslash = right, each with Ctrl/Shift/Alt forwarded). When set, it
     * answers every one of those keys; when null, plain Enter is
     * {@link #onActivate} and plain Backslash {@link #onSecondary}.
     */
    public Click onClick;

    /**
     * Optional. Run when focus lands on the control (by key or by the game
     * moving it): the hover mirror, so the sighted view shows what a mouse
     * over the control would.
     */
    public Runnable onFocus;

    /**
     * Optional. Where the control is on screen, in a form the module defines
     * (core never reads it). The module's coverage check compares the game's
     * drawn controls with these, and scrolling and clicks use them.
     */
    public Object hotspot;

    /** Optional. Primary activation — the left-click equivalent (Enter). */
    public Runnable onActivate;

    /** Optional. Secondary activation — right-click equivalent (Backspace). */
    public Runnable onSecondary;

    /** Optional. Drag/drop participation; the action owns the state machine. */
    public Runnable onDrag;

    /** Optional. When set, Left/Right adjust instead of navigating. */
    public Adjust onAdjust;

    /**
     * Optional. When set, Home/End take the slider to its minimum (-1) /
     * maximum (+1) instead of jumping to the first / last item.
     */
    public java.util.function.IntConsumer onExtreme;

    /**
     * Optional. The control's state line, spoken IMMEDIATELY (interrupting)
     * after an activation/adjust — the synchronous feedback path. Async
     * game-driven changes ride the live announcement watch instead.
     */
    public Supplier<String> stateText;

    /** Optional. Type-ahead match text; null = the first announcement part. */
    public Supplier<String> searchText;

    /** If true, type-ahead never matches this control. */
    public boolean excludeFromSearch;

    /**
     * Optional (expandable groups): override HOW expansion state changes. When
     * null the engine mutates the persistent expansion set
     * ({@link GraphState#expanded}).
     */
    public Runnable onExpand;
    public Runnable onCollapse;

    /**
     * Set when a group's own announcements already include its
     * expanded/collapsed state, so the announcer doesn't append it again.
     */
    public boolean speaksOwnExpansion;

    /**
     * Set when the node's announcements already include its list position, so
     * the announcer doesn't append the auto-stamped one.
     */
    public boolean speaksOwnPosition;

    /**
     * The node's LOGICAL COLUMN in a tabular row (0 = the row's primary), or
     * -1 when not tabular. Stamped by GraphSheet; the engine uses it to
     * preserve the column when focus jumps non-directionally (reconcile
     * fallback after a row vanishes, type-ahead landings).
     */
    public int column = -1;
}
