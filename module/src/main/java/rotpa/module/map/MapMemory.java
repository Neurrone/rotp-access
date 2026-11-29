package rotpa.module.map;

import java.util.Map;

/**
 * One player's map state that outlives a keypress and goes into the save's
 * sidecar: the cursor cell, the cell size and the ten bookmarks. Positions
 * are map cells (east, north of the original homeworld), never game objects,
 * so nothing here can go stale against the game.
 */
public final class MapMemory {
    public static final int BOOKMARKS = 10;

    /** False until the cursor has been placed in this game (a new game starts on the homeworld). */
    public boolean placed;
    public int east;
    public int north;
    public int size = 1;
    public final boolean[] marked = new boolean[BOOKMARKS];
    public final int[] markEast = new int[BOOKMARKS];
    public final int[] markNorth = new int[BOOKMARKS];

    /** Into the sidecar's flat map, under the prefix ("p.0.map."). */
    public void write(Map<String, String> out, String prefix) {
        if (!placed) {
            return;
        }
        out.put(prefix + "cursor", east + "," + north);
        out.put(prefix + "size", String.valueOf(size));
        for (int i = 0; i < BOOKMARKS; i++) {
            if (marked[i]) {
                out.put(prefix + "mark." + i, markEast[i] + "," + markNorth[i]);
            }
        }
    }

    /** From the sidecar's flat map; anything missing or malformed is left at its default. */
    public void read(Map<String, String> in, String prefix) {
        int[] c = pair(in.get(prefix + "cursor"));
        if (c != null) {
            placed = true;
            east = c[0];
            north = c[1];
        }
        try {
            String s = in.get(prefix + "size");
            if (s != null) {
                size = Integer.parseInt(s);
            }
        } catch (NumberFormatException e) {
            size = 1;
        }
        for (int i = 0; i < BOOKMARKS; i++) {
            int[] m = pair(in.get(prefix + "mark." + i));
            if (m != null) {
                marked[i] = true;
                markEast[i] = m[0];
                markNorth[i] = m[1];
            }
        }
    }

    private static int[] pair(String s) {
        if (s == null) {
            return null;
        }
        String[] parts = s.split(",");
        if (parts.length != 2) {
            return null;
        }
        try {
            return new int[] {Integer.parseInt(parts[0].trim()), Integer.parseInt(parts[1].trim())};
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
