package rotpa.module.game;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import rotpa.contracts.ModLog;

/**
 * Reads the game's non-public members by name, for state the game keeps only
 * in package-private fields (most screens' painted controls). A name the game
 * no longer has is logged once, loudly, with the class and member, and reads
 * as null: a game update that renames a field shows in the log, never as a
 * silent wrong answer. Prefer public accessors wherever the game has them.
 */
public final class Reflect {
    private Reflect() {
    }

    private static final Map<String, Field> FIELDS = new ConcurrentHashMap<String, Field>();
    private static final Map<String, Method> METHODS = new ConcurrentHashMap<String, Method>();
    private static final Set<String> REPORTED = new HashSet<String>();

    /** The value of the named field (declared on the object's class or a superclass), or null. */
    @SuppressWarnings("unchecked")
    public static <T> T get(Object target, String name) {
        if (target == null) {
            return null;
        }
        Field f = field(target.getClass(), name);
        if (f == null) {
            return null;
        }
        try {
            return (T) f.get(target);
        } catch (IllegalAccessException | ClassCastException e) {
            report(target.getClass().getName() + "." + name, e);
            return null;
        }
    }

    /** A static field's value, or null. */
    @SuppressWarnings("unchecked")
    public static <T> T getStatic(Class<?> cls, String name) {
        Field f = field(cls, name);
        if (f == null) {
            return null;
        }
        try {
            return (T) f.get(null);
        } catch (IllegalAccessException | ClassCastException e) {
            report(cls.getName() + "." + name, e);
            return null;
        }
    }

    /** Calls the named no-argument method; null when absent or it threw (logged). */
    @SuppressWarnings("unchecked")
    public static <T> T call(Object target, String name) {
        if (target == null) {
            return null;
        }
        Method m = method(target.getClass(), name);
        if (m == null) {
            return null;
        }
        try {
            return (T) m.invoke(target);
        } catch (ReflectiveOperationException | ClassCastException e) {
            report(target.getClass().getName() + "." + name + "()", e);
            return null;
        }
    }

    /**
     * Calls the named method taking parameters of exactly these types (an
     * int is int.class); null when absent or it threw (logged).
     */
    @SuppressWarnings("unchecked")
    public static <T> T call(Object target, String name, Class<?>[] types, Object... args) {
        if (target == null) {
            return null;
        }
        Method m = method(target.getClass(), name, types);
        if (m == null) {
            return null;
        }
        try {
            return (T) m.invoke(target, args);
        } catch (ReflectiveOperationException | ClassCastException | IllegalArgumentException e) {
            report(target.getClass().getName() + "." + name + "(" + types.length + " args)", e);
            return null;
        }
    }

    /** Sets the named field (declared on the object's class or a superclass); false when it failed (logged). */
    public static boolean set(Object target, String name, Object value) {
        if (target == null) {
            return false;
        }
        Field f = field(target.getClass(), name);
        if (f == null) {
            return false;
        }
        try {
            f.set(target, value);
            return true;
        } catch (IllegalAccessException | IllegalArgumentException e) {
            report(target.getClass().getName() + "." + name + " (set)", e);
            return false;
        }
    }

    /** A boolean method's answer; false when absent (logged). */
    public static boolean is(Object target, String name) {
        if (target == null) {
            return false;
        }
        // A no-argument method of that name, else a boolean field (the
        // bombard prompt's "bombarded", the colony and ground battle
        // screens' "exited" are fields).
        Object b = hasMethod(target.getClass(), name) ? call(target, name) : get(target, name);
        return b instanceof Boolean && (Boolean) b;
    }

    // Whether the class (or a superclass) declares a no-argument method of that name; no report.
    private static boolean hasMethod(Class<?> cls, String name) {
        for (Class<?> c = cls; c != null; c = c.getSuperclass()) {
            for (Method m : c.getDeclaredMethods()) {
                if (m.getName().equals(name) && m.getParameterCount() == 0) {
                    return true;
                }
            }
        }
        return false;
    }

    private static Field field(Class<?> cls, String name) {
        String key = cls.getName() + "#" + name;
        Field cached = FIELDS.get(key);
        if (cached != null) {
            return cached;
        }
        for (Class<?> c = cls; c != null; c = c.getSuperclass()) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                FIELDS.put(key, f);
                return f;
            } catch (NoSuchFieldException ignored) {
                // try the superclass
            }
        }
        report(cls.getName() + "." + name, null);
        return null;
    }

    private static Method method(Class<?> cls, String name) {
        return method(cls, name, new Class<?>[0]);
    }

    private static Method method(Class<?> cls, String name, Class<?>[] types) {
        StringBuilder sig = new StringBuilder();
        for (Class<?> t : types) {
            sig.append(sig.length() == 0 ? "" : ",").append(t.getName());
        }
        String key = cls.getName() + "#" + name + "(" + sig + ")";
        Method cached = METHODS.get(key);
        if (cached != null) {
            return cached;
        }
        for (Class<?> c = cls; c != null; c = c.getSuperclass()) {
            try {
                Method m = c.getDeclaredMethod(name, types);
                m.setAccessible(true);
                METHODS.put(key, m);
                return m;
            } catch (NoSuchMethodException ignored) {
                // try the superclass
            }
        }
        report(cls.getName() + "." + name + "(" + sig + ")", null);
        return null;
    }

    private static void report(String member, Throwable t) {
        synchronized (REPORTED) {
            if (!REPORTED.add(member)) {
                return;
            }
        }
        ModLog.error("game member not readable: " + member + " (renamed or removed by a game update?)", t);
    }
}
