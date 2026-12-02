package rotpa.module.map;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import rotp.model.empires.Empire;
import rotp.model.game.GameSession;
import rotp.ui.RotPUI;
import rotp.ui.notifications.GameAlert;
import rotp.ui.notifications.SpyReportAlert;
import rotpa.contracts.GameEvent;
import rotpa.core.buffers.EventLog;
import rotpa.core.graph.AnnouncementKinds;
import rotpa.core.graph.CompositeKey;
import rotpa.core.graph.ControlId;
import rotpa.core.graph.ControlTypes;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.graph.NodeAnnouncement;
import rotpa.core.graph.NodeVtable;
import rotpa.core.loc.Loc;
import rotpa.module.Speech;
import rotpa.module.game.GameText;
import rotpa.module.game.Hints;
import rotpa.module.settings.Events;

/**
 * The game's map alerts (GameSession's alert queue; the map shows only the
 * current one, in a box). Each alert is spoken and logged as it is queued.
 * The Alerts stop of the examined map lists every alert not yet dismissed,
 * with no action list (owner ruling): the game's mouse buttons through the
 * click keys. Enter (left click) on the current alert dismisses it, as the
 * game's box does; Backslash (right click) shows its system on the map, which
 * moves the mod's cursor too, or opens the spy report for a spy report alert.
 */
final class Alerts {
    private final GalaxyMap map;
    private final EventLog events;

    Alerts(GalaxyMap map, EventLog events) {
        this.map = map;
        this.events = events;
    }

    void tick() {
        // The queue is read live when listed; arrivals come as game events.
    }

    void gameEvent(GameEvent e) {
        if (!e.exit || !GameMap.inGame()) {
            return;
        }
        GameAlert alert = null;
        String text = null;
        int me = GameMap.player().id;
        if ("rotp.model.game.GameSession.addAlert".equals(e.method) && e.args.length == 1) {
            alert = (GameAlert) e.arg(0);
            text = alert.description();
        } else if ("rotp.model.game.GameSession.addAlertForEmpire".equals(e.method) && e.args.length == 2) {
            int emp = (Integer) e.arg(0);
            if (emp != me) {
                return;
            }
            alert = (GameAlert) e.arg(1);
            text = alert.descriptionForEmpire(emp);
        }
        if (text != null && !text.isEmpty()) {
            // The alert's system with its coordinates, as every log line names a place (owner, 2026-12-02).
            String place = alert.sysId() >= 0 ? Glance.place(alert.sysId()) : null;
            events.say(Events.ALERT, place == null ? Loc.get("ui", "alert.new", "text", text)
                    : Loc.get("ui", "alert.new.at", "text", text, "place", place), false);
        }
    }

    /** Alerts not yet dismissed. */
    int count() {
        if (!GameMap.inGame()) {
            return 0;
        }
        return Math.max(0, GameSession.numAlerts() - GameSession.viewedAlerts());
    }

    private static List<GameAlert> pending() {
        List<GameAlert> all = GameSession.instance().alertsForEmpire(Empire.PLAYER_ID);
        int viewed = GameSession.viewedAlerts();
        return viewed >= all.size() ? new ArrayList<GameAlert>() : new ArrayList<GameAlert>(all.subList(viewed, all.size()));
    }

    void build(GraphBuilder b) {
        List<GameAlert> list = pending();
        if (list.isEmpty()) {
            return;
        }
        final int total = GameSession.numAlerts();
        final int viewed = GameSession.viewedAlerts();
        b.beginStop("alerts");
        b.pushContext(Loc.plural("ui", "alert.stop", list.size()));
        // The map's box draws only the current alert (MainUI.drawAlerts): its title
        // ("Alert", or "Alert - 2 of 3"), its text and the turn or year in its corner.
        // The others are drawn in turn as each is dismissed (and were spoken and logged as they came).
        for (int i = 0; i < 1; i++) {
            final GameAlert alert = list.get(i);
            final int number = viewed + i + 1;
            final boolean current = i == 0;
            NodeVtable vt = new NodeVtable();
            vt.controlType = ControlTypes.BUTTON;
            vt.announcements = Arrays.asList(
                    NodeAnnouncement.kinded(() -> total == 1 ? GameText.t("MAIN_ALERT_TITLE")
                            : GameText.t("MAIN_ALERT_TITLE_COUNT", String.valueOf(number), String.valueOf(total)),
                            AnnouncementKinds.LABEL),
                    NodeAnnouncement.kinded(() -> describe(alert), AnnouncementKinds.VALUE),
                    NodeAnnouncement.kinded(Alerts::when, AnnouncementKinds.VALUE),
                    NodeAnnouncement.kinded(() -> String.join(". ", hints(alert, current)), Hints.KIND));
            vt.details = () -> hints(alert, current);
            vt.onClick = (button, mods) -> {
                if (button == 1) {
                    if (!current) {
                        Speech.say(Loc.get("ui", "alert.not_current"));
                        return;
                    }
                    GameSession.dismissAlert();
                    if (GameMap.mainUI() != null) {
                        GameMap.mainUI().repaint();
                    }
                    Speech.say(Loc.get("ui", "alert.dismissed"));
                } else if (button == 3) {
                    if (alert instanceof SpyReportAlert) {
                        RotPUI.instance().showSpyReport();
                    } else if (alert.sysId() >= 0) {
                        map.showOnMap(alert.system());
                    } else {
                        Speech.say(Loc.get("ui", "alert.no_system"));
                    }
                }
            };
            if (current && GameMap.mainUI() != null) {
                // The alert box the map draws (MainUI.alertDismissSprite, placed during paint).
                final rotp.ui.main.MainUI main = GameMap.mainUI();
                vt.hotspot = new rotpa.module.game.Hotspot(main, () -> {
                    Object s = rotpa.module.game.Reflect.get(main, "alertDismissSprite");
                    return s instanceof rotp.model.Sprite && ((rotp.model.Sprite) s).getBox() != null
                            ? new java.awt.Rectangle(((rotp.model.Sprite) s).getBox()) : null;
                });
            }
            b.addItem(ControlId.structural(CompositeKey.of("alert", number)), vt);
        }
        b.popContext();
    }

    // The turn or year the box draws in its corner (Base.longYearOrTurn, as MainUI.drawAlerts calls it).
    private static String when() {
        rotp.ui.main.MainUI main = GameMap.mainUI();
        String s = main == null ? null : main.longYearOrTurn(GameSession.instance().isHotSeat());
        return s == null ? "" : s.trim().replaceAll("\\s+", " ");
    }

    private static String describe(GameAlert alert) {
        return alert.descriptionForEmpire(GameMap.player().id);
    }

    private static List<String> hints(GameAlert alert, boolean current) {
        Hints h = Hints.of();
        if (current) {
            h.add("key.enter", Loc.get("ui", "alert.hint.dismiss"));
        }
        if (alert instanceof SpyReportAlert) {
            h.add("hint.backslash", Loc.get("ui", "alert.hint.spy_report"));
        } else if (alert.sysId() >= 0) {
            h.add("hint.backslash", Loc.get("ui", "alert.hint.show"));
        }
        return h.lines();
    }
}
