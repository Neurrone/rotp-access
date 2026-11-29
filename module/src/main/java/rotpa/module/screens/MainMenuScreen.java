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

    private final rotpa.module.game.Dropdown languages;

    public MainMenuScreen(rotpa.core.nav.GraphNavigator nav) {
        super(GameUI.class);
        languages = new rotpa.module.game.Dropdown(nav,
                ControlId.structural(CompositeKey.of("main-menu", "language")));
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
            if (PaintedText.shown(t)) {
                b.addItem(ControlId.referenced(t, CompositeKey.of("main-menu", field)), PaintedText.text(t));
            }
        }
    }

    // The language flag (GameUI.languageBox): hovering it shows the game's
    // list of languages (GameLanguagePane, one box a language), and a click
    // on one picks it. Here a dropdown (owner ruling): opening it hovers the
    // flag, so the game's list shows; each choice hovers its line; Enter
    // clicks it, as the mouse does; closing it takes the mouse off the list,
    // which hides it again.
    private void language(GraphBuilder b, final BasePanel ui) {
        final java.awt.Rectangle box = rotpa.module.game.Reflect.get(ui, "languageBox");
        final rotp.util.LanguageManager lm = rotp.util.LanguageManager.current();
        final java.awt.Component pane = rotpa.module.game.Reflect.get(ui, "languagePanel");
        final java.awt.Rectangle[] langs = pane == null ? null : rotpa.module.game.Reflect.get(pane, "lang");
        if (box == null || box.width <= 0 || lm == null || langs == null) {
            return;
        }
        final Runnable showList = () -> rotpa.module.game.Mouse.hover(ui, rotpa.module.game.Mouse.center(box));
        final Runnable hideList = () -> {
            if (pane.isShowing()) {
                pane.dispatchEvent(new java.awt.event.MouseEvent(pane, java.awt.event.MouseEvent.MOUSE_EXITED,
                        System.currentTimeMillis(), 0, -1, -1, 0, false, java.awt.event.MouseEvent.NOBUTTON));
            }
        };
        int n = Math.min(langs.length, lm.languageNames().size());
        List<rotpa.module.game.Dropdown.Option> options = new java.util.ArrayList<rotpa.module.game.Dropdown.Option>();
        for (int i = 0; i < n; i++) {
            final int lang = i;
            final java.awt.Rectangle r = langs[i];
            options.add(new rotpa.module.game.Dropdown.Option(
                    ControlId.structural(CompositeKey.of("main-menu", "language", lang)),
                    () -> lm.languageNames().get(lang),
                    () -> rotp.util.LanguageManager.selectedLanguage() == lang,
                    (button, mods) -> {
                        showList.run();
                        if (!pane.isShowing()) {
                            rotpa.contracts.ModLog.error("language: the game's list did not open on the flag", null);
                            rotpa.module.Speech.say(Loc.get("ui", "state.unavailable"));
                            return;
                        }
                        rotpa.module.game.Modifiers.around(mods, () -> rotpa.module.game.Mouse.click(pane,
                                rotpa.module.game.Mouse.center(r), button, mods));
                    },
                    () -> {
                        showList.run();
                        if (pane.isShowing()) {
                            rotpa.module.game.Mouse.hover(pane, rotpa.module.game.Mouse.center(r));
                        }
                    },
                    new rotpa.module.game.Hotspot(ui, () -> pane.isShowing() ? paneToPanel(pane, ui, r) : box)
                            .with(() -> box)));
        }
        languages.build(b, () -> Loc.get("ui", "menu.language"), lm::selectedLanguageName,
                new rotpa.module.game.Hotspot(ui, () -> box), hideList, showList, hideList, options);
    }

    // A rectangle of the language pane, in the menu panel's coordinates (the hotspot's owner).
    private static java.awt.Rectangle paneToPanel(java.awt.Component pane, java.awt.Component panel,
            java.awt.Rectangle r) {
        return javax.swing.SwingUtilities.convertRectangle(pane, new java.awt.Rectangle(r), panel);
    }


    private static void add(GraphBuilder b, BasePanel ui, String field) {
        BaseText t = rotpa.module.game.Reflect.get(ui, field);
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
        b.addItem(ControlId.referenced(t, CompositeKey.of("main-menu", field)), vt);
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

    /** Escape closes an open dropdown; otherwise it is the game's. */
    @Override
    public boolean onCancel() {
        return languages.cancel();
    }
}
