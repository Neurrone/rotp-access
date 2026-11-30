package rotpa.module.map;

import java.awt.Rectangle;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import rotp.model.colony.Colony;
import rotp.model.empires.Empire;
import rotp.model.galaxy.Transport;
import rotp.ui.planets.GroundBattleUI;
import rotpa.core.graph.ControlId;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.graph.NodeVtable;
import rotpa.core.loc.Loc;
import rotpa.module.Narrate;
import rotpa.module.Speech;
import rotpa.module.game.DrawnText;
import rotpa.module.game.GameControls;
import rotpa.module.game.GameText;
import rotpa.module.game.Reflect;
import rotpa.module.screens.GameScreen;
import rotpa.module.settings.Events;

/**
 * The ground battle (GroundBattleUI), a cutscene the turn waits on: its
 * title and the troops landed are read out when it opens, the troop counts
 * of both sides as they fall (at most every two seconds; the game fights a
 * round every tenth of a second), and the result when the fight ends. The
 * game's skip (its Space) lands the troops, then resolves the fight at once,
 * then closes and resumes the turn; each press is one step, and nothing is
 * sent after the close.
 */
final class GroundBattle extends GameScreen {
    private static final long COUNT_EVERY_MS = 2000;

    private Object occasion;
    private Object announcedFor;
    private boolean landedSaid;
    private boolean endSaid;
    private String lastCounts;
    private long lastCountsAt;

    GroundBattle() {
        super(GroundBattleUI.class);
    }

    private GroundBattleUI ui() {
        return (GroundBattleUI) panel();
    }

    @Override
    public String key() {
        return "ground-battle";
    }

    @Override
    public int layer() {
        return 10;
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
    public boolean isActive() {
        GroundBattleUI ui = ui();
        return ui != null && !Reflect.is(ui, "exited") && colony() != null && super.isActive();
    }

    private Colony colony() {
        return Reflect.get(ui(), "colony");
    }

    private Transport transport() {
        return Reflect.get(ui(), "transport");
    }

    private boolean landing() {
        Boolean b = Reflect.call(ui(), "landing");
        return b != null && b;
    }

    private boolean fighting() {
        Colony c = colony();
        Transport t = transport();
        return c != null && t != null && c.defense().troops() > 0 && t.size() > 0;
    }

    private String title() {
        String t = Reflect.get(ui(), "title");
        return t == null ? "" : GameControls.clean(t);
    }

    // The end title, as the game's paint sets it once the fight is over (updateEndOfCombatTitle).
    private String result() {
        Empire att = Reflect.get(ui(), "attackerEmp");
        Empire def = Reflect.get(ui(), "defenderEmp");
        String sysName = Reflect.get(ui(), "sysName");
        if (att == null || def == null) {
            return title();
        }
        boolean rebels = att == def;
        if (transport().size() == 0) {
            return def.replaceTokens(GameText.t(rebels ? "INVASION_LOSS_REBEL" : "INVASION_LOSS", def.raceName(),
                    sysName), "defender");
        }
        return att.replaceTokens(GameText.t(rebels ? "INVASION_WIN_REBEL" : "INVASION_WIN", att.raceName(), sysName),
                "attacker");
    }

    // The non-blank parts of an equipment line, as the screen spaces them.
    private static String gear(String... parts) {
        List<String> out = new ArrayList<String>();
        for (String p : parts) {
            if (p != null && !p.trim().isEmpty()) {
                out.add(p.trim());
            }
        }
        return String.join(", ", out);
    }

    private String attackers() {
        Empire att = Reflect.get(ui(), "attackerEmp");
        String s = GameText.t("INVASION_ATTACKERS_TITLE", String.valueOf(transport().size()));
        return att == null ? s : att.replaceTokens(s, "attacker");
    }

    private String defenders() {
        Empire att = Reflect.get(ui(), "attackerEmp");
        Empire def = Reflect.get(ui(), "defenderEmp");
        String s = GameText.t(att == def ? "INVASION_REBELS_TITLE" : "INVASION_DEFENDERS_TITLE",
                String.valueOf(colony().defense().troops()));
        return def == null ? s : def.replaceTokens(s, "defender");
    }

    // What the screen says by itself as the battle goes: opening, landing, counts, result.
    @Override
    public Object occasion() {
        Object c = colony();
        if (c != announcedFor) {
            announcedFor = c;
            occasion = new Object();
            landedSaid = false;
            endSaid = false;
            lastCounts = null;
            String sub = Reflect.get(ui(), "subtitle");
            Narrate.say(Events.NOTICE, title() + ". " + (sub == null ? "" : GameControls.clean(sub)));
        }
        if (!landing() && !landedSaid) {
            landedSaid = true;
            say(attackers() + ", " + defenders());
        } else if (landedSaid && fighting()) {
            String counts = attackers() + ", " + defenders();
            long now = System.currentTimeMillis();
            if (!counts.equals(lastCounts) && now - lastCountsAt >= COUNT_EVERY_MS) {
                lastCounts = counts;
                lastCountsAt = now;
                Narrate.queue(Events.NOTICE, counts);
            }
        }
        if (landedSaid && !fighting() && !endSaid) {
            endSaid = true;
            say(result() + ". " + attackers() + ", " + defenders());
        }
        return occasion;
    }

    private static void say(String text) {
        Narrate.queue(Events.NOTICE, text);
    }

    @Override
    public Object initialFocusStop() {
        return "choices";
    }

    @Override
    public void build(GraphBuilder b) {
        GroundBattleUI ui = ui();
        if (ui == null || colony() == null) {
            return;
        }
        b.beginStop("page");
        NodeVtable head = GameControls.text(this::heading);
        head.hotspot = DrawnText.spot(this::heading);
        b.addItem(ControlId.structural("ground.title"), head);
        NodeVtable sub = GameControls.text(this::subtitle);
        sub.hotspot = DrawnText.spot(this::subtitle);
        b.addItem(ControlId.structural("ground.subtitle"), sub);
        // The attackers' block is drawn once they land.
        Supplier<String> attackers = () -> landing() ? "" : attackers();
        NodeVtable att = GameControls.text(attackers);
        att.hotspot = DrawnText.spot(attackers);
        b.addItem(ControlId.structural("ground.attackers"), att);
        // Each side's equipment line under its count (GroundBattleUI: armor and suit, shield, weapon),
        // looked for under that side's count: both sides often carry the same gear.
        Supplier<String> attGear = () -> {
            Transport t = transport();
            return landing() || t == null ? "" : gear(GameText.t("INVASION_TROOP_ARMOR_DESC", t.armorDesc(),
                    t.battleSuitDesc()), t.shieldDesc(), t.weaponDesc());
        };
        NodeVtable ag = GameControls.text(attGear);
        ag.hotspot = DrawnText.spot(attGear, () -> under(attackers.get()));
        b.addItem(ControlId.structural("ground.attackers.gear"), ag);
        NodeVtable def = GameControls.text(this::defenders);
        def.hotspot = DrawnText.spot(this::defenders);
        b.addItem(ControlId.structural("ground.defenders"), def);
        Supplier<String> defGear = () -> {
            Colony c = colony();
            if (c == null) {
                return "";
            }
            rotp.model.colony.ColonyDefense d = c.defense();
            return gear(GameText.t("INVASION_TROOP_ARMOR_DESC", d.armorDesc(), d.battleSuitDesc()),
                    d.personalShieldDesc(), d.weaponDesc());
        };
        NodeVtable dg = GameControls.text(defGear);
        dg.hotspot = DrawnText.spot(defGear, () -> under(defenders()));
        b.addItem(ControlId.structural("ground.defenders.gear"), dg);
        b.beginStop("choices");
        NodeVtable go = GameControls.button(() -> GameControls.clean(GameText.t(fighting() || landing() ? "CLICK_SKIP"
                : "CLICK_CONTINUE")), null, null);
        go.onActivate = this::advance;
        go.hotspot = GameControls.spot(ui);
        b.addItem(ControlId.structural("ground.advance"), go);
    }

    private String heading() {
        return fighting() || landing() ? title() : result();
    }

    private String subtitle() {
        String s = Reflect.get(ui(), "subtitle");
        return s == null ? "" : GameControls.clean(s);
    }

    // The band just under a side's count, on that side's half of the screen: its equipment line.
    private static Rectangle under(String count) {
        Rectangle c = DrawnText.find(count);
        java.awt.Component root = DrawnText.root();
        if (c == null || root == null) {
            return null;
        }
        int half = root.getWidth() / 2;
        boolean left = c.getCenterX() < half;
        return new Rectangle(left ? 0 : half, c.y + c.height - 2, half, c.height);
    }

    // One step of the game's own skip (its Space key), never after the close.
    private void advance() {
        GroundBattleUI ui = ui();
        if (ui == null || Reflect.is(ui, "exited")) {
            Speech.say(Loc.get("ui", "prompt.answered"));
            return;
        }
        GameControls.key(ui, KeyEvent.VK_SPACE, 0);
    }

    @Override
    public boolean onCancel() {
        advance();
        return true;
    }
}
