package rotpa.module.game;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import rotp.ui.game.BaseModPanel;
import rotpa.contracts.ModLog;

/**
 * The game's Guide switch (IMainOptions.showGuide, the Guide button and G):
 * the game draws a control's hover help (its guide popup) only while it is
 * on (BaseModPanel.loadGuide/showGuide, GuideUI.popGuide), or while a list
 * dialog shows its own guide (BaseModPanel.dialGuide). A tooltip that stands
 * for that popup is read only then, so the mod says nothing the game does not
 * draw.
 */
public final class Guide {
    private Guide() {
    }

    /** Whether the game draws hover guides now. */
    public static boolean on() {
        try {
            return BaseModPanel.showGuide() || BaseModPanel.dialGuide;
        } catch (RuntimeException e) {
            ModLog.error("guide: reading the game's Guide switch failed", e);
            return false;
        }
    }

    /** Whether a list dialog shows its rows' guide (ListDialogUI: its Guide button, on at opening while the Guide is on). */
    public static boolean dialogOn() {
        return BaseModPanel.dialGuide;
    }

    /**
     * The text of the guide popup the game draws now over a Swing control
     * (GuideUI, the R-components' popGuide), as lines; none while it is not
     * shown. Read from the popup itself, so it is exactly what is drawn.
     */
    public static List<String> popupLines() {
        try {
            rotp.ui.game.GuideUI g = rotp.ui.game.GuideUI.instance;
            if (g == null || !g.isShowing() || !BaseModPanel.showGuide()) {
                return new ArrayList<String>();
            }
            Object data = Reflect.get(g, "guideData");
            if (data == null || Reflect.get(data, "sourceBox") == null) {
                return new ArrayList<String>();
            }
            return documentLines(Reflect.get(data, "guideBox"));
        } catch (RuntimeException e) {
            ModLog.error("guide: reading the game's guide popup failed", e);
            return new ArrayList<String>();
        }
    }

    /**
     * The description line the game shows for the hovered control in a
     * screen's description pane (GuideUI.IGuide.descriptionPane: the DNA
     * workshop's bottom line), as lines; none while that pane is not in use.
     */
    public static List<String> descriptionPaneLines() {
        try {
            rotp.ui.game.GuideUI.IGuide.DescriptionPane pane = rotp.ui.game.GuideUI.IGuide.descriptionPane;
            if (pane == null || !pane.isActive() || !pane.isShowing()) {
                return new ArrayList<String>();
            }
            return documentLines(pane.descriptionBox);
        } catch (RuntimeException e) {
            ModLog.error("guide: reading the description pane failed", e);
            return new ArrayList<String>();
        }
    }

    // A text pane's rendered text (its document, not its HTML source, whose writer wraps lines), line by line.
    private static List<String> documentLines(Object pane) {
        List<String> out = new ArrayList<String>();
        if (!(pane instanceof javax.swing.text.JTextComponent)) {
            return out;
        }
        javax.swing.text.Document doc = ((javax.swing.text.JTextComponent) pane).getDocument();
        StringBuilder text = new StringBuilder();
        try {
            leaves(doc.getDefaultRootElement(), doc, text);
        } catch (javax.swing.text.BadLocationException e) {
            ModLog.error("guide: reading a text pane failed", e);
            return out;
        }
        for (String line : text.toString().split("\n")) {
            String t = SPACES.matcher(line).replaceAll(" ").trim();
            if (!t.isEmpty()) {
                out.add(t);
            }
        }
        return out;
    }

    // The document's text in order, a line break where the HTML has a <br> (its text there is a space).
    private static void leaves(javax.swing.text.Element e, javax.swing.text.Document doc, StringBuilder out)
            throws javax.swing.text.BadLocationException {
        if (e.isLeaf()) {
            Object name = e.getAttributes().getAttribute(javax.swing.text.StyleConstants.NameAttribute);
            if (name == javax.swing.text.html.HTML.Tag.BR) {
                out.append('\n');
                return;
            }
            out.append(doc.getText(e.getStartOffset(), e.getEndOffset() - e.getStartOffset()));
            return;
        }
        for (int i = 0; i < e.getElementCount(); i++) {
            leaves(e.getElement(i), doc, out);
        }
    }

    // Plain and typographic spaces (the guides use en and em spaces as gaps).
    private static final java.util.regex.Pattern SPACES = java.util.regex.Pattern.compile("[\\s\\u00A0\\u2000-\\u200B]+");

    /** lines while the game draws the guide, else none. */
    public static Supplier<List<String>> gated(final Supplier<List<String>> lines) {
        return () -> on() ? lines.get() : new ArrayList<String>();
    }
}
