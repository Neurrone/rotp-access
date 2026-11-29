package rotpa.core.map;

/**
 * One thing on the galaxy map, as the module reads it from live game state
 * at index-build time: a stable key (system id, empire + fleet id, ...), a
 * kind the module defines, and a position in GAME coordinates (light-years, y
 * growing downward). Scanner and surveyor categories are predicates the module
 * supplies over these, so the module may implement this interface with any
 * extra fields its predicates need.
 */
public interface MapEntity {
    /** Identity that survives a rebuild of the index; never null. */
    Object key();

    /** What kind of thing this is (module-defined: an enum or string). */
    Object kind();

    float gameX();

    float gameY();

    static MapEntity of(Object key, Object kind, float gameX, float gameY) {
        return new Basic(key, kind, gameX, gameY);
    }

    /** The plain implementation. */
    record Basic(Object key, Object kind, float gameX, float gameY) implements MapEntity {
    }
}
