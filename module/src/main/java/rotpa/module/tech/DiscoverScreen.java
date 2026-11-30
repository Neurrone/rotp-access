package rotpa.module.tech;

import java.awt.Rectangle;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import rotp.model.empires.Empire;
import rotp.model.tech.Tech;
import rotp.ui.notifications.TradeTechNotification;
import rotp.ui.tech.DiscoverTechUI;
import rotpa.core.graph.CompositeKey;
import rotpa.core.graph.ControlId;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.graph.NodeVtable;
import rotpa.core.loc.Loc;
import rotpa.module.Narrate;
import rotpa.module.game.GameControls;
import rotpa.module.game.GameText;
import rotpa.module.game.Reflect;
import rotpa.module.screens.GameScreen;
import rotpa.module.settings.Events;

/**
 * The tech news prompt (DiscoverTechUI) in all its modes: a tech discovered,
 * traded, plundered, recovered or stolen; the choice of empire to frame for
 * a theft; the offer to reallocate colony spending for the new tech; the
 * "research completed" notice. Each page is spoken and logged as it comes up
 * (the TECH event); its lines stay readable, and its choices are buttons
 * that run the game's own handlers. The page holds the turn until answered;
 * a press during the game's fade-in (which the game ignores) is kept and
 * applied as soon as the fade ends, so no press is lost.
 */
final class DiscoverScreen extends GameScreen {
    // DiscoverTechUI's modes (package-private there).
    private static final int MODE_SHOW_TECH = 0;
    private static final int MODE_FRAME_EMPIRE = 1;
    private static final int MODE_REALLOCATE = 2;
    private static final int MODE_COMPLETED = 3;

    private String announcedKey;
    private Object occasion;
    private Runnable pending;

    DiscoverScreen() {
        super(DiscoverTechUI.class);
    }

    @Override
    public String key() {
        return "discover-tech";
    }

    @Override
    public int layer() {
        return 10;
    }

    // The page was just read out: land on its answers.
    @Override
    public Object initialFocusStop() {
        return "choices";
    }

    @Override
    public boolean holdsNavKeys() {
        return true;
    }

    private DiscoverTechUI ui() {
        return (DiscoverTechUI) panel();
    }

    @Override
    public boolean isActive() {
        DiscoverTechUI ui = ui();
        if (ui == null || !(ui.isShowing() || stranded(ui)) || tech() == null) {
            return false;
        }
        Boolean finished = Reflect.get(ui, "finished");
        return (finished == null || !finished) && super.isActive();
    }

    private Tech tech() {
        return Reflect.get(ui(), "tech");
    }

    private int mode() {
        Integer m = Reflect.get(ui(), "mode");
        return m == null ? MODE_SHOW_TECH : m;
    }

    // Each page (a tech's news, then each of its follow-up questions) is an occasion of its own.
    @Override
    public Object occasion() {
        String key = mode() + "|" + tech().id() + "|" + Reflect.get(ui(), "title");
        if (!key.equals(announcedKey)) {
            announcedKey = key;
            occasion = new Object();
            pending = null;
            Narrate.queue(Events.TECH, String.join(" ", message()));
        }
        runPending();
        return occasion;
    }

    // The page's text, as the game draws it for the mode.
    private List<String> message() {
        List<String> lines = new ArrayList<String>();
        Tech tech = tech();
        switch (mode()) {
            case MODE_FRAME_EMPIRE:
                lines.add(GameText.t("NOTICE_ESPIONAGE_FRAME_TITLE"));
                lines.add(GameText.t("NOTICE_ESPIONAGE_FRAME_SUBTITLE"));
                break;
            case MODE_REALLOCATE:
                lines.add(GameText.t(tech.followup().toString()));
                break;
            case MODE_COMPLETED:
                lines.add(GameText.t("TECH_COMPLETED_TITLE"));
                lines.addAll(completion(tech));
                break;
            default:
                String title = Reflect.get(ui(), "title");
                if (title != null) {
                    lines.add(GameControls.clean(title));
                }
                lines.add(tech.name());
                lines.add(tech.detail());
                break;
        }
        return lines;
    }

    // DiscoverTechUI.drawCompletion's detail lines.
    private static List<String> completion(Tech tech) {
        List<String> lines = new ArrayList<String>();
        if (TechText.player().tech().researchCompleted()) {
            lines.add(GameText.t("TECH_COMPLETED_ALL"));
            return lines;
        }
        String[] keys = {"TECH_COMPLETED_COMPUTER", "TECH_COMPLETED_CONSTRUCTION", "TECH_COMPLETED_FORCE_FIELD",
                "TECH_COMPLETED_PLANETOLOGY", "TECH_COMPLETED_PROPULSION", "TECH_COMPLETED_WEAPON"};
        int i = tech.cat.index();
        if (i >= 0 && i < keys.length) {
            lines.add(GameText.t(keys[i]));
        }
        lines.add(GameText.t("TECH_COMPLETED_VERIFY"));
        return lines;
    }

    @Override
    public void build(GraphBuilder b) {
        if (ui() == null || tech() == null) {
            return;
        }
        int mode = mode();
        b.beginStop("page");
        List<String> lines = message();
        for (int i = 0; i < lines.size(); i++) {
            final String line = lines.get(i);
            NodeVtable vt = GameControls.text(() -> line);
            vt.hotspot = rotpa.module.game.DrawnText.spot(() -> line);
            b.addItem(ControlId.structural(CompositeKey.of("discover", "line", i)), vt);
        }
        b.beginStop("choices");
        switch (mode) {
            case MODE_FRAME_EMPIRE:
                frameButton(b, 1, "frameEmpire1", "frameButton1");
                frameButton(b, 2, "frameEmpire2", "frameButton2");
                break;
            case MODE_REALLOCATE:
                int amt = (int) (tech().baseReallocateAmount() * 100);
                choice(b, 1, () -> GameText.t("TECH_ALLOCATE_NO"));
                choice(b, 2, () -> GameText.t("TECH_ALLOCATE_PCT", String.valueOf(amt)));
                choice(b, 3, () -> GameText.t("TECH_ALLOCATE_PCT", String.valueOf(2 * amt)));
                choice(b, 4, () -> GameText.t("TECH_ALLOCATE_PCT", String.valueOf(3 * amt)));
                break;
            default:
                NodeVtable go = GameControls.button(() -> Loc.get("ui", "tech.continue"), null, null);
                go.onActivate = () -> act(() -> GameControls.key(ui(), KeyEvent.VK_SPACE, 0), null);
                b.addItem(ControlId.structural("discover.continue"), go);
                if (mode == MODE_SHOW_TECH && TradeTechNotification.showSkipTechButton && view() == 0) {
                    NodeVtable skip = GameControls.button(() -> GameText.t("COUNCIL_SKIP_NEXT_TECHS"), null, null);
                    skip.onActivate = () -> act(() -> GameControls.click(ui(), (Rectangle) Reflect.get(ui(), "skipButton"),
                            1, 0, "skip next reports"), null);
                    skip.hotspot = GameControls.spot(ui(), () -> Reflect.get(ui(), "skipButton"));
                    skip.onFocus = () -> hover("skipButton");
                    b.addItem(ControlId.structural("discover.skip"), skip);
                }
                break;
        }
    }

    private int view() {
        Integer v = Reflect.get(ui(), "view");
        return v == null ? -1 : v;
    }

    private void frameButton(GraphBuilder b, final int n, String empireField, final String buttonField) {
        final Empire emp = Reflect.get(ui(), empireField);
        if (emp == null) {
            return;
        }
        // The game draws the button's key digit before its label ("1 Silicoid"); the digit works.
        NodeVtable vt = GameControls.button(() -> Loc.get("ui", "tech.keyed", "key", n, "label", emp.name()),
                null, null);
        vt.onActivate = () -> act(() -> GameControls.key(ui(), KeyEvent.VK_0 + n, 0),
                () -> Loc.get("ui", "tech.framed", "empire", emp.name()));
        vt.hotspot = GameControls.spot(ui(), () -> Reflect.get(ui(), buttonField));
        vt.onFocus = () -> hover(buttonField);
        b.addItem(ControlId.referenced(emp, CompositeKey.of("discover", "frame", n)), vt);
    }

    private void choice(GraphBuilder b, final int n, final Supplier<String> label) {
        // The game draws the button's key digit before its label ("2 +25%"); the digit works.
        NodeVtable vt = GameControls.button(() -> Loc.get("ui", "tech.keyed", "key", n, "label", label.get()),
                null, null);
        vt.onActivate = () -> act(() -> GameControls.key(ui(), KeyEvent.VK_0 + n, 0),
                () -> Loc.get("ui", "tech.chose", "choice", label.get()));
        vt.hotspot = GameControls.spot(ui(), () -> Reflect.get(ui(), "button" + n));
        vt.onFocus = () -> hover("button" + n);
        b.addItem(ControlId.structural(CompositeKey.of("discover", "choice", n)), vt);
    }

    // The hover mirror: the game lights the button under the mouse.
    private void hover(String field) {
        DiscoverTechUI ui = ui();
        Rectangle box = ui == null ? null : Reflect.get(ui, field);
        if (box != null && !ui.stillFading()) {
            GameControls.hover(ui, box);
        }
    }

    // The game ignores keys and clicks while the page fades in: hold the
    // press until it can land.
    private void act(Runnable action, Supplier<String> confirm) {
        Runnable run = () -> {
            String said = confirm == null ? null : confirm.get();
            action.run();
            if (said != null) {
                Narrate.say(Events.RESULT, said);
            }
        };
        if (ui().stillFading()) {
            pending = run;
            rotpa.module.Speech.say(Loc.get("ui", "tech.wait"));
            return;
        }
        run.run();
    }

    private void runPending() {
        if (pending != null && !ui().stillFading()) {
            Runnable run = pending;
            pending = null;
            run.run();
        }
    }
}
