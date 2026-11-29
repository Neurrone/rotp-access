package rotpa.module.extras;

import rotp.ui.game.AdvisorPanel;
import rotp.ui.game.IAdvisor;
import rotp.util.AdviceBox;
import rotp.model.IAdvice;
import rotpa.core.loc.Loc;
import rotpa.module.Speech;
import rotpa.module.game.GameControls;
import rotpa.module.game.Reflect;

/**
 * The game's on-demand advisor (AdvisorPanel; Ctrl+F1, or F1 when the
 * "show advisor" option is on, on the map, the design and the planets
 * screens): while it is on, it shows help for whatever is under the mouse.
 * The mod's focus moves the game's hover (the hover mirror), so the advisor
 * follows focus; this speaks what it shows: its welcome text when it comes
 * on, then each element's help as the hover reaches it, queued after the
 * focus readout. Its OK button (and the key that opened it) turns it off.
 */
final class AdvisorWatch {
    private boolean wasOn;
    private Object lastTarget;

    void tick() {
        boolean on = AdvisorPanel.isAdvising() && !Boolean.TRUE.equals(Reflect.get(IAdvisor.A, "isOnHold"));
        if (!on) {
            if (wasOn) {
                Speech.queue(Loc.get("ui", "advisor.off"));
            }
            wasOn = false;
            lastTarget = null;
            return;
        }
        IAdvice target = Reflect.get(IAdvisor.A, "target");
        if (!wasOn) {
            wasOn = true;
            lastTarget = target;
            say(IAdvisor.ADVISOR.helpText(null, null));
            return;
        }
        if (target == lastTarget) {
            return;
        }
        lastTarget = target;
        if (target == null) {
            return;
        }
        AdviceBox box = target.getBox();
        // AdvisorPanel.drawAdvice: the box's top-left advice (where it has one), then its help.
        AdviceBox exit = AdvisorPanel.getButtonBox();
        if (target == IAdvisor.EXIT_BOX || box == exit) {
            say(IAdvisor.ADVISOR.helpText(null, null));
            sayKey(exit == null ? null : exit.getTopLefteHelpKey());
            return;
        }
        if (box != null) {
            sayKey(box.getTopLefteHelpKey());
        }
        say(IAdvisor.ADVISOR.helpText(target, box));
    }

    private static void sayKey(String key) {
        if (key != null && !key.isEmpty()) {
            say(IAdvisor.ADVISOR.text(key));
        }
    }

    private static void say(String html) {
        String text = GameControls.clean(html).replaceAll("\\.\\s*\\.", ".");
        if (!text.isEmpty() && !"null".equals(text)) {
            Speech.queue(Loc.get("ui", "advisor.says", "text", text));
        }
    }
}
