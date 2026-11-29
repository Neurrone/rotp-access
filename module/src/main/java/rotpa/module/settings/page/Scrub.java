package rotpa.module.settings.page;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Map;

import rotp.ui.RotPUI;
import rotp.ui.game.BaseModPanel;
import rotp.ui.options.AllSubUI;
import rotp.ui.util.ParamSubUI;
import rotpa.contracts.ModLog;

/**
 * Takes this module generation's settings controls out of the game's option
 * panels when the module goes away (a dev reload): a closed panel keeps the
 * last page's parameters, painted boxes and sub-page buttons in its lists
 * until it is opened again, and any of them would keep the old generation's
 * classes alive. A panel showing now is left alone (it is in use).
 */
final class Scrub {
    private Scrub() {
    }

    private static final ClassLoader MINE = Scrub.class.getClassLoader();

    static void all() {
        Map<Object, Boolean> seen = new IdentityHashMap<Object, Boolean>();
        RotPUI ui = RotPUI.instance();
        if (ui != null) {
            for (Field f : fields(ui.getClass(), RotPUI.class)) {
                Object v = read(f, ui);
                if (v instanceof BaseModPanel) {
                    panel((BaseModPanel) v, seen);
                } else if (v instanceof Collection) {
                    for (Object o : (Collection<?>) v) {
                        if (o instanceof BaseModPanel) {
                            panel((BaseModPanel) o, seen);
                        }
                    }
                }
            }
        }
        Object all = rotpa.module.game.Reflect.getStatic(AllSubUI.class, "allModOptions");
        if (all instanceof Collection) {
            list((Collection<?>) all, seen);
        }
    }

    private static void panel(BaseModPanel p, Map<Object, Boolean> seen) {
        if (seen.put(p, Boolean.TRUE) != null || p.isShowing()) {
            return;
        }
        for (Field f : fields(p.getClass(), BaseModPanel.class)) {
            Object v = read(f, p);
            if (v instanceof Collection) {
                list((Collection<?>) v, seen);
            } else if (tainted(v)) {
                write(f, p, null);
            }
        }
    }

    private static void list(Collection<?> c, Map<Object, Boolean> seen) {
        if (seen.put(c, Boolean.TRUE) != null) {
            return;
        }
        try {
            for (Iterator<?> it = c.iterator(); it.hasNext();) {
                Object o = it.next();
                if (tainted(o)) {
                    it.remove();
                } else if (o instanceof ParamSubUI) {
                    sub((ParamSubUI) o, seen);
                } else if (o instanceof Collection) {
                    list((Collection<?>) o, seen);
                }
            }
        } catch (UnsupportedOperationException e) {
            ModLog.error("settings page: a game list could not be cleaned of the mod's controls", e);
        }
    }

    private static void sub(ParamSubUI s, Map<Object, Boolean> seen) {
        if (seen.put(s, Boolean.TRUE) != null) {
            return;
        }
        Object map = rotpa.module.game.Reflect.get(s, "optionsMap");
        if (map instanceof Collection) {
            list((Collection<?>) map, seen);
        }
        Object items = rotpa.module.game.Reflect.get(s, "optionsList");
        if (items instanceof Collection) {
            list((Collection<?>) items, seen);
        }
    }

    // Ours, or a painted box or text of one of ours.
    private static boolean tainted(Object o) {
        if (o == null) {
            return false;
        }
        if (o.getClass().getClassLoader() == MINE) {
            return true;
        }
        String cls = o.getClass().getName();
        if (cls.endsWith("BaseModPanel$ModText")) {
            return tainted(rotpa.module.game.Reflect.get(o, "box"));
        }
        if (cls.endsWith("BaseModPanel$Box")) {
            Object param = rotpa.module.game.Reflect.get(o, "param");
            return param != null && param.getClass().getClassLoader() == MINE;
        }
        return false;
    }

    // Instance fields from cls up to and including top.
    private static java.util.List<Field> fields(Class<?> cls, Class<?> top) {
        java.util.List<Field> out = new java.util.ArrayList<Field>();
        for (Class<?> c = cls; c != null; c = c.getSuperclass()) {
            for (Field f : c.getDeclaredFields()) {
                if (!Modifier.isStatic(f.getModifiers()) && !f.getType().isPrimitive()) {
                    out.add(f);
                }
            }
            if (c == top) {
                break;
            }
        }
        return out;
    }

    private static Object read(Field f, Object o) {
        try {
            f.setAccessible(true);
            return f.get(o);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    private static void write(Field f, Object o, Object v) {
        try {
            if (!Modifier.isFinal(f.getModifiers())) {
                f.set(o, v);
            }
        } catch (ReflectiveOperationException | RuntimeException e) {
            ModLog.error("settings page: clearing " + f + " failed", e);
        }
    }
}
