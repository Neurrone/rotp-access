package rotpa.module.map;

import java.util.Collections;

import javax.swing.JTextField;

import rotp.model.empires.Empire;
import rotp.ui.planets.ColonizePlanetUI;
import rotpa.contracts.ModLog;
import rotpa.core.graph.ControlId;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.graph.NodeVtable;
import rotpa.core.loc.Loc;
import rotpa.module.Narrate;
import rotpa.module.Speech;
import rotpa.module.game.GameControls;
import rotpa.module.game.GameText;
import rotpa.module.game.Reflect;
import rotpa.module.game.TextEdit;
import rotpa.module.screens.GameScreen;
import rotpa.module.settings.Events;

/**
 * The new colony's landing and naming (ColonizePlanetUI, after Yes on the
 * colonize prompt; the turn still waits). The landing animation can be
 * skipped step by step (the game's advanceMode); at the naming step the
 * name is the game's own text field, and OK finishes through the game's
 * finish(), which colonizes and resumes the turn. Finish runs once: the
 * game's own finish has no guard, so a second press is refused.
 */
final class ColonizeNaming extends GameScreen {
    private Object occasion;
    private Object announcedFor;
    private boolean finished;

    ColonizeNaming() {
        super(ColonizePlanetUI.class);
    }

    private ColonizePlanetUI ui() {
        return (ColonizePlanetUI) panel();
    }

    @Override
    public String key() {
        return "colonize-naming";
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
        ColonizePlanetUI ui = ui();
        return ui != null && !Reflect.is(ui, "exited") && super.isActive();
    }

    private String mode() {
        Object m = Reflect.get(ui(), "displayMode");
        return m == null ? "" : m.toString();
    }

    private boolean naming() {
        return "NAMING".equals(mode());
    }

    @Override
    public Object occasion() {
        Object system = Reflect.get(ui(), "system");
        if (system != announcedFor) {
            announcedFor = system;
            occasion = new Object();
            finished = false;
            Narrate.say(Events.NOTICE, title());
        }
        return occasion;
    }

    private String title() {
        Empire pl = GameMap.player();
        return pl.replaceTokens(GameText.t("MAIN_COLONIZE_ANIMATION_TITLE",
                String.valueOf(GameMap.galaxy().currentYear())), "player");
    }

    @Override
    public Object initialFocusStop() {
        return "name";
    }

    @Override
    public void build(GraphBuilder b) {
        final ColonizePlanetUI ui = ui();
        if (ui == null) {
            return;
        }
        b.beginStop("page");
        NodeVtable head = GameControls.text(this::title);
        head.hotspot = rotpa.module.game.DrawnText.spot(this::title);
        b.addItem(ControlId.structural("colonize.title"), head);
        b.beginStop("name");
        if (naming()) {
            final JTextField field = Reflect.get(ui, "nameField");
            if (field != null) {
                TextEdit.Spec spec = new TextEdit.Spec(() -> GameText.t("MAIN_COLONIZE_NAME_PROMPT"), null, null,
                        false);
                NodeVtable vt = TextEdit.node(field, spec, Collections::emptyList);
                vt.hotspot = GameControls.spot(field);
                // The game refocuses the field on every paint (ColonizePlanetUI.paintComponent):
                // Down from it reaches OK.
                TextEdit.heldByGame(field);
                b.addItem(ControlId.structural("colonize.name"), vt);
            }
            NodeVtable ok = GameControls.button(() -> GameText.t("MAIN_COLONIZE_NAME_OK"), null, null);
            ok.onActivate = this::finish;
            ok.hotspot = GameControls.spot(ui, () -> Reflect.get(ui, "okBox"));
            b.addItem(ControlId.structural("colonize.ok"), ok);
        } else {
            NodeVtable skip = GameControls.button(() -> GameControls.clean(GameText.t("CLICK_SKIP")), null, null);
            skip.onActivate = this::skip;
            // The game's "click to skip" note at the foot of the picture (a click anywhere skips).
            skip.hotspot = rotpa.module.game.DrawnText.spot(() -> GameControls.clean(GameText.t("CLICK_SKIP")));
            b.addItem(ControlId.structural("colonize.skip"), skip);
        }
    }

    // One animation step (LANDING to CLAIMING to NAMING), the game's click.
    private void skip() {
        ColonizePlanetUI ui = ui();
        if (ui.stillFading()) {
            Speech.say(Loc.get("ui", "tech.wait"));
            return;
        }
        ui.advanceMode();
        if (naming()) {
            Speech.say(Loc.get("ui", "prompt.name_colony"));
        }
    }

    // The game's finish (name, colonize, resume the turn), once.
    private void finish() {
        ColonizePlanetUI ui = ui();
        if (finished || ui == null || Reflect.is(ui, "exited") || !naming()) {
            Speech.say(Loc.get("ui", "prompt.answered"));
            return;
        }
        finished = true;
        rotp.model.galaxy.StarSystem sys = Reflect.get(ui, "system");
        try {
            ui.finish();
        } catch (RuntimeException e) {
            ModLog.error("colony naming: finish failed", e);
        }
        if (sys != null && sys.empire() == GameMap.player()) {
            Narrate.say(Events.RESULT, Loc.get("ui", "prompt.colonized", "system", GameMap.player().sv.name(sys.id)));
        } else {
            ModLog.error("colony naming: the system is not the player's after finish", null);
            Speech.say(Loc.get("ui", "target.failed"));
        }
    }

    // Escape: the game's own step (skip the animation, or finish at the naming step), guarded.
    @Override
    public boolean onCancel() {
        if (naming()) {
            finish();
        } else {
            skip();
        }
        return true;
    }
}
