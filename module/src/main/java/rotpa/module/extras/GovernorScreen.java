package rotpa.module.extras;

import java.awt.Container;
import java.awt.Frame;
import java.awt.KeyboardFocusManager;
import java.awt.Window;
import java.awt.event.WindowEvent;

import javax.swing.JFrame;
import javax.swing.JPanel;

import rotpa.core.graph.GraphBuilder;
import rotpa.core.loc.Loc;
import rotpa.core.nav.AccessScreen;
import rotpa.core.nav.GraphNavigator;
import rotpa.module.screens.WindowScreen;

/**
 * The governor's options (GovernorFrame, a window of its own holding a
 * GovernorOptionsPanel), from the colony spending panel's governor options
 * button. Real Swing controls, read through {@link SwingNodes}: each titled
 * panel is a section (transports, stargates, fleets, colonies, intelligence,
 * appearance), its check boxes, radio buttons and spinners (each named by
 * the label beside it, its tooltip in the review buffer), then the window's
 * own buttons (All governors on/off, Completionist, Fine tuning, Auto apply,
 * Apply, OK, Cancel). While the window has the keyboard its keys are the
 * mod's, as for the game's other windows; Escape closes it as its close box
 * does (the game hides it).
 */
final class GovernorScreen extends AccessScreen implements WindowScreen {
    private final SwingNodes swing;

    GovernorScreen(GraphNavigator nav) {
        this.swing = new SwingNodes(nav);
        this.nav = nav;
    }

    private final GraphNavigator nav;
    // The governor panel's field holding the control that had focus when
    // a restyle ("% Size", "% Bright") took the keyboard away, or null.
    private String returnField;
    private long returnAt;
    private JFrame lastFrame;

    // The name of the GovernorOptionsPanel field holding this component (null if none).
    private static String fieldOf(JFrame f, Object component) {
        if (component == null) {
            return null;
        }
        Object panel = panel(f);
        for (Class<?> c = panel == null ? null : panel.getClass(); c != null && c != Object.class;
                c = c.getSuperclass()) {
            for (java.lang.reflect.Field fl : c.getDeclaredFields()) {
                if (java.awt.Component.class.isAssignableFrom(fl.getType())
                        && rotpa.module.game.Reflect.get(panel, fl.getName()) == component) {
                    return fl.getName();
                }
            }
        }
        return null;
    }

    private static Object panel(JFrame f) {
        return f == null ? null : find(f.getContentPane());
    }

    private static java.awt.Component find(java.awt.Component c) {
        if (c.getClass().getName().equals("rotp.ui.main.GovernorOptionsPanel")) {
            return c;
        }
        if (c instanceof Container) {
            for (java.awt.Component child : ((Container) c).getComponents()) {
                java.awt.Component hit = find(child);
                if (hit != null) {
                    return hit;
                }
            }
        }
        return null;
    }

    // The frame that is showing, whatever has the keyboard.
    private static JFrame showing() {
        for (Frame f : Frame.getFrames()) {
            if (f instanceof JFrame && f.isShowing() && f.getClass().getName().equals("rotp.ui.main.GovernorFrame")) {
                return (JFrame) f;
            }
        }
        return null;
    }

    @Override
    public String key() {
        return "governor";
    }

    @Override
    public int layer() {
        return 90; // over the main window's screens, under the game's modal dialogs
    }

    /** The governor's window, when it shows and has the keyboard (or no window has it). */
    static JFrame frame() {
        Window focused = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusedWindow();
        for (Frame f : Frame.getFrames()) {
            if (f instanceof JFrame && f.isShowing() && f.getClass().getName().equals("rotp.ui.main.GovernorFrame")
                    && (focused == null || focused == f)) {
                return (JFrame) f;
            }
        }
        return null;
    }

    @Override
    public boolean claims(Window w) {
        return w != null && w == frame();
    }

    @Override
    public boolean isActive() {
        boolean on = frame() != null;
        if (!on && wasOpen && nav.screen() == this) {
            // Gone or lost the keyboard: remember the control, for a restyle
            // ("% Size", "% Bright": GovernorOptionsPanel.resetPanel hides and
            // reshows the window), which brings it back within a moment.
            rotpa.core.graph.ControlId id = nav.focusedId();
            returnField = fieldOf(lastFrame, id == null ? null : id.reference);
            returnAt = System.currentTimeMillis();
        }
        if (on) {
            lastFrame = frame();
        }
        if (!on) {
            swing.forget();
            if (wasOpen && !anyShowing()) {
                // Closed (OK, Cancel, its close box): the keyboard goes back to the game's window.
                rotp.Rotp.getFrame().toFront();
                rotp.ui.RotPUI.instance().requestFocusInWindow();
            }
        }
        wasOpen = on;
        return on;
    }

    private boolean wasOpen;

    private static boolean anyShowing() {
        for (Frame f : Frame.getFrames()) {
            if (f.isShowing() && f.getClass().getName().equals("rotp.ui.main.GovernorFrame")) {
                return true;
            }
        }
        return false;
    }

    @Override
    public Object occasion() {
        return frame();
    }

    @Override
    public String screenName() {
        return Loc.get("ui", "governor.title");
    }

    @Override
    public boolean holdsNavKeys() {
        return true;
    }

    @Override
    public boolean onCancel() {
        JFrame f = frame();
        if (f == null) {
            return false;
        }
        f.dispatchEvent(new WindowEvent(f, WindowEvent.WINDOW_CLOSING));
        return true;
    }

    @Override
    public void build(GraphBuilder b) {
        JFrame f = frame();
        if (f == null) {
            return;
        }
        Container content = f.getContentPane();
        if (returnField != null && System.currentTimeMillis() - returnAt < 3000) {
            // Back after a restyle: focus the same control (the panel may have rebuilt it).
            Object c = rotpa.module.game.Reflect.get(panel(f), returnField);
            if (c != null) {
                b.setStart(SwingNodes.id((java.awt.Component) c));
            }
        }
        returnField = null;
        b.beginStop("governor");
        swing.walk(content, b, null, c -> c instanceof JPanel && SwingNodes.title(c) != null, true);
    }
}
