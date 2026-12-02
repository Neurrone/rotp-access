package rotpa.module.game;

import java.io.File;
import java.util.HashMap;
import java.util.Map;

import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.FloatControl;

import rotpa.contracts.ModLog;
import rotp.util.sound.SoundManager;

/**
 * The mod's sound cues: Tab going round the stops plays the menu click (the
 * game never plays it), as does a mid-turn prompt's Next or Previous going
 * round its systems (owner ruling 2026-12-01); a review-buffer line step at
 * the first or last line the miss click (owner ruling 2026-12-01; no setting
 * to turn them off). All follow the game's sound-effects setting and volume
 * and the mod's mute (which disables the game's sounds).
 *
 * <p>The menu click comes from the mod's own sounds folder (owner,
 * 2026-12-02): the game's click_menu.ogg decodes to no frames at all, so the
 * game's clip is silent. The folder is {@code <mod folder>\sounds}, beside the
 * agent jar (the host sets {@code rotpa.home}); a dev run points
 * {@code rotpa.sounds} at the repository's sounds folder. Without the file the
 * game's clip is played (and the miss logged).
 */
public final class Cues {
    private Cues() {
    }

    private static final Map<String, Clip> OWN = new HashMap<String, Clip>();

    public static void tabWrapped() {
        play("MenuClick", "click_menu.wav");
    }

    /** A paged prompt's Next past its last page (or Previous before its first), back round. */
    public static void pagesWrapped() {
        play("MenuClick", "click_menu.wav");
    }

    public static void bufferEdge() {
        play("MisClick", null);
    }

    /** The mod's sounds folder, or null when neither property names one. */
    static File folder() {
        String dir = System.getProperty("rotpa.sounds");
        if (dir != null && !dir.isEmpty()) {
            return new File(dir);
        }
        String home = System.getProperty("rotpa.home");
        return home == null || home.isEmpty() ? null : new File(home, "sounds");
    }

    private static void play(String clip, String ownFile) {
        try {
            SoundManager sound = SoundManager.current();
            boolean on = sound.playSounds();
            if (ownFile != null && playOwn(ownFile, on)) {
                return;
            }
            sound.playAudioClip(clip);
            ModLog.info("cue " + clip + (on ? " played" : " not played: game sound off or muted"));
        } catch (RuntimeException e) {
            ModLog.error("cue " + clip + " failed", e);
        }
    }

    // The mod's own copy, at the game's sound-effects volume (as SoundManager's
    // Sound.masterVolume: soundLevel / 10, clip gain 100). False when it is missing.
    private static boolean playOwn(String name, boolean on) {
        File f = folder() == null ? null : new File(folder(), name);
        if (f == null || !f.isFile()) {
            ModLog.error("cue file missing: " + (f == null ? name + " (no sounds folder)" : f.getPath())
                    + "; playing the game's clip", null);
            return false;
        }
        if (!on) {
            ModLog.info("cue " + name + " not played: game sound off or muted");
            return true;
        }
        try {
            Clip c;
            synchronized (OWN) {
                c = OWN.get(f.getPath());
                if (c == null) {
                    AudioInputStream in = AudioSystem.getAudioInputStream(f);
                    c = AudioSystem.getClip();
                    c.open(in);
                    in.close();
                    OWN.put(f.getPath(), c);
                }
            }
            float volume = Math.min(1f, SoundManager.soundLevel() / 10f);
            if (c.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
                FloatControl gain = (FloatControl) c.getControl(FloatControl.Type.MASTER_GAIN);
                float db = volume <= 0 ? gain.getMinimum() : 20f * (float) Math.log10(volume);
                gain.setValue(Math.max(gain.getMinimum(), Math.min(gain.getMaximum(), db)));
            }
            c.stop();
            c.setFramePosition(0);
            c.start();
            ModLog.info("cue " + name + " played (mod's copy, " + c.getFrameLength() + " frames)");
        } catch (Exception e) {
            ModLog.error("cue " + name + " failed", e);
        }
        return true;
    }
}
