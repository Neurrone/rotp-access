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
import rotpa.core.nav.GraphNavigator;
import rotpa.module.screens.DropdownScreen;

/**
 * A choice among the game's own options, as a dropdown (owner rulings
 * 2026-11-29 and 2026-12-01: dropdowns work the same everywhere): the
 * control reads its label and the current choice; Enter opens the list as a
 * screen of its own over this one (DropdownScreen), landing on the current
 * choice. Left and Right do nothing. What the game draws while the list is
 * open is the screen's to keep in step, through onOpen and onClose.
 */
public final class Dropdown {
    /** One choice: its id, name, whether it is the current one, its click, and what it hovers. */
    public static final class Option {
        public final ControlId id;
        public final Supplier<String> label;
        public final BooleanSupplier selected;
        public final NodeVtable.Click click;
        public final Runnable onFocus;
        public final Object hotspot;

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

    /** Left and Right on a dropdown: nothing (taken, so not passed on). */
    public static final NodeVtable.Adjust NO_ARROWS = (sign, large) -> { };

    private final ControlId headerId;

    public Dropdown(GraphNavigator nav, ControlId headerId) {
        this.headerId = headerId;
    }

    /**
     * The control. hotspot: what it stands for on screen; onFocus: its
     * hover; onOpen / onClose: what opening and closing the list do to the
     * game's drawing.
     */
    public void build(GraphBuilder b, Supplier<String> label, Supplier<String> value, Object hotspot,
            Runnable onFocus, final Runnable onOpen, Runnable onClose, final List<Option> options) {
        build(b, label, value, hotspot, onFocus, onOpen, onClose, options, null);
    }

    /**
     * As above; decorate: what the control adds of its own (a tooltip,
     * hints, the game's other clicks), applied after it is made.
     */
    public void build(GraphBuilder b, final Supplier<String> label, final Supplier<String> value, Object hotspot,
            Runnable onFocus, final Runnable onOpen, final Runnable onClose, final List<Option> options,
            java.util.function.Consumer<NodeVtable> decorate) {
        build(b, label, value, hotspot, onFocus, onOpen, onClose, options, decorate, null);
    }

    /**
     * As above; said: what is said once a choice has been applied (null: the
     * value, as the control reads it).
     */
    public void build(GraphBuilder b, final Supplier<String> label, final Supplier<String> value, Object hotspot,
            Runnable onFocus, final Runnable onOpen, final Runnable onClose, final List<Option> options,
            java.util.function.Consumer<NodeVtable> decorate, Supplier<String> said) {
        final Supplier<String> after = said != null ? said : value;
        NodeVtable head = new NodeVtable();
        head.controlType = ControlTypes.DROPDOWN;
        head.announcements = new ArrayList<NodeAnnouncement>();
        head.announcements.add(NodeAnnouncement.kinded(label, AnnouncementKinds.LABEL));
        head.announcements.add(new NodeAnnouncement(value, true, AnnouncementKinds.VALUE));
        head.searchText = label;
        head.hotspot = hotspot;
        head.onFocus = onFocus;
        head.onClick = (button, mods) -> {
            if (button == 1) {
                DropdownScreen.open(label.get(), options, after, onOpen, onClose);
            }
        };
        head.onAdjust = NO_ARROWS;
        if (decorate != null) {
            decorate.accept(head);
        }
        b.addItem(headerId, head);
    }
}
