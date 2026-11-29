package rotpa.module.screens;

import java.util.ArrayList;
import java.util.Arrays;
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

        // What ErrorUI.paint draws, in its order: the title (the screen's
        // name), the OS, the request, the email and Reddit addresses, the
        // exception and its stack, the version. Its texts are hard-coded
        // English in the game, read from its own fields.
        // ErrorUI.drawString(g, str, x0, y0, w0, step): the y after the text's wrapped lines.
        private static int advance(ErrorUI ui, java.awt.Graphics g, String s, int y0, int w0, int step) {
            return y0 + step * ui.wrappedLines(g, s, w0).size();
        }

        private static List<String> lines(ErrorUI ui) {
            List<String> out = new ArrayList<String>();
            if (ui == null) {
                return out;
            }
            String[] mode = Reflect.get(ui, "mode");
            String[] file = Reflect.get(ui, "file");
            Integer m = Reflect.getStatic(ErrorUI.class, "errorMode");
            String title = Reflect.getStatic(ErrorUI.class, "BASE_TITLE");
            String desc1 = Reflect.getStatic(ErrorUI.class, "DESC_1");
            String desc2 = Reflect.getStatic(ErrorUI.class, "DESC_2");
            Throwable e = Reflect.get(ui, "exception");
            if (mode == null || file == null || m == null || m < 0 || m >= mode.length || title == null
                    || e == null) {
                return out;
            }
            out.add(title + mode[m]);
            out.add(String.valueOf((Object) Reflect.get(ui, "osTxt")));
            out.add(desc1 + file[m] + desc2);
            out.add("Email: Broken.Registry@protonmail.com");
            out.add("Reddit: www.Reddit.com/r/rotp");
            out.add(e.toString());
            // ErrorUI.paint stops at the line that passes the bottom margin
            // (h - s60): the same layout, measured with the same fonts.
            java.awt.Graphics g = new java.awt.image.BufferedImage(1, 1, java.awt.image.BufferedImage.TYPE_INT_ARGB)
                    .getGraphics();
            int w = ui.getWidth();
            int w0 = w * 7 / 8;
            g.setFont(ui.narrowFont(30));
            int y0 = advance(ui, g, desc1 + file[m] + desc2, rotp.ui.RotPUI.scaledSize(80), w0,
                    rotp.ui.RotPUI.scaledSize(35));
            y0 += rotp.ui.RotPUI.scaledSize(50);
            g.setFont(ui.narrowFont(24));
            int step = rotp.ui.RotPUI.scaledSize(27);
            y0 = advance(ui, g, e.toString(), y0 + rotp.ui.RotPUI.scaledSize(23), w0, step);
            int maxY = ui.getHeight() - rotp.ui.RotPUI.scaledSize(60);
            for (StackTraceElement line : e.getStackTrace()) {
                out.add(line.toString());
                y0 = advance(ui, g, line.toString(), y0, w0, step);
                if (y0 > maxY) {
                    break;
                }
            }
            g.dispose();
            out.add("Version:" + rotp.Rotp.releaseId);
            // The memory figures ErrorUI.paint draws in its corner (drawMemory; its displayMemory is always on).
            if (ui.displayMemory()) {
                out.add(rotp.Rotp.getMemoryInfo(true));
            }
            return out;
        }

        @Override
        public void build(GraphBuilder b) {
            final ErrorUI ui = (ErrorUI) panel();
            if (ui == null) {
                return;
            }
            List<String> lines = lines(ui);
            for (int i = 1; i < lines.size(); i++) {
                b.addItem(ControlId.structural(CompositeKey.of("error-report", "line", i)), line(lines.get(i)));
            }
            // The game's "Click or Escape to Continue..." (drawSkipText): back to the main menu.
            b.addItem(ControlId.structural(CompositeKey.of("error-report", "back")),
                    button(() -> GameText.t("CLICK_CONTINUE"), () -> Reflect.call(ui, "advanceMode")));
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
            NodeVtable message = line(error == null ? "" : GameText.t(error));
            // The box the game paints round it (ErrorDialogPanel.paintComponent).
            message.hotspot = new rotpa.module.game.Hotspot(d, () -> {
                String text = error == null ? "" : GameText.t(error);
                int boxWidth = d.getFontMetrics(d.narrowFont(20)).stringWidth(text) + d.scaled(70);
                return new java.awt.Rectangle((d.getWidth() - boxWidth) / 2, d.getHeight() / 3, boxWidth,
                        d.scaled(40));
            });
            b.addItem(ControlId.structural(CompositeKey.of("error-dialog", "message")), message);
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

        // A button the overlay draws as a map sprite (its okButton, restartButton...), where it was drawn.
        private static NodeVtable sprite(NodeVtable vt, IMapOverlay o, String field) {
            final rotp.ui.sprites.MapSprite s = Reflect.get(o, field);
            RotPUI ui = RotPUI.instance();
            if (s != null && ui.selectedPanel() instanceof MainUI) {
                final java.awt.Component map = ((MainUI) ui.selectedPanel()).map();
                vt.hotspot = new rotpa.module.game.Hotspot(map,
                        () -> new java.awt.Rectangle(s.mapX(), s.mapY(), s.width(), s.height()));
            }
            return vt;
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
                        sprite(button(() -> GameText.t("MAIN_MEMORY_LOW_RESTART"), m::restart), m, "restartButton"));
                b.addItem(ControlId.structural(CompositeKey.of("map-warning", "skip")),
                        sprite(button(() -> GameText.t("MAIN_MEMORY_LOW_SKIP"), m::skip), m, "skipButton"));
            } else if (o instanceof MapOverlayJava32Bit) {
                b.addItem(ControlId.structural(CompositeKey.of("map-warning", "ok")),
                        sprite(button(() -> GameText.t("MAIN_JAVA_32BIT_OK"), ((MapOverlayJava32Bit) o)::ok), o,
                                "okButton"));
            } else {
                b.addItem(ControlId.structural(CompositeKey.of("map-warning", "ok")),
                        sprite(button(() -> GameText.t("MAIN_AUTOSAVE_FAILED_OK"), ((MapOverlayAutosaveFailed) o)::ok),
                                o, "okButton"));
            }
            // The side panel and the button bar stay live under the warning (outside a turn).
            rotpa.module.map.MapChrome.under(b);
        }
    }
}
