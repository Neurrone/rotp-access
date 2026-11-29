package rotpa.module.game;

import java.util.HashSet;
import java.util.Set;

import rotpa.contracts.ModLog;
import rotpa.core.graph.NodeAnnouncement;
import rotpa.core.graph.NodeVtable;

/**
 * Home/End on a slider (keymap): its minimum / maximum, reached by the
 * slider's own large step (the game's own click or wheel path) repeated
 * until the control reads the same twice. Only for sliders with real ends:
 * a cyclic chooser (language, ship set, the design to build) would come
 * round again, so it never gets this.
 */
public final class Sliders {
    private Sliders() {
    }

    // More steps than any slider of the game has (the large step is a tenth
    // or more of the range on all but the history bar's 500-odd turns).
    private static final int MAX_STEPS = 1000;

    /** Gives a slider with ends Home/End: minimum / maximum. Returns vt. */
    public static NodeVtable withEnds(final NodeVtable vt) {
        vt.onExtreme = sign -> {
            if (vt.onAdjust == null) {
                return;
            }
            String last = text(vt);
            Set<String> seen = new HashSet<String>();
            seen.add(last);
            for (int i = 0; i < MAX_STEPS; i++) {
                vt.onAdjust.adjust(sign, true);
                String now = text(vt);
                if (now.equals(last)) {
                    return;
                }
                if (!seen.add(now)) {
                    ModLog.error("slider came round to a value it had shown (" + now + "); it has no ends", null);
                    return;
                }
                last = now;
            }
            ModLog.error("slider did not reach its end in " + MAX_STEPS + " steps (" + last + ")", null);
        };
        return vt;
    }

    // What the control reads now: its parts, as the readout would compose them.
    private static String text(NodeVtable vt) {
        StringBuilder sb = new StringBuilder();
        if (vt.announcements != null) {
            for (NodeAnnouncement a : vt.announcements) {
                String s = a.text == null ? null : a.text.get();
                if (s != null) {
                    sb.append(s).append('|');
                }
            }
        }
        if (vt.stateText != null) {
            sb.append(vt.stateText.get());
        }
        return sb.toString();
    }
}
