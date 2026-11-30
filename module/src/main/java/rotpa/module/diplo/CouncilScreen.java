package rotpa.module.diplo;

import java.awt.Rectangle;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;

import rotp.model.empires.Empire;
import rotp.model.empires.GalacticCouncil;
import rotp.model.game.GameSession;
import rotp.ui.GalacticCouncilUI;
import rotpa.core.graph.CompositeKey;
import rotpa.core.graph.ControlId;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.graph.NodeVtable;
import rotpa.core.loc.Loc;
import rotpa.module.game.Reflect;

/**
 * The Galactic Council (GalacticCouncilUI), screen by screen as the game
 * shows it: the announcement, each vote cast, the player's own vote, the
 * voter summary, the adjournment, and the accept-or-reject ruling. Each is a
 * notice; its buttons are the game's own, clicked where the game draws them
 * (continue on a vote result is the game's 1 key, as a click anywhere would).
 * The screen ends, and the turn resumes, through the game's own exit.
 */
final class CouncilScreen extends NoticeScreen {
    CouncilScreen() {
        super(GalacticCouncilUI.class);
    }

    @Override
    public String key() {
        return "council";
    }

    private GalacticCouncilUI ui() {
        return (GalacticCouncilUI) panel();
    }

    private static GalacticCouncil council() {
        return GameSession.instance().galaxy().council();
    }

    private String mode() {
        Object m = Reflect.get(ui(), "displayMode");
        return m == null ? "" : m.toString();
    }

    private boolean summary() {
        Boolean b = Reflect.get(ui(), "showVoterSummary");
        return b != null && b;
    }

    @Override
    protected boolean showing() {
        // The council holds the turn (RotPUI.selectCouncilPanel pauses it).
        // After the ruling or the adjournment the game resumes the turn and
        // leaves the panel up until the turn moves on: nothing left to answer.
        return !mode().isEmpty() && GameSession.isSuspended();
    }

    // One subject per screen the council shows: its mode, the summary, and
    // which vote was last cast.
    private String lastKey;
    private Object lastSubject = new Object();

    @Override
    protected Object subject() {
        GalacticCouncil c = council();
        Empire voter = c.lastVoter();
        String k = mode() + "|" + summary() + "|" + (voter == null ? -1 : voter.id) + "|" + c.votes1() + "|"
                + c.votes2();
        if (!k.equals(lastKey)) {
            lastKey = k;
            lastSubject = new Object();
        }
        return lastSubject;
    }

    @Override
    protected String noticeText() {
        return Game.sentences(lines());
    }

    // The text the game draws on the current screen, in order.
    private List<String> lines() {
        GalacticCouncil c = council();
        List<String> out = new ArrayList<String>();
        if (summary()) {
            out.add(Game.yearOrTurn()); // drawn at the summary's top left
            out.add(Game.t("COUNCIL_SUMMARY_TITLE"));
            out.add(c.isForcedEndOfGame() ? Game.t("COUNCIL_SUMMARY_END_BY_TURN")
                    : Game.t("COUNCIL_SUMMARY", c.votesToElect()));
            out.addAll(totals());
            return out;
        }
        switch (mode()) {
            case "ANNOUNCE":
                out.add(Game.yearOrTurn());
                out.add(Game.t("COUNCIL_CONVENE_TITLE"));
                out.add(Game.t("COUNCIL_CONVENE"));
                String t2 = moded("COUNCIL_CONVENE2");
                t2 = c.candidate1().replaceTokens(t2, "first");
                out.add(c.candidate2().replaceTokens(t2, "second"));
                break;
            case "SHOW_VOTE_RESULT":
                out.add(voteCast());
                out.addAll(totals());
                break;
            case "ASK_PLAYER_VOTE":
                out.add(Game.yearOrTurn()); // drawn beside the title
                out.add(Game.t("COUNCIL_CAST_PROMPT_TITLE"));
                out.add(Game.t("COUNCIL_CAST_PROMPT", c.nextVotes()));
                out.addAll(totals());
                break;
            case "NO_WINNER":
                out.add(Game.yearOrTurn()); // drawn beside the title
                out.add(Game.t("COUNCIL_ADJOURN_TITLE"));
                out.add(moded("COUNCIL_ADJOURN"));
                out.addAll(totals());
                break;
            case "ACCEPT_RULING":
                out.add(Game.yearOrTurn()); // drawn beside the title
                out.add(Game.t("COUNCIL_ELECTED_TITLE"));
                out.add(candidate(c.leader()));
                out.addAll(totals());
                break;
            default:
                break;
        }
        return out;
    }

    // GalacticCouncilUI.getModedText: the text for the council's required share.
    private static String moded(String key) {
        float pct = GalacticCouncil.pctRequired() * 100;
        if (2000 == Math.round(pct * 30)) {
            return Game.t(key);
        }
        return Game.t(key + "_MOD", rotp.ui.RotPUI.instance().fmt(pct, 1));
    }

    private String voteCast() {
        GalacticCouncil c = council();
        if (c.lastVoter() == null) {
            return "";
        }
        if (c.lastVoted() == null) {
            return c.lastVoter().replaceTokens(Game.t("COUNCIL_CAST_ABSTAIN", c.lastVotes()), "voter");
        }
        String s = c.lastVoter().replaceTokens(Game.t("COUNCIL_CAST_VOTE", c.lastVotes()), "voter");
        return c.lastVoted().replaceTokens(s, "candidate");
    }

    // The vote bar: each candidate's portrait with its count, and the votes needed.
    private List<String> totals() {
        GalacticCouncil c = council();
        List<String> out = new ArrayList<String>();
        out.add(Loc.get("ui", "council.count", "candidate", c.candidate1().name(),
                "votes", Game.t("COUNCIL_VOTE_COUNT", c.votes1())));
        out.add(Loc.get("ui", "council.count", "candidate", c.candidate2().name(),
                "votes", Game.t("COUNCIL_VOTE_COUNT", c.votes2())));
        out.add(c.isForcedEndOfGame() ? Game.t("COUNCIL_VOTES_REQUIRED_SIMPLE")
                : Game.t("COUNCIL_VOTES_REQUIRED", c.votesToElect()));
        return out;
    }

    // A candidate as its portrait and button show it: the leader, and the empire.
    private static String candidate(Empire e) {
        return Loc.get("ui", "council.candidate", "leader", e.leader().name(), "empire", e.name());
    }

    // One voter's box in the summary.
    private static List<String> voter(Empire voter) {
        GalacticCouncil c = council();
        List<String> out = new ArrayList<String>();
        long votes = c.votes(voter);
        String voteStr;
        if (c.hasVoted(voter)) {
            Empire votee = GameSession.instance().galaxy().empire(voter.lastCouncilVoteEmpId());
            voteStr = votee == null ? Game.t("COUNCIL_VOTE_ABSTAINED", votes)
                    : votee.replaceTokens(Game.t("COUNCIL_VOTE_CAST", votes), "alien");
        } else {
            voteStr = Game.t("COUNCIL_VOTE_COUNT", votes);
        }
        out.add(voteStr);
        out.add(treaty(voter, c.candidate1()));
        out.add(treaty(voter, c.candidate2()));
        return out;
    }

    private static String treaty(Empire voter, Empire candidate) {
        String s;
        if (voter == candidate) {
            s = Game.t("COUNCIL_TREATY_CANDIDATE");
        } else if (voter.alliedWith(candidate.id)) {
            s = Game.t("COUNCIL_TREATY_ALLIANCE");
        } else if (voter.pactWith(candidate.id)) {
            s = Game.t("COUNCIL_TREATY_PACT");
        } else if (voter.atWarWith(candidate.id)) {
            s = Game.t("COUNCIL_TREATY_WAR");
        } else {
            s = Game.t("COUNCIL_TREATY_NONE");
        }
        return candidate.replaceTokens(s, "alien");
    }

    @Override
    public void build(GraphBuilder b) {
        b.beginStop("text");
        List<String> lines = lines();
        for (int i = 0; i < lines.size(); i++) {
            final int n = i;
            b.addItem(ControlId.structural(CompositeKey.of("council", "line", i)), Ctl.line(() -> {
                List<String> now = lines();
                return n < now.size() ? now.get(n) : "";
            }));
        }
        GalacticCouncil c = council();
        if (summary()) {
            List<Empire> voters = c.voters();
            final int rows = (voters.size() + 1) / 2; // the summary lays voters out two to a row
            for (int i = 0; i < voters.size(); i++) {
                final Empire v = voters.get(i);
                final int row = i / 2;
                rotpa.core.graph.NodeVtable vt = Ctl.line(() -> Ctl.join(v.raceName(),
                        String.join(", ", voter(v))), () -> voter(v));
                vt.onFocus = () -> Scroll.fields(this::ui, "scrollbarY", "scrollYMax").to(row, rows);
                Ctl.atFields(vt, this::ui, "voterListBox");
                b.addItem(ControlId.referenced(v, CompositeKey.of("council", "voter", v.id)), vt);
            }
        }
        b.beginStop("buttons");
        ControlId start = null;
        if (summary()) {
            if (c.votingInProgress()) {
                String skip = c.hasVoted(Game.player()) || GameSession.instance().options().isAutoPlay()
                        ? Game.t("COUNCIL_COMPLETE_VOTING")
                        : Game.player().replaceTokens(Game.t("COUNCIL_SKIP_TO_PLAYER"), "player");
                start = rect(b, "skipBox", skip);
            }
            ControlId cont = rect(b, "continueBox",
                    c.votingInProgress() ? Game.t("COUNCIL_SHOW_VOTING") : Game.t("COUNCIL_SHOW_RESULTS"));
            if (start == null) {
                start = cont;
            }
        } else {
            switch (mode()) {
                case "ANNOUNCE":
                    rect(b, "summaryBox", Game.t("COUNCIL_VIEW_SUMMARY"));
                    start = rect(b, "continueBox", Game.t("COUNCIL_BEGIN_VOTING"));
                    break;
                case "SHOW_VOTE_RESULT":
                    start = ControlId.structural("council-next");
                    NodeVtable next = Ctl.button(() -> Game.t("CLICK_CONTINUE"), null, () -> key(KeyEvent.VK_1));
                    // The game's "click to continue" note at the foot (a click anywhere continues).
                    next.hotspot = rotpa.module.game.DrawnText.spot(() -> Game.t("CLICK_CONTINUE"));
                    b.addItem(start, next);
                    rect(b, "summaryBox", Game.t("COUNCIL_VIEW_SUMMARY"));
                    break;
                case "ASK_PLAYER_VOTE":
                    start = rect(b, "candidate1Box", candidate(c.candidate1()));
                    rect(b, "candidate2Box", candidate(c.candidate2()));
                    rect(b, "abstainBox", Game.t("COUNCIL_CHOICE_ABSTAIN"));
                    rect(b, "summaryBox", Game.t("COUNCIL_VIEW_SUMMARY"));
                    break;
                case "NO_WINNER":
                    start = rect(b, "continueBox", Game.t("COUNCIL_CONTINUE"));
                    break;
                case "ACCEPT_RULING":
                    start = rect(b, "acceptBox", Game.t("COUNCIL_ACCEPT_RULING"));
                    if (!GameSession.instance().options().realmsBeyondCouncil()) {
                        rect(b, "rejectBox", Game.t("COUNCIL_REJECT_RULING"));
                    }
                    break;
                default:
                    break;
            }
        }
        if (start != null) {
            b.setStart(start);
        }
    }

    @Override
    public Object initialFocusStop() {
        return "buttons";
    }

    // A button the game draws on a Rectangle field: it exists while the game
    // has drawn it (non-empty bounds); the click goes to the game's handler.
    // Declared from the mode (the game sets the bounds when it next paints;
    // until then the button reads unavailable).
    private ControlId rect(GraphBuilder b, String field, String label) {
        ControlId id = ControlId.structural(CompositeKey.of("council", field));
        // A click before the game's first paint waits for it (retried).
        rotpa.core.graph.NodeVtable vt = Ctl.shapeButton(() -> label, ui(), () -> Reflect.get(ui(), field), null);
        vt.onClick = (button, mods) -> {
            final Object shown = subject();
            attempt(() -> {
                if (!showing() || subject() != shown) {
                    return true;
                }
                if (!Ctl.drawn(Reflect.<Rectangle>get(ui(), field))) {
                    return false;
                }
                rotpa.module.game.Mouse.click(ui(), Ctl.center(Reflect.<Rectangle>get(ui(), field)), button, mods);
                return true;
            });
        };
        vt.onActivate = () -> vt.onClick.click(1, 0);
        // A candidate's portrait above its button is the same click (mouseMoved).
        if (field.startsWith("candidate")) {
            Ctl.atFields(vt, this::ui, field, "leader" + field.charAt(9) + "Box");
        }
        b.addItem(id, vt);
        return id;
    }

    private void key(int vk) {
        final Object shown = subject();
        attempt(() -> {
            if (!showing() || subject() != shown) {
                return true;
            }
            Game.press(vk);
            return !showing() || subject() != shown;
        });
    }
}
