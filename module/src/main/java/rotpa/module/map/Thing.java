package rotpa.module.map;

import rotpa.core.map.MapEntity;

/**
 * One thing on the galaxy map as the player's empire knows it, read from the
 * game at index-build time: a star system, a fleet, a transport, a monster or
 * a nebula (an area, indexed at its centre for the scanner only). {@code ref}
 * is the game object; it is read again whenever the thing is spoken.
 */
record Thing(Object key, Kind kind, float gameX, float gameY, Object ref) implements MapEntity {

    enum Kind {
        SYSTEM, FLEET, TRANSPORT, MONSTER, NEBULA
    }

    /** Things the cursor lands on (everything but the nebula areas). */
    boolean pointLike() {
        return kind != Kind.NEBULA;
    }

    rotp.model.galaxy.StarSystem system() {
        return kind == Kind.SYSTEM ? (rotp.model.galaxy.StarSystem) ref : null;
    }

    static boolean pointLike(MapEntity e) {
        return e instanceof Thing && ((Thing) e).pointLike();
    }
}
