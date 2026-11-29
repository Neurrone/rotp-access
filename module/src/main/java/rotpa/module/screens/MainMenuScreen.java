package rotpa.module.screens;

import java.util.List;
import java.util.function.Supplier;

import rotp.ui.BasePanel;
import rotp.ui.BaseText;
import rotp.ui.game.GameUI;
import rotpa.core.graph.CompositeKey;
import rotpa.core.graph.ControlId;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.loc.Loc;
import rotpa.module.game.GameText;
import rotpa.module.game.Hints;
import rotpa.module.game.PaintedText;

/**
 * The main menu (GameUI): its entries in the order the game draws them, each
 * the game's own painted text, clicked where the game drew it. Which entries
 * exist is the game's paint decision (a game that can be restarted shows only
 * Settings and Restart), read from what the last paint drew. The other
 * controls follow: window size, the version and update links, the discussion
 * link.
 */
public final class MainMenuScreen extends GameScreen {
    // GameUI's painted entries, by field name, in drawing order.
    private static final String[] MENU = {
            "continueText", "newGameText", "loadGameText", "saveGameText", "settingsText", "manualText",
            "exitText", "restartText"};
    private static final String[] OTHER = {
            "shrinkText", "enlargeText", "versionText", "lastVersionText", "lastVerJarText", "lastVerMiniText",
            "lastVerExeText", "newVersionText", "discussText"};

    // The credits the game draws in the corner (disabled text: read, not clicked).
    private static final String[] CREDITS = {
            "developerText", "artistText", "graphicDsnrText", "writerText", "soundText", "translatorText",
            "slideshowText"};

    public MainMenuScreen() {
        super(GameUI.class);
    }

    @Override
    public String key() {
        return "main-menu";
    }

    @Override
    public String screenName() {
        return Loc.get("ui", "screen.main_menu");
    }

    @Override
    public void build(GraphBuilder b) {
        BasePanel ui = panel();
        b.beginStop("menu");
        // In the order drawn, top to bottom (the restart-only menu draws
        // Restart above Settings).
        List<String> menu = new java.util.ArrayList<String>(java.util.Arrays.asList(MENU));
        menu.sort(java.util.Comparator.comparingInt(f -> {
            BaseText t = rotpa.module.game.Reflect.get(ui, f);
            return t == null ? Integer.MAX_VALUE : t.y();
        }));
        for (String field : menu) {
            add(b, ui, field);
        }
        b.beginStop("other");
        for (String field : OTHER) {
            add(b, ui, field);
        }
        language(b, ui);
        b.beginStop("credits");
        for (String field : CREDITS) {
            BaseText t = rotpa.module.game.Reflect.get(ui, field);
            // The illustrator of the slideshow's picture is drawn only while the menu fades for the slideshow.
            if ("slideshowText".equals(field) && !slideshowShown(ui)) {
                continue;
            }
            if (PaintedText.shown(t)) {
                b.addItem(ControlId.referenced(t, CompositeKey.of("main-menu", field)), PaintedText.text(t));
            }
        }
    }

    // GameUI.paintComponent draws slideshowText while the menu text fades (slideshowFade < 1) or is hidden.
    private static boolean slideshowShown(BasePanel ui) {
        Object fade = rotpa.module.game.Reflect.get(ui, "slideshowFade");
        Object hide = rotpa.module.game.Reflect.get(ui, "hideText");
        return Boolean.TRUE.equals(hide) || fade instanceof Number && ((Number) fade).floatValue() < 1;
    }

    // The language flag (GameUI.languageBox): hovering it shows the game's
    // list of languages (GameLanguagePane, one box a language), and a click
    // on one picks it. Here: a "Language" group with one choice per
    // language, the current one selected. Focus on a choice hovers the flag
    // (the list opens) and then that language; Enter clicks it, as the mouse
    // does. Leaving the group moves the hover off the list, which closes it.
    private static void language(GraphBuilder b, final BasePanel ui) {
        final java.awt.Rectangle box = rotpa.module.game.Reflect.get(ui, "languageBox");
        final rotp.util.LanguageManager lm = rotp.util.LanguageManager.current();
        final java.awt.Component pane = rotpa.module.game.Reflect.get(ui, "languagePanel");
        final java.awt.Rectangle[] langs = pane == null ? null : rotpa.module.game.Reflect.get(pane, "lang");
        if (box == null || box.width <= 0 || lm == null || langs == null) {
            return;
        }
        int n = Math.min(langs.length, lm.languageNames().size());
        b.pushContext(Loc.get("ui", "menu.language"));
        for (int i = 0; i < n; i++) {
            final int lang = i;
            final java.awt.Rectangle r = langs[i];
            rotpa.core.graph.NodeVtable vt = new rotpa.core.graph.NodeVtable();
            vt.controlType = rotpa.core.graph.ControlTypes.BUTTON;
            vt.announcements = java.util.Arrays.asList(
                    rotpa.core.graph.NodeAnnouncement.kinded(() -> lm.languageNames().get(lang),
                            rotpa.core.graph.AnnouncementKinds.LABEL),
                    new rotpa.core.graph.NodeAnnouncement(() -> rotp.util.LanguageManager.selectedLanguage() == lang
                            ? Loc.get("ui", "state.selected") : null, true,
                            rotpa.core.graph.AnnouncementKinds.SELECTED));
            vt.searchText = () -> lm.languageNames().get(lang);
            vt.onFocus = () -> {
                rotpa.module.game.Mouse.hover(ui, rotpa.module.game.Mouse.center(box));
                if (pane.isShowing()) {
                    rotpa.module.game.Mouse.hover(pane, rotpa.module.game.Mouse.center(r));
                }
            };
            vt.onClick = (button, mods) -> {
                rotpa.module.game.Mouse.hover(ui, rotpa.module.game.Mouse.center(box));
                if (!pane.isShowing()) {
                    rotpa.contracts.ModLog.error("language: the game's list did not open on the flag", null);
                    rotpa.module.Speech.say(Loc.get("ui", "state.unavailable"));
                    return;
                }
                rotpa.module.game.Modifiers.around(mods,
                        () -> rotpa.module.game.Mouse.click(pane, rotpa.module.game.Mouse.center(r), button, mods));
            };
            // Its line in the list while the list is open, and the flag that opens it.
            vt.hotspot = new rotpa.module.game.Hotspot(ui,
                    () -> pane.isShowing() ? paneToPanel(pane, ui, r) : box).with(() -> box);
            b.addItem(ControlId.structural(CompositeKey.of("main-menu", "language", lang)), vt);
        }
        b.popContext();
    }

    // A rectangle of the language pane, in the menu panel's coordinates (the hotspot's owner).
    private static java.awt.Rectangle paneToPanel(java.awt.Component pane, java.awt.Component panel,
            java.awt.Rectangle r) {
        return javax.swing.SwingUtilities.convertRectangle(pane, new java.awt.Rectangle(r), panel);
    }


    private static void add(GraphBuilder b, final BasePanel ui, String field) {
        final BaseText t = rotpa.module.game.Reflect.get(ui, field);
        if (!PaintedText.shown(t)) {
            return;
        }
        rotpa.core.graph.NodeVtable vt = PaintedText.button(t, ui, hints(field));
        if ("shrinkText".equals(field) || "enlargeText".equals(field)) {
            // The window size the game shows beside them while either is hovered (winSizeText).
            vt.announcements = new java.util.ArrayList<rotpa.core.graph.NodeAnnouncement>(vt.announcements);
            vt.announcements.add(new rotpa.core.graph.NodeAnnouncement(
                    () -> rotpa.module.game.GameText.t("GAME_WINDOW_SIZE",
                            String.valueOf(rotp.ui.UserPreferences.screenSizePct())),
                    true, rotpa.core.graph.AnnouncementKinds.VALUE));
            final BaseText size = rotpa.module.game.Reflect.get(ui, "winSizeText");
            if (vt.hotspot instanceof rotpa.module.game.Hotspot && size != null) {
                vt.hotspot = ((rotpa.module.game.Hotspot) vt.hotspot).with(() -> size.bounds());
            }
        }
        if (INFO.containsKey(field)) {
            // The info box the game draws over it while it is hovered (GameUI.paintComponent, drawInfo).
            vt.tooltip = () -> ui.isShowing() && rotpa.module.game.Reflect.get(ui, "hoverBox") == t
                    ? info(ui, field) : new java.util.ArrayList<String>();
        }
        b.addItem(ControlId.referenced(t, CompositeKey.of("main-menu", field)), vt);
    }

    // The links with a hover info box, and the label of that box (null: the version's own).
    private static final java.util.Map<String, String> INFO = new java.util.HashMap<String, String>();
    static {
        INFO.put("versionText", null);
        INFO.put("lastVersionText", "GAME_MENU_LAST_VERSION");
        INFO.put("lastVerJarText", "GAME_MENU_JAR_DESC");
        INFO.put("lastVerMiniText", "GAME_MENU_MINI_JAR_DESC");
        INFO.put("lastVerExeText", "GAME_MENU_ZIP_DESC");
        INFO.put("newVersionText", "GAME_MENU_NEWER_VERSION");
    }

    // The text of the info box the game draws over a hovered link, as GameUI composes it.
    private static List<String> info(BasePanel ui, String field) {
        String key = INFO.get(field);
        String text;
        if (key == null) {
            text = GameText.t("GAME_MENU_GITHUB_REPOSITORY", rotp.Rotp.repName) + "<br>"
                    + GameText.t("GAME_MENU_CHECK_FOR_UPDATE");
            if (Boolean.TRUE.equals(rotpa.module.game.Reflect.get(ui, "checkedForUpdate"))) {
                text += "<br>" + GameText.t(Boolean.TRUE.equals(rotpa.module.game.Reflect.get(ui,
                        "showLastUpdatedLink")) ? "GAME_MENU_GOT_NEW_VERSION" : "GAME_MENU_NO_NEW_VERSION");
            }
        } else {
            Object git = rotpa.module.game.Reflect.get(ui,
                    "newVersionText".equals(field) ? "gitInfoNew" : "gitInfoLast");
            String repo = git == null ? null : rotpa.module.game.Reflect.call(git, "githubRepo");
            if (repo == null) {
                return new java.util.ArrayList<String>();
            }
            text = GameText.t(key, repo);
        }
        return rotpa.core.text.HtmlLines.lines(text);
    }

    // Ctrl+click is each entry's alternative (GameUI.mouseReleased), named by
    // the label the game shows while Ctrl is held (GameUI.updateTextValues).
    private static Supplier<List<String>> hints(String field) {
        final String ctrlLabel;
        switch (field) {
            case "continueText":
                ctrlLabel = "GAME_MENU_REPLAY_LAST_TURN";
                break;
            case "newGameText":
                ctrlLabel = "GAME_MENU_NEW_GAME_NEW_DICE";
                break;
            case "loadGameText":
                ctrlLabel = "GAME_MENU_LOAD_OPTIONS";
                break;
            case "saveGameText":
                ctrlLabel = "GAME_MENU_SAVE_OPTIONS";
                break;
            default:
                return null;
        }
        return () -> Hints.of().add("hint.ctrl_enter", GameText.t(ctrlLabel)).lines();
    }

    /** The game's own hot keys here, in its words (SETUP_GAME_HELP_HK, its Shift+F1 list); F1 is the mod's key help. */
    @Override
    public java.util.List<rotpa.core.nav.KeyOffer> keys() {
        return rotpa.module.game.HelpHotkeys.offers("SETUP_GAME_HELP_HK", "main-menu.game", rotpa.module.game.HelpHotkeys::modHelpKey);
    }
}
