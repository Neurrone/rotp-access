package rotpa.module.game;

import java.awt.Component;
import java.awt.Rectangle;
import java.util.function.Supplier;

import javax.swing.SwingUtilities;

/**
 * Where a control is on screen: an area of a game component, read live (the
 * game moves and rescales its controls). Set as {@code NodeVtable.hotspot} by
 * every node that stands for something the game draws; the coverage check
 * compares the game's drawn controls with these.
 */
public final class Hotspot {
    public final Component owner;
    private final Supplier<Rectangle> area;

    public Hotspot(Component owner, Supplier<Rectangle> area) {
        this.owner = owner;
        this.area = area;
    }

    /** The area in the coordinates of target (the frame's root pane), or null when not drawn. */
    public Rectangle in(Component target) {
        Rectangle r = area.get();
        if (r == null || r.width <= 0 || r.height <= 0 || owner == null || !owner.isShowing()) {
            return null;
        }
        return SwingUtilities.convertRectangle(owner, new Rectangle(r), target);
    }
}
