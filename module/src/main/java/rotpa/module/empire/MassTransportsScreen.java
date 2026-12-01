package rotpa.module.empire;

import java.awt.Component;
import java.awt.Container;
import java.awt.Rectangle;
import java.awt.event.InputEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;

import rotp.model.empires.Empire;
import rotp.model.galaxy.StarSystem;
import rotp.ui.BasePanel;
import rotp.ui.fleets.FleetUI;
import rotp.ui.fleets.SystemListingUI;
import rotp.ui.sprites.SystemTransportSprite;
import rotpa.core.graph.AnnouncementKinds;
import rotpa.core.graph.ControlTypes;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.graph.GraphSheet;
import rotpa.core.graph.NodeAnnouncement;
import rotpa.core.graph.NodeVtable;
import rotpa.core.loc.Loc;
import rotpa.module.Speech;
import rotpa.module.game.GameControls;
import rotpa.module.game.Hints;
import rotpa.module.game.Hotspot;
import rotpa.module.game.Reflect;
import rotpa.module.map.MapText;
import rotpa.module.screens.GameScreen;

/**
 * The Fleets screen's mass-transport dialog (MassTransportsDialog, over the
 * masked map once a target is picked in the transport panel): its title and
 * room warning, the table of source colonies with each one's transports to
 * send (the row's slider: Left/Right one more or fewer, Backslash enough to
 * fill the target, Delete as many as can go without loss, Ctrl+Enter its
 * keep-the-colony-growing switch, as the game's clicks on the slider do; or
 * its stop button where it already sends elsewhere), then the time line and
 * the synchronise, send and cancel buttons. Escape is the game's: it closes
 * the dialog.
 */
final class MassTransportsScreen extends GameScreen {
    private final FleetsScreen fleets;

    MassTransportsScreen(FleetsScreen fleets) {
        super(FleetUI.class);
        this.fleets = fleets;
    }

    @Override
    public String key() {
        return "mass-transports";
    }

    static Component dialog() {
        rotp.ui.RotPUI ui = rotp.ui.RotPUI.instance();
        BasePanel p = ui == null ? null : ui.selectedPanel();
        return p instanceof FleetUI ? Reflect.get(p, "massTransportDialog") : null;
    }

    @Override
    public boolean isActive() {
        Component d = dialog();
        return panelUncovered() && d != null && d.isVisible();
    }

    @Override
    public int layer() {
        return 5;
    }

    @Override
    public boolean holdsNavKeys() {
        return true;
    }

    @Override
    public boolean allowsTypeahead() {
        return false;
    }

    @Override
    public String screenName() {
        FleetUI ui = (FleetUI) panel();
        return Loc.get("ui", "empire.transports.title", "title", W.t("FLEETS_TRANSPORTS_TITLE"), "target",
                ui == null || ui.targetSystem == null ? "" : MapText.systemName(ui.targetSystem));
    }

    @Override
    public Object initialFocusStop() {
        return "mt.table";
    }

    @Override
    public void build(GraphBuilder b) {
        Container d = (Container) dialog();
        Component header = W.find(d, "TransportTargetHeaderUI");
        SystemListingUI listing = Reflect.get(d, "listingUI");
        Component footer = Reflect.get(d, "footerUI");

        b.beginStop("mt.header");
        b.addItem(W.id("mt", "title"), W.line(this::headerText, header));

        b.beginStop("mt.table");
        if (listing != null) {
            // A row's red background (Column.draw) is the system's alert.
            ColonyTable.build(b, "mt", W.t("FLEETS_TRANSPORTS_TITLE"), listing, (sys, button, mods) -> {
            }, sys -> Empire.thePlayer().sv.view(sys.id).isAlert()
                    ? Collections.singletonList(Loc.get("ui", "empire.alert"))
                    : Collections.<String>emptyList(), null, new String[] {W.t("PLANETS_LIST_TRANSPORTS")}, sys -> Collections.singletonList(
                    new GraphSheet.CellAt(1, transportCell(listing, sys))), null);
        }

        b.beginStop("mt.footer");
        // The synch button and the travel time are drawn only while some transports are set
        // (MassTransportsDialog's footer); the button shows the other choice ("Unsynch" while synched).
        if (stats(d)[0] > 0) {
            b.addItem(W.id("mt", "synch"), footerButton(footer, "synchButton", () -> W.t(Boolean.TRUE.equals(
                    Reflect.get(d, "synched")) ? "FLEETS_TRANSPORTS_UNSYNCH" : "FLEETS_TRANSPORTS_SYNCH")));
            b.addItem(W.id("mt", "time"), W.line(() -> timeText(d), footer, () -> W.field(footer, "synchButton")));
        }
        b.addItem(W.id("mt", "send"), footerButton(footer, "sendButton", () -> {
            int[] st = stats(d);
            return W.t("FLEETS_TRANSPORTS_SEND", st[0] == 0 ? "" : String.valueOf(st[0])).replaceAll("\\s+", " ")
                    .trim();
        }));
        b.addItem(W.id("mt", "cancel"), footerButton(footer, "cancelButton", () -> W.t("FLEETS_CANCEL")));
        // The side panels stay live beside the dialog.
        fleets.buildPanels(b);
    }

    // TransportTargetHeaderUI: the title and, when too many go, the warning.
    private String headerText() {
        FleetUI ui = (FleetUI) panel();
        Component d = dialog();
        String title = screenName();
        if (ui == null || ui.targetSystem == null) {
            return title;
        }
        int maxAllowed = Empire.thePlayer().maxTransportsAllowed(ui.targetSystem);
        Integer total = Reflect.call(d, "totalTransports");
        if (total != null && total > maxAllowed) {
            return W.join(title, maxAllowed == 0 ? W.t("FLEETS_TRANSPORT_NO_ROOM")
                    : W.t("FLEETS_TRANSPORT_SIZE_WARNING", maxAllowed));
        }
        return title;
    }

    private static int[] stats(Component d) {
        int[] s = Reflect.call(d, "transportStats");
        return s == null ? new int[] {0, 0, 0} : s;
    }

    private static String timeText(Component d) {
        int[] st = stats(d);
        if (st[0] == 0) {
            return Loc.get("ui", "empire.transports.none");
        }
        boolean synched = Boolean.TRUE.equals(Reflect.get(d, "synched"));
        return synched || st[1] == st[2] ? W.t("FLEETS_TRANSPORT_TIME", st[2])
                : W.t("FLEETS_TRANSPORT_TIME_RANGE", st[1], st[2]);
    }

    private NodeVtable footerButton(Component footer, String field, Supplier<String> label) {
        NodeVtable vt = GameControls.button(label, null, null);
        W.painted(vt, footer, () -> W.field(footer, field), () -> {
            Component d = dialog();
            if (d != null && d.isVisible()) {
                Speech.say(W.join(label.get(), timeText(d)));
            } else if (field.equals("sendButton")) {
                // Read back what the game now has under way.
                int n = 0;
                for (StarSystem sys : Empire.thePlayer().allColonizedSystems()) {
                    if (Empire.thePlayer().sv.hasActiveTransport(sys.id)) {
                        n++;
                    }
                }
                Speech.say(Loc.plural("ui", "empire.transports.sent", n));
            }
        });
        return vt;
    }

    // SystemSetTransportsColumn: what the row's transport cell draws and its buttons do.
    private NodeVtable transportCell(SystemListingUI listing, StarSystem sys) {
        Supplier<String> text = () -> transportText(sys);
        NodeVtable vt = new NodeVtable();
        vt.controlType = ControlTypes.SLIDER;
        // A table cell: its column's header names it (said on moving into the column), so it reads its value.
        vt.announcements = new ArrayList<NodeAnnouncement>(
                Arrays.asList(new NodeAnnouncement(text, true, AnnouncementKinds.VALUE)));
        vt.stateText = text;
        vt.subject = sys;
        vt.onFocus = () -> ColonyTable.scrollTo(listing, sys);
        rotpa.module.game.Sliders.withEnds(vt);
        vt.onAdjust = (sign, large) -> {
            if (W.busy() || !canSend(sys)) {
                Speech.say(text.get());
                return;
            }
            SystemTransportSprite spr = sys.transportSprite();
            int n = large ? 5 : 1;
            boolean ok = sign > 0 ? spr.increment(n) : spr.decrement(n);
            if (!ok) {
                Speech.say(Loc.get("ui", sign > 0 ? "empire.transports.most" : "empire.transports.least"));
            }
            listing.repaint();
        };
        vt.onClick = (button, mods) -> {
            if (W.busy()) {
                return;
            }
            Empire pl = Empire.thePlayer();
            SystemTransportSprite spr = sys.transportSprite();
            StarSystem dest = sys.colony() == null ? null : sys.colony().transportDestination();
            FleetUI ui = (FleetUI) panel();
            if (dest != null && ui != null && dest != ui.targetSystem) {
                // The stop button of transports already going elsewhere.
                spr.clear();
            } else if (!canSend(sys)) {
                Speech.say(text.get());
                return;
            } else if ((mods & InputEvent.CTRL_DOWN_MASK) != 0) {
                sys.toggleTransportAutoEco();
            } else if (button == 2) {
                spr.amt(Math.max(0, pl.sv.maxTransNoLoss(sys.id)));
            } else if (button == 3) {
                spr.amt(Math.max(0, pl.sv.maxTransToFill(sys.id)));
            } else {
                return;
            }
            listing.repaint(); // the navigator then reads the cell's new state
        };
        vt.onActivate = () -> vt.onClick.click(1, 0);
        vt.hotspot = new Hotspot(listing, () -> {
            Rectangle row = ColonyTable.rowArea(listing, sys);
            for (SystemListingUI.Column c : ColonyTable.columns(listing)) {
                if (c.getClass().getSimpleName().equals("SystemSetTransportsColumn") && row != null) {
                    Integer x = Reflect.get(c, "x");
                    return x == null ? row : new Rectangle(x, row.y, Math.max(1, listing.getWidth() - x), row.height);
                }
            }
            return row;
        });
        W.hints(vt, () -> Hints.of().add("hint.backslash", W.t("PLANETS_LIST_MAX_TRANS_TO_FILL"))
                .add("hint.delete", W.t("PLANETS_LIST_MAX_TRANS_NO_LOSS"))
                .add("hint.ctrl_enter", Loc.get("ui", "empire.transports.auto_eco")).lines());
        return vt;
    }

    private static boolean canSend(StarSystem sys) {
        Empire pl = Empire.thePlayer();
        return pl.canSendTransportsFrom(sys) && pl.sv.maxTransportsToSend(sys.id) > 0;
    }

    private String transportText(StarSystem sys) {
        Empire pl = Empire.thePlayer();
        FleetUI ui = (FleetUI) panel();
        if (!pl.canSendTransportsFrom(sys)) {
            if (sys.colony().inRebellion()) {
                return W.t("MAIN_PLANET_REBELLION");
            }
            if (sys.colony().quarantined()) {
                return W.t("MAIN_PLANET_QUARANTINE");
            }
            return Loc.get("ui", "state.unavailable");
        }
        StarSystem dest = sys.colony().transportDestination();
        SystemTransportSprite spr = sys.transportSprite();
        if (dest != null && ui != null && dest != ui.targetSystem) {
            return W.join(W.t("FLEETS_EXISTING_TRANSPORT", spr.amt(), pl.sv.knownName(spr.starSystem().id)),
                    W.t("FLEETS_EXISTING_STOP"));
        }
        int max = pl.sv.maxTransportsToSend(sys.id);
        if (max == 0) {
            return W.t("FLEETS_CANNOT_SEND_TRANSPORTS", pl.sv.knownName(sys.id));
        }
        String s = Loc.get("ui", "empire.transports.amount", "amount", spr.amt(), "max", max);
        return sys.transportAutoEco() ? W.join(s, Loc.get("ui", "empire.transports.auto_eco_on")) : s;
    }
}
