package rotpa.module.screens;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;

import rotp.ui.BasePanel;
import rotp.ui.ErrorDialogPanel;
import rotp.ui.ErrorUI;
import rotp.ui.RotPUI;
import rotp.ui.main.MainUI;
import rotp.ui.main.overlay.IMapOverlay;
import rotp.ui.main.overlay.MapOverlayAutosaveFailed;
import rotp.ui.main.overlay.MapOverlayJava32Bit;
import rotp.ui.main.overlay.MapOverlayMemoryLow;
import rotpa.core.graph.AnnouncementKinds;
import rotpa.core.graph.CompositeKey;
import rotpa.core.graph.ControlId;
import rotpa.core.graph.ControlTypes;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.graph.NodeAnnouncement;
import rotpa.core.graph.NodeVtable;
import rotpa.core.loc.Loc;
import rotpa.core.nav.AccessScreen;
import rotpa.module.game.GameText;
import rotpa.module.game.Reflect;

/**
 * The game's error and warning screens: each one's message as the game
 * shows it, a line per control, and its way out.
 * <ul>
 * <li>{@link Report}: the error page (ErrorUI), the report the game writes
 * to ERROR_REPORT (ErrorUI.textForReport), back to the main menu.</li>
 * <li>{@link Dialog}: the error box (ErrorDialogPanel glass pane), OK.</li>
 * <li>{@link MapWarning}: the map's memory-low, 32-bit Java and
 * autosave-failed overlays, with their buttons.</li>
 * </ul>
 */
public final class ErrorScreens {
    private ErrorScreens() {
    }

    static NodeVtable line(final String text) {
        NodeVtable vt = new NodeVtable();
        vt.controlType = ControlTypes.TEXT;
        vt.announcements = Arrays.asList(NodeAnnouncement.kinded(() -> text, AnnouncementKinds.LABEL));
        return vt;
    }

    static NodeVtable button(Supplier<String> label, Runnable action) {
        return LoadGameScreen.button(label, action);
    }

    /** The error page (ErrorUI): the report the game writes, then back to the main menu. */
    public static final class Report extends GameScreen {
        public Report() {
            super(ErrorUI.class);
        }

        @Override
        public String key() {
            return "error-report";
        }

        @Override
        public String screenName() {
            List<String> lines = lines((ErrorUI) panel());
            return lines.isEmpty() ? Loc.get("ui", "error.title") : lines.get(0);
        }

        private static List<String> lines(ErrorUI ui) {
            String report = ui == null ? null : Reflect.call(ui, "textForReport");
            if (report == null) {
                return Collections.emptyList();
            }
            List<String> out = new ArrayList<String>();
            for (String l : report.split("\\r?\\n")) {
                if (!l.trim().isEmpty()) {
                    out.add(l.trim());
                }
            }
            return out;
        }

        @Override
        public void build(GraphBuilder b) {
            final ErrorUI ui = (ErrorUI) panel();
            List<String> lines = lines(ui);
            for (int i = 1; i < lines.size(); i++) {
                b.addItem(ControlId.structural(CompositeKey.of("error-report", "line", i)), line(lines.get(i)));
            }
            b.addItem(ControlId.structural(CompositeKey.of("error-report", "back")),
                    button(() -> Loc.get("ui", "error.back"), () -> Reflect.call(ui, "advanceMode")));
        }
    }

    /** The game's error box (BasePanel.showError): its message, OK. */
    public static final class Dialog extends AccessScreen {
        @Override
        public String key() {
            return "error-dialog";
        }

        @Override
        public int layer() {
            return 30;
        }

        private static ErrorDialogPanel dialog() {
            RotPUI ui = RotPUI.instance();
            BasePanel glass = ui == null ? null : ui.glassPane();
            return glass instanceof ErrorDialogPanel && glass.isShowing() ? (ErrorDialogPanel) glass : null;
        }

        @Override
        public boolean isActive() {
            return dialog() != null;
        }

        @Override
        public String screenName() {
            return Loc.get("ui", "error.title");
        }

        @Override
        public void build(GraphBuilder b) {
            final ErrorDialogPanel d = dialog();
            String error = Reflect.get(d, "error");
            b.addItem(ControlId.structural(CompositeKey.of("error-dialog", "message")),
                    line(error == null ? "" : GameText.t(error)));
            b.addItem(ControlId.structural(CompositeKey.of("error-dialog", "ok")),
                    button(() -> Loc.get("ui", "error.ok"), () -> Reflect.call(d, "exit")));
        }
    }

    /** The map's warning overlays: title, paragraphs, and their buttons. */
    public static final class MapWarning extends AccessScreen {
        @Override
        public String key() {
            return "map-warning";
        }

        @Override
        public int layer() {
            return 25;
        }

        private static IMapOverlay overlay() {
            RotPUI ui = RotPUI.instance();
            if (ui == null || !(ui.selectedPanel() instanceof MainUI) || ui.glassPane() != null) {
                return null;
            }
            MainUI main = (MainUI) ui.selectedPanel();
            if (!main.isShowing()) {
                return null;
            }
            IMapOverlay o = main.overlay();
            return o instanceof MapOverlayMemoryLow || o instanceof MapOverlayJava32Bit
                    || o instanceof MapOverlayAutosaveFailed ? o : null;
        }

        @Override
        public boolean isActive() {
            return overlay() != null;
        }

        @Override
        public Object occasion() {
            return overlay();
        }

        private static String prefix(IMapOverlay o) {
            return o instanceof MapOverlayMemoryLow ? "MAIN_MEMORY_LOW"
                    : o instanceof MapOverlayJava32Bit ? "MAIN_JAVA_32BIT" : "MAIN_AUTOSAVE_FAILED";
        }

        @Override
        public String screenName() {
            IMapOverlay o = overlay();
            return o == null ? null : GameText.t(prefix(o) + "_TITLE");
        }

        @Override
        public void build(GraphBuilder b) {
            IMapOverlay o = overlay();
            String p = prefix(o);
            b.addItem(ControlId.structural(CompositeKey.of("map-warning", "desc", 1)), line(GameText.t(p + "_DESC")));
            String desc2 = o instanceof MapOverlayAutosaveFailed
                    ? GameText.t(p + "_DESC_2", String.valueOf((Object) Reflect.get(o, "errorMsg")))
                    : GameText.t(p + "_DESC_2");
            b.addItem(ControlId.structural(CompositeKey.of("map-warning", "desc", 2)), line(desc2));
            b.addItem(ControlId.structural(CompositeKey.of("map-warning", "desc", 3)), line(GameText.t(p + "_DESC_3")));
            if (o instanceof MapOverlayMemoryLow) {
                final MapOverlayMemoryLow m = (MapOverlayMemoryLow) o;
                // Restart relaunches the game from this point (Rotp.restartFromLowMemory).
                b.addItem(ControlId.structural(CompositeKey.of("map-warning", "restart")),
                        button(() -> GameText.t("MAIN_MEMORY_LOW_RESTART"), m::restart));
                b.addItem(ControlId.structural(CompositeKey.of("map-warning", "skip")),
                        button(() -> GameText.t("MAIN_MEMORY_LOW_SKIP"), m::skip));
            } else if (o instanceof MapOverlayJava32Bit) {
                b.addItem(ControlId.structural(CompositeKey.of("map-warning", "ok")),
                        button(() -> GameText.t("MAIN_JAVA_32BIT_OK"), ((MapOverlayJava32Bit) o)::ok));
            } else {
                b.addItem(ControlId.structural(CompositeKey.of("map-warning", "ok")),
                        button(() -> GameText.t("MAIN_AUTOSAVE_FAILED_OK"), ((MapOverlayAutosaveFailed) o)::ok));
            }
        }
    }
}
