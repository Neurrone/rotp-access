package rotpa.core.input;

import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/**
 * Where each mod key applies, for checking a rebinding: a context is the set
 * of situations (the main map's cursor, its side panel, the combat grid, a
 * front-end screen...) in which its keys are live. Two keys clash only if
 * their contexts share a situation: the same chord may move the map cursor
 * and step through the History replay, which are never live together.
 */
public final class KeyContexts {
    private final Map<String, Set<String>> contexts = new HashMap<String, Set<String>>();

    /** Declare context as live in these situations. */
    public KeyContexts define(String context, String... situations) {
        Set<String> s = new LinkedHashSet<String>();
        Collections.addAll(s, situations);
        if (s.isEmpty()) {
            throw new IllegalArgumentException("context " + context + " applies nowhere");
        }
        if (contexts.put(context, s) != null) {
            throw new IllegalArgumentException("context " + context + " defined twice");
        }
        return this;
    }

    public boolean has(String context) {
        return contexts.containsKey(context);
    }

    /** The situations of context (throws on an undeclared one: a key table error). */
    public Set<String> situations(String context) {
        Set<String> s = contexts.get(context);
        if (s == null) {
            throw new IllegalArgumentException("no key context " + context);
        }
        return Collections.unmodifiableSet(s);
    }

    /** Whether some situation has both contexts' keys live. */
    public boolean overlap(String a, String b) {
        if (a.equals(b)) {
            return true;
        }
        for (String s : situations(a)) {
            if (situations(b).contains(s)) {
                return true;
            }
        }
        return false;
    }
}
