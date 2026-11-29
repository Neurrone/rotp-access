package rotpa.module;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import rotp.model.galaxy.Galaxy;
import rotp.model.game.GameSession;
import rotpa.contracts.ModLog;
import rotpa.core.buffers.EventLog;
import rotpa.core.loc.FlatJson;
import rotpa.module.map.MapMemory;

/**
 * The mod's state that belongs to a player (an empire) of the current game:
 * whether accessibility is on (Ctrl+Shift+M), the event log, and the map
 * cursor, cell size and bookmarks ({@link MapMemory}). Single player is one
 * player; in hot seat each seat has its own, swapped in when the seat changes.
 *
 * <p>Saved in a sidecar next to every save the game writes, autosaves
 * included ({@code <save>.rotpa.json}), and restored when that save loads.
 * A sidecar whose save is gone is recycled after the next save.
 * A new game starts every player fresh. Before any game (the front end) one
 * default player holds the state.</p>
 */
final class ModState {
    static final String SIDECAR_SUFFIX = ".rotpa.json";
    private static final int FORMAT = 1;
    private static final int NO_PLAYER = Integer.MIN_VALUE;

    private static final class Player {
        boolean enabled = true;
        List<String> log = new ArrayList<String>();
        MapMemory map = new MapMemory();
    }

    private final EventLog events;
    private final Map<Integer, Player> players = new LinkedHashMap<Integer, Player>();
    private Object galaxy; // identity of the game the state belongs to
    private int current = NO_PLAYER;

    ModState(EventLog events) {
        this.events = events;
        players.put(NO_PLAYER, new Player());
    }

    boolean enabled() {
        return player().enabled;
    }

    void toggle() {
        player().enabled = !player().enabled;
    }

    /** The current player's map memory (the galaxy map's cursor and bookmarks). */
    MapMemory map() {
        return player().map;
    }

    private Player player() {
        Player p = players.get(current);
        if (p == null) {
            p = new Player();
            players.put(current, p);
        }
        return p;
    }

    /**
     * Per tick, before the game events: a different game (new or loaded) starts
     * fresh, and a different player swaps in that player's state. A load's
     * sidecar is applied after this, by {@link #loaded}.
     */
    void tick() {
        GameSession session = GameSession.instance();
        Galaxy g = session == null ? null : session.galaxy();
        if (g != galaxy) {
            boolean keepFrontEnd = galaxy == null;
            galaxy = g;
            Player frontEnd = players.get(current);
            stash();
            players.clear();
            current = NO_PLAYER;
            if (keepFrontEnd && frontEnd != null) {
                // The on/off switch carries from the front end into the first game.
                Player p = new Player();
                p.enabled = frontEnd.enabled;
                players.put(NO_PLAYER, p);
            }
            events.clear();
        }
        int id = g == null || g.player() == null ? NO_PLAYER : g.player().id;
        if (id != current) {
            Player carry = current == NO_PLAYER ? players.get(NO_PLAYER) : null;
            stash();
            current = id;
            Player next = player();
            if (carry != null && id != NO_PLAYER) {
                next.enabled = carry.enabled;
                if (next.log.isEmpty()) {
                    next.log = carry.log;
                }
            }
            events.restore(next.log);
        }
    }

    // The live log back into the current player's state.
    private void stash() {
        Player p = players.get(current);
        if (p != null) {
            p.log = events.lines();
        }
    }

    /** The game wrote a save: write the sidecar next to it. */
    void saved(File save) {
        stash();
        Map<String, String> out = new LinkedHashMap<String, String>();
        out.put("format", String.valueOf(FORMAT));
        List<String> ids = new ArrayList<String>();
        for (Map.Entry<Integer, Player> e : players.entrySet()) {
            if (e.getKey() == NO_PLAYER) {
                continue;
            }
            String id = String.valueOf(e.getKey());
            ids.add(id);
            Player p = e.getValue();
            out.put("p." + id + ".enabled", String.valueOf(p.enabled));
            out.put("p." + id + ".log.count", String.valueOf(p.log.size()));
            for (int i = 0; i < p.log.size(); i++) {
                out.put("p." + id + ".log." + i, p.log.get(i));
            }
            p.map.write(out, "p." + id + ".map.");
        }
        out.put("players", String.join(",", ids));
        File sidecar = new File(save.getPath() + SIDECAR_SUFFIX);
        File tmp = new File(save.getPath() + SIDECAR_SUFFIX + ".tmp");
        try {
            Files.write(tmp.toPath(), FlatJson.write(out).getBytes(StandardCharsets.UTF_8));
            Files.move(tmp.toPath(), sidecar.toPath(), StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            ModLog.error("sidecar: writing " + sidecar + " failed", e);
        }
        recycleOrphans(save.getParentFile());
        recycleOrphans(new File(GameSession.backupDir()));
    }

    // A sidecar whose save is gone (the game's backup rotation moves old
    // backups to the recycle bin; a player may delete saves by hand) goes the
    // same way, so a save restored from the bin can get its sidecar back too.
    private static void recycleOrphans(File dir) {
        File[] sidecars = dir == null ? null
                : dir.listFiles((d, name) -> name.endsWith(SIDECAR_SUFFIX));
        if (sidecars == null) {
            return;
        }
        List<File> orphans = new ArrayList<File>();
        for (File sidecar : sidecars) {
            String path = sidecar.getPath();
            if (!new File(path.substring(0, path.length() - SIDECAR_SUFFIX.length())).exists()) {
                orphans.add(sidecar);
            }
        }
        if (orphans.isEmpty()) {
            return;
        }
        if (rotp.util.MoveToTrash.moveToTrash(orphans.toArray(new File[0]))) {
            ModLog.info("sidecar: recycled " + orphans.size() + " whose save is gone, in " + dir);
        } else {
            ModLog.error("sidecar: could not recycle " + orphans + " (their saves are gone)", null);
        }
    }

    /** The game loaded a save: restore its sidecar, if there is one. */
    void loaded(File save) {
        tick(); // adopt the loaded game first, so the next poll keeps what is restored here
        File sidecar = new File(save.getPath() + SIDECAR_SUFFIX);
        if (!sidecar.isFile()) {
            ModLog.info("sidecar: none for " + save.getName() + "; starting fresh");
            return;
        }
        Map<String, String> in;
        try {
            in = FlatJson.parse(new String(Files.readAllBytes(sidecar.toPath()), StandardCharsets.UTF_8));
        } catch (IOException | IllegalArgumentException e) {
            ModLog.error("sidecar: reading " + sidecar + " failed; starting fresh", e);
            return;
        }
        String ids = in.get("players");
        if (ids == null || ids.isEmpty()) {
            return;
        }
        players.clear();
        for (String id : ids.split(",")) {
            Player p = new Player();
            p.enabled = !"false".equals(in.get("p." + id + ".enabled"));
            int count = parse(in.get("p." + id + ".log.count"));
            for (int i = 0; i < count; i++) {
                String line = in.get("p." + id + ".log." + i);
                if (line != null) {
                    p.log.add(line);
                }
            }
            p.map.read(in, "p." + id + ".map.");
            players.put(Integer.parseInt(id), p);
        }
        events.restore(player().log);
        ModLog.info("sidecar: restored " + players.size() + " player(s) from " + sidecar.getName());
    }

    private static int parse(String s) {
        try {
            return s == null ? 0 : Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
