package rotpa.module.game;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import rotpa.contracts.ModLog;

/**
 * Calls a game method that takes arguments and is not public (package-private
 * handlers such as BaseCompactOptionsUI.searchMouseAction), by name and
 * parameter types. As {@link Reflect}: a member the game no longer has is
 * logged once, loudly, and the call reports failure; an exception the game
 * method throws is logged and reported, never swallowed.
 */
public final class Invoke {
    private Invoke() {
    }

    private static final Map<String, Method> METHODS = new ConcurrentHashMap<String, Method>();
    private static final Set<String> REPORTED = new HashSet<String>();

    /** True when the method ran without throwing. */
    public static boolean call(Object target, String name, Class<?>[] types, Object... args) {
        if (target == null) {
            return false;
        }
        Method m = method(target.getClass(), name, types);
        if (m == null) {
            return false;
        }
        try {
            m.invoke(target, args);
            return true;
        } catch (InvocationTargetException e) {
            ModLog.error("game method " + target.getClass().getName() + "." + name + " threw", e.getCause());
            return false;
        } catch (ReflectiveOperationException e) {
            report(target.getClass().getName() + "." + name, e);
            return false;
        }
    }

    private static Method method(Class<?> cls, String name, Class<?>[] types) {
        StringBuilder key = new StringBuilder(cls.getName()).append('#').append(name);
        for (Class<?> t : types) {
            key.append(',').append(t.getName());
        }
        Method cached = METHODS.get(key.toString());
        if (cached != null) {
            return cached;
        }
        for (Class<?> c = cls; c != null; c = c.getSuperclass()) {
            try {
                Method m = c.getDeclaredMethod(name, types);
                m.setAccessible(true);
                METHODS.put(key.toString(), m);
                return m;
            } catch (NoSuchMethodException ignored) {
                // try the superclass
            }
        }
        report(key.toString(), null);
        return null;
    }

    private static void report(String member, Throwable t) {
        synchronized (REPORTED) {
            if (!REPORTED.add(member)) {
                return;
            }
        }
        ModLog.error("game method not callable: " + member + " (renamed or removed by a game update?)", t);
    }
}
