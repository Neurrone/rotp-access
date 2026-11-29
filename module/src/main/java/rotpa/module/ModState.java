package rotpa.module;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import rotp.model.galaxy.Galaxy;
import rotp.model.game.GameSession;
import rotp.multiplayer.hotseat.HotSeatSetup;
import rotp.multiplayer.pbem.PlayByEmail;
import rotpa.contracts.ModLog;
import rotpa.core.buffers.EventLog;
import rotpa.core.loc.FlatJson;
import rotpa.module.map.MapMemory;
import rotpa.module.multiplayer.HotSeatScreen;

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
 *
 * <p>Hot seat and play by email (plan 3.5): while the hot-seat cover is up
 * (a hand-off, a private panel, the "resolving" status) the state is the
 * cover's own, which belongs to no seat, so nothing of the seat before (its
 * log) is readable while the next person takes the keyboard. Every change
 * of seat, to or from the cover, stops speech ({@code onSeatChange}). A seat
 * at the keyboard for the first time starts with the cover's on/off state.
 * Hot-seat saves get their sidecar as any save does (HotSeatPersistence.save
 * ends in writeSessionAtomically); hot-seat loads, the restore of the last
 * safe checkpoint included, come through GameSession.restoreHotSeatEnvelope.
 * A play-by-email game writes no sidecar next to its turn file, which
 * travels to the other players (and the save folder may be shared): each
 * seat that played on this computer is kept in the mod's own folder,
 * keyed by match and seat ({@code mods\rotp-access\pbem\<match>\<seat>.rotpa.json}),
 * and read back when a file of that match loads here.</p>
 */
final class ModState {
    static final String SIDECAR_SUFFIX = ".rotpa.json";
    private static final int FORMAT = 1;
    private static final int NO_PLAYER = Integer.MIN_VALUE;
    private static final int COVER = Integer.MIN_VALUE + 1; // the hot-seat cover: no seat's

    private static final class Player {
        boolean enabled = true;
        List<String> log = new ArrayList<String>();
        MapMemory map = new MapMemory();
        boolean seated; // was the current seat with the cover down, on this computer
    }

    private final EventLog events;
    private final Runnable onSeatChange;
    private final Map<Integer, Player> players = new LinkedHashMap<Integer, Player>();
    private Object galaxy; // identity of the game the state belongs to
    private int current = NO_PLAYER;

    ModState(EventLog events, Runnable onSeatChange) {
        this.events = events;
        this.onSeatChange = onSeatChange;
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
     * fresh, and a different player (or the hot-seat cover) swaps in that
     * player's state. A load's sidecar is applied after this, by {@link #loaded}.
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
        int id = g == null || g.player() == null ? NO_PLAYER
                : HotSeatScreen.covered() ? COVER : g.player().id;
        if (id != current) {
            Player carry = current == NO_PLAYER ? players.get(NO_PLAYER) : null;
            Player cover = current == COVER ? players.get(COVER) : null;
            boolean handoff = id != NO_PLAYER && current != NO_PLAYER;
            boolean known = players.containsKey(id);
            stash();
            current = id;
            Player next = player();
            if (carry != null && id != NO_PLAYER) {
                next.enabled = carry.enabled;
                if (next.log.isEmpty() && id != COVER) {
                    next.log = carry.log;
                }
            } else if (cover != null && !known) {
                next.enabled = cover.enabled; // a seat's first time at the keyboard
            }
            events.restore(next.log);
            if (handoff) {
                // To or from the cover: nothing more of the seat before is said.
                onSeatChange.run();
            }
        }
        if (id >= 0) {
            player().seated = true;
        }
    }

    // The live log back into the current player's state.
    private void stash() {
        Player p = players.get(current);
        if (p != null) {
            p.log = events.lines();
        }
    }

    // Saves seen in this drain of the game's events, written at its end.
    private final List<File> pendingSaves = new ArrayList<File>();

    /**
     * The game wrote a save; its sidecar is written once this drain of the
     * game's events is done ({@link #flushSaves}). A load saves the game it
     * loads before the load's own event arrives (a hot-seat load writes its
     * last safe checkpoint and the recent save as it opens): written at once,
     * those sidecars would hold the state of no game, over the sidecar the
     * load is about to read.
     */
    void saved(File save) {
        if (!pendingSaves.contains(save)) {
            pendingSaves.add(save);
        }
    }

    /** After each drain of the game's events: the sidecars of the saves it held. */
    void flushSaves() {
        if (pendingSaves.isEmpty()) {
            return;
        }
        List<File> saves = new ArrayList<File>(pendingSaves);
        pendingSaves.clear();
        for (File save : saves) {
            write(save);
        }
    }

    // The sidecar next to the save (play by email: each seat's own file).
    private void write(File save) {
        stash();
        PlayByEmail pbem = playByEmail();
        if (pbem != null) {
            savePlayByEmail(pbem);
            return;
        }
        Map<String, String> out = new LinkedHashMap<String, String>();
        List<String> ids = new ArrayList<String>();
        for (Map.Entry<Integer, Player> e : players.entrySet()) {
            if (e.getKey() < 0) {
                continue; // the front end's and the cover's state belong to no player
            }
            ids.add(String.valueOf(e.getKey()));
            write(out, e.getKey(), e.getValue());
        }
        write(new File(save.getPath() + SIDECAR_SUFFIX), out, ids);
        recycleOrphans(save.getParentFile());
        recycleOrphans(new File(GameSession.backupDir()));
    }

    private static void write(Map<String, String> out, int empire, Player p) {
        String id = String.valueOf(empire);
        out.put("p." + id + ".enabled", String.valueOf(p.enabled));
        out.put("p." + id + ".log.count", String.valueOf(p.log.size()));
        for (int i = 0; i < p.log.size(); i++) {
            out.put("p." + id + ".log." + i, p.log.get(i));
        }
        p.map.write(out, "p." + id + ".map.");
    }

    private static void write(File file, Map<String, String> players, List<String> ids) {
        Map<String, String> out = new LinkedHashMap<String, String>();
        out.put("format", String.valueOf(FORMAT));
        out.putAll(players);
        out.put("players", String.join(",", ids));
        File tmp = new File(file.getPath() + ".tmp");
        try {
            Files.createDirectories(file.getAbsoluteFile().getParentFile().toPath());
            Files.write(tmp.toPath(), FlatJson.write(out).getBytes(StandardCharsets.UTF_8));
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            ModLog.error("sidecar: writing " + file + " failed", e);
        }
    }

    private static Map<String, String> readFile(File file) {
        try {
            return FlatJson.parse(new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8));
        } catch (IOException | IllegalArgumentException e) {
            ModLog.error("sidecar: reading " + file + " failed; starting fresh", e);
            return null;
        }
    }

    private static Player read(Map<String, String> in, String id) {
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
        return p;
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

    /** The game loaded a save: restore its sidecar, if there is one (play by email: this computer's seats). */
    void loaded(File save) {
        tick(); // adopt the loaded game first, so the next poll keeps what is restored here
        PlayByEmail pbem = playByEmail();
        if (pbem != null) {
            loadPlayByEmail(pbem);
            return;
        }
        File sidecar = new File(save.getPath() + SIDECAR_SUFFIX);
        if (!sidecar.isFile()) {
            ModLog.info("sidecar: none for " + save.getName() + "; starting fresh");
            return;
        }
        Map<String, String> in = readFile(sidecar);
        if (in == null) {
            return;
        }
        String ids = in.get("players");
        if (ids == null || ids.isEmpty()) {
            return;
        }
        keepOnlyCover();
        for (String id : ids.split(",")) {
            players.put(Integer.parseInt(id), read(in, id));
        }
        events.restore(player().log);
        ModLog.info("sidecar: restored " + players.size() + " player(s) from " + sidecar.getName());
    }

    // A load replaces every seat's state; the cover's (the switch the hand-off is heard with) stays.
    private void keepOnlyCover() {
        Player cover = players.get(COVER);
        players.clear();
        if (cover != null) {
            players.put(COVER, cover);
        }
    }

    // ---- play by email: each seat's state stays on the computer it played on ----

    private static PlayByEmail playByEmail() {
        GameSession s = GameSession.instance();
        return s == null ? null : s.playByEmail();
    }

    /** A seat's own file: {@code <game folder>\mods\rotp-access\pbem\<match>\<seat>.rotpa.json}. */
    static File playByEmailFile(String match, String seat) {
        File dir = new File(new File(new File(new File(rotp.Rotp.jarPath(), "mods"), "rotp-access"), "pbem"),
                safe(match));
        return new File(dir, safe(seat) + SIDECAR_SUFFIX);
    }

    private static String safe(String s) {
        String t = s == null ? "" : s.replaceAll("[^A-Za-z0-9._-]", "_");
        return t.isEmpty() ? "_" : t;
    }

    // The seats that played on this computer (unlocked with their PIN), each in its own file.
    private void savePlayByEmail(PlayByEmail pbem) {
        HotSeatSetup setup = GameSession.instance().hotSeatSetup();
        if (setup == null) {
            ModLog.error("sidecar: a play-by-email game with no roster; nothing saved", null);
            return;
        }
        for (HotSeatSetup.Assignment human : setup.humans()) {
            Player p = players.get(human.empireId());
            if (p == null || !p.seated) {
                continue; // never at this computer's keyboard
            }
            Map<String, String> out = new LinkedHashMap<String, String>();
            write(out, human.empireId(), p);
            write(playByEmailFile(pbem.matchLabel(), human.playerId()), out,
                    Collections.singletonList(String.valueOf(human.empireId())));
        }
    }

    private void loadPlayByEmail(PlayByEmail pbem) {
        HotSeatSetup setup = GameSession.instance().hotSeatSetup();
        if (setup == null) {
            return;
        }
        keepOnlyCover();
        int found = 0;
        for (HotSeatSetup.Assignment human : setup.humans()) {
            File file = playByEmailFile(pbem.matchLabel(), human.playerId());
            Map<String, String> in = file.isFile() ? readFile(file) : null;
            if (in == null) {
                continue;
            }
            Player p = read(in, String.valueOf(human.empireId()));
            p.seated = true;
            players.put(human.empireId(), p);
            found++;
        }
        events.restore(player().log);
        ModLog.info("sidecar: play by email " + pbem.matchLabel() + ": " + found + " seat(s) of this computer restored");
    }

    private static int parse(String s) {
        try {
            return s == null ? 0 : Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
