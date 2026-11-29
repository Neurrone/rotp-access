package rotpa.module.game;

import java.awt.Component;
import java.awt.Rectangle;
import java.awt.Shape;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;

import javax.swing.SwingUtilities;

/**
 * Where a control is on screen: an area of a game component, read live (the
 * game moves and rescales its controls). Set as {@code NodeVtable.hotspot} by
 * every node that stands for something the game draws; the coverage check
 * compares the game's drawn controls with these. A control may also claim
 * other areas it operates (a value box's arrows, which its Left/Right keys
 * stand for; the colour squares one picker steps through).
 */
public final class Hotspot {
    public final Component owner;
    private final Supplier<Rectangle> area;
    private final List<Supplier<? extends Shape>> extra;

    public Hotspot(Component owner, Supplier<Rectangle> area) {
        this(owner, area, Collections.<Supplier<? extends Shape>>emptyList());
    }

    private Hotspot(Component owner, Supplier<Rectangle> area, List<Supplier<? extends Shape>> extra) {
        this.owner = owner;
        this.area = area;
        this.extra = extra;
    }

    /** This hotspot also claiming the areas given (shapes of the same owner, read live; null = none). */
    @SafeVarargs
    public final Hotspot with(Supplier<? extends Shape>... more) {
        List<Supplier<? extends Shape>> all = new ArrayList<Supplier<? extends Shape>>(extra);
        Collections.addAll(all, more);
        return new Hotspot(owner, area, all);
    }

    /** The main area in the coordinates of target (the frame's root pane), or null when not drawn. */
    public Rectangle in(Component target) {
        return convert(area.get(), target);
    }

    /** Every area it claims, main one first, in target's coordinates; those not drawn left out. */
    public List<Rectangle> all(Component target) {
        List<Rectangle> out = new ArrayList<Rectangle>();
        Rectangle main = in(target);
        if (main != null) {
            out.add(main);
        }
        for (Supplier<? extends Shape> s : extra) {
            Shape shape = s.get();
            Rectangle r = convert(shape == null ? null : shape.getBounds(), target);
            if (r != null) {
                out.add(r);
            }
        }
        return out;
    }

    private Rectangle convert(Rectangle r, Component target) {
        if (r == null || r.width <= 0 || r.height <= 0 || owner == null || !owner.isShowing()) {
            return null;
        }
        return SwingUtilities.convertRectangle(owner, new Rectangle(r), target);
    }
}
