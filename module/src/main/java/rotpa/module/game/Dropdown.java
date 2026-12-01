package rotpa.module.game;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

import rotpa.core.graph.AnnouncementKinds;
import rotpa.core.graph.ControlId;
import rotpa.core.graph.ControlTypes;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.graph.NodeAnnouncement;
import rotpa.core.graph.NodeVtable;
import rotpa.core.loc.Loc;
import rotpa.core.nav.GraphNavigator;

/**
 * A choice among the game's own options, as a dropdown (owner rulings
 * 2026-11-29 and 2026-12-01: dropdowns work the same everywhere): the closed
 * control reads its label and the current choice; Enter opens the list on
 * the current choice, Up and Down move through it, Enter on a choice clicks
 * it as the mouse does, closes the list and comes back to the control;
 * Escape closes it unchanged, and so does moving focus out of the list.
 * Left and Right do nothing, closed or open. The list's open state is the mod's
 * (what the game draws is the screen's to keep in step, through onOpen and
 * onClose).
 */
public final class Dropdown {
    /** One choice: its id, name, whether it is the current one, its click, and what it hovers. */
    public static final class Option {
        final ControlId id;
        final Supplier<String> label;
        final BooleanSupplier selected;
        final NodeVtable.Click click;
        final Runnable onFocus;
        final Object hotspot;

        public Option(ControlId id, Supplier<String> label, BooleanSupplier selected, NodeVtable.Click click,
                Runnable onFocus, Object hotspot) {
            this.id = id;
            this.label = label;
            this.selected = selected;
            this.click = click;
            this.onFocus = onFocus;
            this.hotspot = hotspot;
        }
    }

    /** Left and Right on a dropdown, closed or open: nothing (taken, so not passed on). */
    public static final NodeVtable.Adjust NO_ARROWS = (sign, large) -> { };

    private final GraphNavigator nav;
    private final ControlId headerId;
    private boolean open;
    private final List<ControlId> optionIds = new ArrayList<ControlId>();
    private Runnable onClose = () -> { };

    public Dropdown(GraphNavigator nav, ControlId headerId) {
        this.nav = nav;
        this.headerId = headerId;
        ALL.put(this, Boolean.TRUE);
    }

    // Every dropdown made (weakly held), for Escape.
    private static final java.util.Map<Dropdown, Boolean> ALL = new java.util.WeakHashMap<Dropdown, Boolean>();

    /** Escape on any screen: closes the open dropdown's list unchanged (true), else false (the navigator's first taker). */
    public static boolean cancelAny() {
        for (Dropdown d : new ArrayList<Dropdown>(ALL.keySet())) {
            if (d.cancel()) {
                return true;
            }
        }
        return false;
    }

    public boolean isOpen() {
        return open;
    }

    /** Escape on the screen: closes an open list (true), else false. */
    public boolean cancel() {
        if (!open) {
            return false;
        }
        close(true);
        return true;
    }

    /**
     * The control and, while open, its choices. hotspot: what the closed
     * control stands for on screen; onFocus: the closed control's hover;
     * onOpen / onClose: what opening and closing do to the game's drawing.
     */
    public void build(GraphBuilder b, Supplier<String> label, Supplier<String> value, Object hotspot,
            Runnable onFocus, final Runnable onOpen, Runnable onClose, final List<Option> options) {
        build(b, label, value, hotspot, onFocus, onOpen, onClose, options, null);
    }

    /**
     * As above; decorate: what the closed control adds of its own (a
     * tooltip, hints, the game's other clicks), applied after it is made.
     */
    public void build(GraphBuilder b, Supplier<String> label, Supplier<String> value, Object hotspot,
            Runnable onFocus, final Runnable onOpen, Runnable onClose, final List<Option> options,
            java.util.function.Consumer<NodeVtable> decorate) {
        this.onClose = onClose == null ? () -> { } : onClose;
        optionIds.clear();
        for (Option o : options) {
            optionIds.add(o.id);
        }
        // Focus moved out of the open list (an arrow past its end, Tab): it closes.
        ControlId at = nav.focusedId();
        if (open && at != null && !at.equals(headerId) && !optionIds.contains(at)) {
            close(false);
        }

        NodeVtable head = new NodeVtable();
        head.controlType = ControlTypes.DROPDOWN;
        head.announcements = new ArrayList<NodeAnnouncement>();
        head.announcements.add(NodeAnnouncement.kinded(label, AnnouncementKinds.LABEL));
        head.announcements.add(new NodeAnnouncement(value, true, AnnouncementKinds.VALUE));
        head.searchText = label;
        // A dropdown, not a tree: its role says it opens, so no "collapsed" / "expanded" word (owner, 2026-12-01).
        head.speaksOwnExpansion = true;
        head.hotspot = hotspot;
        head.onFocus = onFocus;
        head.onClick = (button, mods) -> {
            if (button == 1) {
                if (open) {
                    close(true);
                } else {
                    open(options, onOpen);
                }
            }
        };
        head.onExpand = () -> open(options, onOpen);
        head.onCollapse = () -> close(true);
        head.onAdjust = NO_ARROWS; // before the tree's Right (open) and Left (close)
        if (decorate != null) {
            decorate.accept(head);
        }
        b.beginGroup(headerId, head, open, false);
        for (final Option o : options) {
            NodeVtable vt = new NodeVtable();
            vt.controlType = ControlTypes.BUTTON;
            vt.announcements = new ArrayList<NodeAnnouncement>();
            vt.announcements.add(NodeAnnouncement.kinded(o.label, AnnouncementKinds.LABEL));
            vt.announcements.add(new NodeAnnouncement(() -> o.selected.getAsBoolean()
                    ? Loc.get("ui", "state.selected") : null, true, AnnouncementKinds.SELECTED));
            vt.searchText = o.label;
            vt.hotspot = o.hotspot;
            vt.onFocus = o.onFocus;
            vt.onAdjust = NO_ARROWS; // not the tree's Left (up to the header)
            vt.onClick = (button, mods) -> {
                o.click.click(button, mods);
                if (button == 1) {
                    close(true);
                }
            };
            b.addItem(o.id, vt);
        }
        b.endGroup();
    }

    private void open(List<Option> options, Runnable onOpen) {
        open = true;
        if (onOpen != null) {
            onOpen.run();
        }
        ControlId land = options.isEmpty() ? null : options.get(0).id;
        for (Option o : options) {
            if (o.selected.getAsBoolean()) {
                land = o.id;
                break;
            }
        }
        if (land != null) {
            nav.focusNode(land, true);
        }
    }

    private void close(boolean focusHeader) {
        open = false;
        onClose.run();
        if (focusHeader) {
            nav.focusNode(headerId, true);
        }
    }
}
