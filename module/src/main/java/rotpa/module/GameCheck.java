package rotpa.module;

import java.io.InputStream;
import java.util.Properties;

import rotpa.contracts.ModLog;
import rotpa.core.loc.Loc;

/**
 * The game release check: the mod is tested with one Fusion release
 * (gradle.properties testedGame), and Fusion releases every few days, each
 * able to change the screens the mod reads. When the running game is another
 * release, the player hears it once at startup and the log says so: what
 * breaks afterwards is then not a mystery.
 */
final class GameCheck {
    private GameCheck() {
    }

    /** The release the mod is tested with, e.g. "Fusion-2026-11-28". */
    static String tested() {
        Properties p = new Properties();
        try (InputStream in = GameCheck.class.getResourceAsStream("/rotpa/tested-game.properties")) {
            if (in == null) {
                throw new IllegalStateException("module jar carries no rotpa/tested-game.properties");
            }
            p.load(in);
        } catch (java.io.IOException e) {
            throw new IllegalStateException("reading rotpa/tested-game.properties failed", e);
        }
        String v = p.getProperty("game");
        if (v == null || v.trim().isEmpty() || v.contains("${")) {
            throw new IllegalStateException("rotpa/tested-game.properties names no game release");
        }
        return v.trim();
    }

    /** The warning for this game, or null when it is the tested release. */
    static String warning() {
        String running = rotp.Rotp.releaseId;
        String tested = tested();
        ModLog.info("game " + running + ", mod tested with " + tested);
        if (tested.equals(running)) {
            return null;
        }
        ModLog.error("the game is " + running + ", but this ROTP Access release is tested with " + tested
                + "; screens the game changed may not read correctly", null);
        return Loc.get("ui", "game_version.other", "tested", words(tested), "running", words(running));
    }

    // "Fusion-2026-11-28" spoken as "Fusion 2026-11-28".
    private static String words(String release) {
        return release == null ? "" : release.replaceFirst("^Fusion-", "Fusion ");
    }
}
