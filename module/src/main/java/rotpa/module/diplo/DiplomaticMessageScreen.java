package rotpa.module.diplo;

import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;

import rotp.model.empires.DiplomaticTreaty;
import rotp.model.empires.Empire;
import rotp.ui.diplomacy.DiplomaticMessage;
import rotp.ui.tech.DiplomaticMessageUI;
import rotpa.core.graph.CompositeKey;
import rotpa.core.graph.ControlId;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.loc.Loc;
import rotpa.core.nav.KeyOffer;
import rotpa.module.game.Reflect;

/**
 * Every diplomatic exchange (DiplomaticMessageUI): an empire's message to the
 * player during the turn, the audience menus the player opens from the Races
 * screen (main menu, treaties, trade, technology, aid, threats, war), and the
 * other side's reply to an offer. The game draws, for another empire's
 * diplomat, its name, its leader's personality and the treaty; then the
 * remark (with its detail suffix), the data lines and the numbered replies.
 *
 * <p>The remark is spoken as a notice; the replies are the list, each chosen
 * with the game's own digit key (1 to 6 stay the game's), so the message's
 * select runs exactly as the game's would, and the turn resumes through the
 * message's own handlers. Escape is the game's (the message's escape).</p>
 */
final class DiplomaticMessageScreen extends NoticeScreen {
    DiplomaticMessageScreen() {
        super(DiplomaticMessageUI.class);
    }

    @Override
    public String key() {
        return "diplomatic-message";
    }

    private DiplomaticMessageUI ui() {
        return (DiplomaticMessageUI) panel();
    }

    private DiplomaticMessage message() {
        return Reflect.get(ui(), "message");
    }

    private Empire diplomat() {
        return Reflect.get(ui(), "diplomatEmpire");
    }

    private String remark() {
        String r = Reflect.get(ui(), "messageRemark");
        String d = Reflect.get(ui(), "messageRemarkDetail");
        return d == null || d.isEmpty() ? r : r + " " + d;
    }

    @Override
    protected boolean showing() {
        Boolean exited = Reflect.get(ui(), "exited");
        return message() != null && (exited == null || !exited);
    }

    // A new message, or the same message type shown again with a fresh
    // remark: one subject object per (message, remark) pair seen.
    private Object lastMessage;
    private Object lastRemark;
    private Object lastSubject = new Object();

    @Override
    protected Object subject() {
        Object m = message();
        Object r = Reflect.get(ui(), "messageRemark");
        if (m != lastMessage || r != lastRemark) {
            lastMessage = m;
            lastRemark = r;
            lastSubject = new Object();
        }
        return lastSubject;
    }

    @Override
    protected String noticeText() {
        List<String> parts = new ArrayList<String>(header());
        parts.add(remark());
        return Game.sentences(parts);
    }

    // What the game draws above the diplomat for another empire.
    private List<String> header() {
        List<String> lines = new ArrayList<String>();
        Empire emp = diplomat();
        if (emp == null || emp.isPlayer()) {
            return lines;
        }
        lines.add(emp.name());
        lines.add(Game.t("LEADER_PERSONALITY_FORMAT", emp.leader().personality(), emp.leader().objective()));
        DiplomaticTreaty treaty = Game.player().treatyWithEmpire(emp.id);
        String s = treaty.status(Game.player());
        if (treaty.isPeace() && rotp.model.game.GameSession.instance().options().isColdWarMode()) {
            s += " " + Game.t("RACES_COLD_WAR");
        }
        lines.add(s);
        return lines;
    }

    @Override
    public void build(GraphBuilder b) {
        DiplomaticMessage m = message();
        b.beginStop("message");
        for (String line : header()) {
            final String text = line;
            b.addItem(ControlId.structural(CompositeKey.of("dm", "head", text)), Ctl.line(() -> text));
        }
        b.addItem(ControlId.structural("dm-remark"), Ctl.line(this::remark));
        for (int i = 0; i < m.numDataLines(); i++) {
            final int n = i;
            b.addItem(ControlId.structural(CompositeKey.of("dm", "data", i)), Ctl.line(() -> message().dataLine(n)));
        }
        ControlId first = null;
        int replies = m.numReplies();
        if (replies == 0) {
            // The game takes a click anywhere (or its first digit) as "continue".
            first = ControlId.structural("dm-continue");
            b.addItem(first, Ctl.atFields(Ctl.button(() -> Loc.get("ui", "diplo.continue"), null,
                    () -> choose(0)), this::ui, "selectBoxes[0]"));
        }
        for (int i = 0; i < replies; i++) {
            final int n = i;
            ControlId id = ControlId.structural(CompositeKey.of("dm", "reply", i));
            if (first == null) {
                first = id;
            }
            b.addItem(id, Ctl.atFields(Ctl.button(() -> replyLabel(n), () -> message().enabled(n),
                    () -> choose(n)), this::ui, "selectBoxes[" + n + "]"));
        }
        if (first != null) {
            b.setStart(first);
        }
    }

    private String replyLabel(int i) {
        DiplomaticMessage m = message();
        String detail = m.replyDetail(i);
        String key = detail == null || detail.isEmpty() ? "diplo.reply" : "diplo.reply_detail";
        return Loc.get("ui", key, "n", i + 1, "reply", m.reply(i), "detail", detail);
    }

    // The game's digit key for reply i, retried while the diplomat is still
    // talking (the game ignores keys then).
    private void choose(int i) {
        final Object shown = subject();
        final Empire emp = diplomat();
        final String before = treaty(emp);
        attempt(() -> {
            if (!showing() || subject() != shown) {
                return true; // already answered (another screen now)
            }
            Game.press(KeyEvent.VK_1 + i);
            Boolean exited = Reflect.get(ui(), "exited");
            boolean taken = !(ui() != null && message() != null && subject() == shown
                    && exited != null && !exited);
            if (taken) {
                // The treaty the choice changed, read back (a further message speaks for itself).
                String after = treaty(emp);
                if (after != null && !after.equals(before)) {
                    Game.result(Ctl.join(emp.name(), after));
                }
            }
            return taken;
        });
    }

    private static String treaty(Empire emp) {
        if (emp == null || emp.isPlayer()) {
            return null;
        }
        return RacesScreen.treatyLine(Game.player().treatyWithEmpire(emp.id));
    }

    @Override
    public List<KeyOffer> keys() {
        List<KeyOffer> offers = new ArrayList<KeyOffer>();
        DiplomaticMessage m = message();
        if (m != null && m.numReplies() > 0) {
            for (int i = 0; i < m.numReplies(); i++) {
                final int n = i;
                offers.add(new KeyOffer("dm.digit" + i, String.valueOf(i + 1), m.reply(i), () -> choose(n)));
            }
        }
        offers.add(new KeyOffer("dm.tech", "T", Loc.get("ui", "diplo.keys.tech"), () -> Game.press(KeyEvent.VK_T)));
        return offers;
    }
}
