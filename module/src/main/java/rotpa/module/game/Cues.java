package rotpa.module.game;

import rotpa.contracts.ModLog;
import rotp.util.sound.SoundManager;

/**
 * The mod's sound cues, played with the game's own clips through its
 * SoundManager, so they follow the game's sound-effects setting and the
 * mod's mute (which disables the game's sounds): Tab going round the stops
 * plays the menu click (the game never plays it), as does a mid-turn prompt's
 * Next or Previous going round its systems (owner ruling 2026-12-01), a review-buffer line step
 * at the first or last line the miss click (owner ruling 2026-12-01; no
 * setting to turn them off).
 */
public final class Cues {
    private Cues() {
    }

    public static void tabWrapped() {
        play("MenuClick");
    }

    /** A paged prompt's Next past its last page (or Previous before its first), back round. */
    public static void pagesWrapped() {
        play("MenuClick");
    }

    public static void bufferEdge() {
        play("MisClick");
    }

    private static void play(String clip) {
        try {
            SoundManager sound = SoundManager.current();
            boolean on = sound.playSounds();
            sound.playAudioClip(clip);
            ModLog.info("cue " + clip + (on ? " played" : " not played: game sound off or muted"));
        } catch (RuntimeException e) {
            ModLog.error("cue " + clip + " failed", e);
        }
    }
}
