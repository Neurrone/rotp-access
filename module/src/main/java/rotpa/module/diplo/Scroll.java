package rotpa.module.diplo;

import java.awt.Component;
import java.lang.reflect.Field;

import rotpa.contracts.ModLog;

/**
 * Scrolls a game list so the focused entry is visible (owner rule: focus on
 * an element of a scrolling area scrolls the game's view to it, with the
 * game's own scroll state). The Races and council lists keep a pixel offset
 * and its maximum in int fields (incidentY / incidentYMax, techY[n] /
 * techYMax[n], ...); entry i of n is placed by interpolating that offset from
 * 0 (first entry at the top) to the maximum (last entry at the bottom), which
 * keeps every entry of equal-height rows inside the visible window.
 */
final class Scroll {
    private Scroll() {
    }

    interface To {
        void to(int index, int count);
    }

    /** A list scrolled through the int fields offset and max of target. */
    static To fields(java.util.function.Supplier<? extends Component> target, String offset, String max) {
        return (index, count) -> set(target.get(), offset, max, -1, index, count);
    }

    /** A list scrolled through element slot of the int[] fields offset and max. */
    static To arrays(java.util.function.Supplier<? extends Component> target, String offset, String max, int slot) {
        return (index, count) -> set(target.get(), offset, max, slot, index, count);
    }

    private static void set(Component c, String offset, String max, int slot, int index, int count) {
        if (c == null || count <= 0) {
            return;
        }
        try {
            Field fo = field(c.getClass(), offset);
            Field fm = field(c.getClass(), max);
            int yMax = slot < 0 ? fm.getInt(c) : ((int[]) fm.get(c))[slot];
            int y = count <= 1 ? 0 : (int) ((long) yMax * index / (count - 1));
            y = Math.max(0, Math.min(yMax, y));
            if (slot < 0) {
                if (fo.getInt(c) == y) {
                    return;
                }
                fo.setInt(c, y);
            } else {
                int[] arr = (int[]) fo.get(c);
                if (arr[slot] == y) {
                    return;
                }
                arr[slot] = y;
            }
            c.repaint();
        } catch (ReflectiveOperationException | RuntimeException e) {
            ModLog.error("scrolling " + c.getClass().getName() + "." + offset + " failed", e);
        }
    }

    private static Field field(Class<?> cls, String name) throws NoSuchFieldException {
        for (Class<?> k = cls; k != null; k = k.getSuperclass()) {
            try {
                Field f = k.getDeclaredField(name);
                f.setAccessible(true);
                return f;
            } catch (NoSuchFieldException ignored) {
                // superclass
            }
        }
        throw new NoSuchFieldException(cls.getName() + "." + name);
    }
}
