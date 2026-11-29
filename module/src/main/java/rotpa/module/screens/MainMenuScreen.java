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
            if (PaintedText.shown(t)) {
                b.addItem(ControlId.referenced(t, CompositeKey.of("main-menu", field)), PaintedText.text(t));
            }
        }
    }

    // The language flag (GameUI.languageBox): the game offers it only as a
    // list shown on hover, picked by mouse. Here Left and Right pick the
    // previous or next language through the game's own selectLanguage; the
    // mod's own words follow (Locales.tick). Focus shows the game's list.
    private static void language(GraphBuilder b, final BasePanel ui) {
        final java.awt.Rectangle box = rotpa.module.game.Reflect.get(ui, "languageBox");
        final rotp.util.LanguageManager lm = rotp.util.LanguageManager.current();
        if (box == null || lm == null) {
            return;
        }
        rotpa.core.graph.NodeVtable vt = new rotpa.core.graph.NodeVtable();
        vt.controlType = rotpa.core.graph.ControlTypes.SLIDER;
        Supplier<String> value = lm::selectedLanguageName;
        vt.announcements = java.util.Arrays.asList(
                rotpa.core.graph.NodeAnnouncement.kinded(() -> Loc.get("ui", "menu.language"),
                        rotpa.core.graph.AnnouncementKinds.LABEL),
                rotpa.core.graph.NodeAnnouncement.kinded(value, rotpa.core.graph.AnnouncementKinds.VALUE),
                rotpa.core.graph.NodeAnnouncement.kinded(() -> String.join(". ", languageHints()), Hints.KIND));
        vt.details = MainMenuScreen::languageHints;
        vt.onFocus = () -> {
            if (box.width > 0) {
                rotpa.module.game.Mouse.hover(ui, rotpa.module.game.Mouse.center(box));
            }
        };
        vt.onAdjust = (sign, large) -> {
            int n = lm.languageNames().size();
            int next = rotp.util.LanguageManager.selectedLanguage() + sign;
            if (next < 0 || next >= n) {
                return; // the edge: stateText re-reads the current one
            }
            rotpa.module.game.Reflect.call(ui, "selectLanguage", new Class<?>[] {int.class}, next);
        };
        vt.stateText = value;
        rotpa.module.game.Hotspot spot = new rotpa.module.game.Hotspot(ui, () -> box);
        // The list the game shows while the flag is hovered (GameLanguagePane.lang, one box a
        // language, in the pane's own coordinates): Left and Right pick from it.
        final java.awt.Component pane = rotpa.module.game.Reflect.get(ui, "languagePanel");
        final java.awt.Rectangle[] langs = pane == null ? null : rotpa.module.game.Reflect.get(pane, "lang");
        if (langs != null) {
            for (final java.awt.Rectangle r : langs) {
                spot = spot.with(() -> pane.isShowing() ? paneToPanel(pane, ui, r) : null);
            }
        }
        vt.hotspot = spot;
        b.addItem(ControlId.structural(CompositeKey.of("main-menu", "language")), vt);
    }

    // A rectangle of the language pane, in the menu panel's coordinates (the hotspot's owner).
    private static java.awt.Rectangle paneToPanel(java.awt.Component pane, java.awt.Component panel,
            java.awt.Rectangle r) {
        return javax.swing.SwingUtilities.convertRectangle(pane, new java.awt.Rectangle(r), panel);
    }

    private static List<String> languageHints() {
        return Hints.of().add("hint.arrows", Loc.get("ui", "menu.language_change")).lines();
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
}
