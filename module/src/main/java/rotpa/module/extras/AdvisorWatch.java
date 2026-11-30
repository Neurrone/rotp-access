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
public final class AdvisorWatch {
    // The player has the advisor switched on (AdvisorPanel.isAdvising).
    private boolean wasAdvising;
    // The game draws it now: its welcome has been said for this showing.
    private boolean shown;
    private Object lastTarget;

    void tick() {
        boolean advising = AdvisorPanel.isAdvising();
        if (!advising) {
            if (wasAdvising) {
                Speech.queue(Loc.get("ui", "advisor.off"));
            }
            wasAdvising = false;
            shown = false;
            lastTarget = null;
            return;
        }
        wasAdvising = true;
        // Said only while the game draws it (owner, 2026-11-30): never on a
        // screen it is not on (the main menu, the setup pages), on hold (a
        // panel left), or covered (the new game's story, a dialog). Its
        // welcome is read when it comes into view.
        if (!drawn()) {
            shown = false;
            lastTarget = null;
            return;
        }
        IAdvice target = Reflect.get(IAdvisor.A, "target");
        if (!shown) {
            shown = true;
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
        // A control's help is its tooltip: read when "Read tooltips
        // automatically" is on, always in the UI buffer (shownLines).
        if (!rotpa.core.nav.GraphNavigator.readTooltips.getAsBoolean()) {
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

    /**
     * The help the advisor draws now for the hovered element (its top-left
     * advice, then its help), as lines; empty while it is off, hidden or has
     * nothing hovered. The UI buffer adds them after the focused control's
     * own lines, so what the advisor says can be reviewed.
     */
    public static java.util.List<String> shownLines() {
        java.util.List<String> out = new java.util.ArrayList<String>();
        if (!AdvisorPanel.isAdvising() || !drawn()) {
            return out;
        }
        IAdvice target = Reflect.get(IAdvisor.A, "target");
        if (target == null) {
            return out;
        }
        AdviceBox box = target.getBox();
        AdviceBox exit = AdvisorPanel.getButtonBox();
        String key = target == IAdvisor.EXIT_BOX || box == exit ? (exit == null ? null : exit.getTopLefteHelpKey())
                : box == null ? null : box.getTopLefteHelpKey();
        if (key != null && !key.isEmpty()) {
            lines(IAdvisor.ADVISOR.text(key), out);
        }
        lines(target == IAdvisor.EXIT_BOX || box == exit ? IAdvisor.ADVISOR.helpText(null, null)
                : IAdvisor.ADVISOR.helpText(target, box), out);
        return out;
    }

    private static void lines(String html, java.util.List<String> out) {
        if (html == null) {
            return;
        }
        for (String line : rotpa.core.text.HtmlLines.lines(html)) {
            String t = GameControls.clean(line).trim();
            if (!t.isEmpty() && !"null".equals(t)) {
                out.add(t);
            }
        }
    }

    // AdvisorPanel.paintComponent / paintOverMap: not on hold, with an avatar,
    // on its screen (A.parent) while that screen shows with nothing over it.
    private static boolean drawn() {
        if (Boolean.TRUE.equals(Reflect.get(IAdvisor.A, "isOnHold"))
                || Reflect.get(IAdvisor.A, "avatarImg") == null) {
            return false;
        }
        Object parent = Reflect.get(IAdvisor.A, "parent");
        if (!(parent instanceof java.awt.Component) || !((java.awt.Component) parent).isShowing()) {
            return false;
        }
        rotp.ui.RotPUI ui = rotp.ui.RotPUI.instance();
        if (ui == null || ui.glassPane() != null) {
            return false;
        }
        return !(parent instanceof rotp.ui.BasePanel) || ((rotp.ui.BasePanel) parent).glassPane() == null;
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
