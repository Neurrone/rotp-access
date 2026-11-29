package rotpa.module.design;

import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import rotpa.contracts.ModLog;

/**
 * Calls the design screen's package-private and private methods that take
 * int arguments (a picker's value(row, column, bank), select(row)), which
 * {@link rotpa.module.game.Reflect} (no-argument calls only) does not cover.
 * A method the game no longer has is logged once and reads as null.
 */
final class Calls {
    private Calls() {
    }

    private static final Map<String, Method> METHODS = new ConcurrentHashMap<String, Method>();
    private static final Set<String> REPORTED = new HashSet<String>();

    @SuppressWarnings("unchecked")
    static <T> T call(Object target, String name, int... args) {
        if (target == null) {
            return null;
        }
        Method m = method(target.getClass(), name, args.length);
        if (m == null) {
            return null;
        }
        Object[] boxed = new Object[args.length];
        for (int i = 0; i < args.length; i++) {
            boxed[i] = args[i];
        }
        try {
            return (T) m.invoke(target, boxed);
        } catch (ReflectiveOperationException | ClassCastException e) {
            report(target.getClass().getName() + "." + name, e);
            return null;
        }
    }

    private static Method method(Class<?> cls, String name, int arity) {
        String key = cls.getName() + "#" + name + "/" + arity;
        Method cached = METHODS.get(key);
        if (cached != null) {
            return cached;
        }
        Class<?>[] types = new Class<?>[arity];
        for (int i = 0; i < arity; i++) {
            types[i] = int.class;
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
        report(cls.getName() + "." + name + "(" + arity + " ints)", null);
        return null;
    }

    private static void report(String member, Throwable t) {
        synchronized (REPORTED) {
            if (!REPORTED.add(member)) {
                return;
            }
        }
        ModLog.error("game member not callable: " + member + " (renamed or removed by a game update?)", t);
    }
}
