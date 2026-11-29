package rotpa.module.screens;

import java.awt.Window;

/**
 * A screen that reads a window of its own (the game's list and text dialogs,
 * option boxes, file choosers), not the game's main window. While it is the
 * top screen, keys pressed in the window it claims are the mod's, as keys in
 * the main window are; keys in any other separate window stay that window's.
 */
public interface WindowScreen {
    boolean claims(Window w);
}
