package rotpa.module.diplo;

import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.Set;

import rotpa.contracts.ModLog;

/**
 * Calls a game method that takes arguments and is not public (a panel's own
 * handler, such as the rename dialog the military tab opens for a design),
 * for the controls the game reaches only by a click on something it may have
 * scrolled out of view. A method the game no longer has is logged once and
 * the call returns false: never a silent no-op.
 */
final class Invoke {
    private Invoke() {
    }

    private static final Set<String> REPORTED = new HashSet<String>();

    static boolean call(Object target, String name, Class<?>[] types, Object... args) {
        if (target == null) {
            return false;
        }
        for (Class<?> c = target.getClass(); c != null; c = c.getSuperclass()) {
            try {
                Method m = c.getDeclaredMethod(name, types);
                m.setAccessible(true);
                m.invoke(target, args);
                return true;
            } catch (NoSuchMethodException ignored) {
                // try the superclass
            } catch (ReflectiveOperationException | RuntimeException e) {
                ModLog.error("calling " + target.getClass().getName() + "." + name + " failed", e);
                return false;
            }
        }
        String member = target.getClass().getName() + "." + name;
        synchronized (REPORTED) {
            if (REPORTED.add(member)) {
                ModLog.error("game method not found: " + member + " (renamed or removed by a game update?)", null);
            }
        }
        return false;
    }
}
