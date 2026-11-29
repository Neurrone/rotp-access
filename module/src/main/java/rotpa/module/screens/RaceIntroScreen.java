package rotpa.module.screens;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import rotp.model.empires.Empire;
import rotp.model.game.GameSession;
import rotp.ui.BasePanel;
import rotp.ui.RotPUI;
import rotp.ui.game.RaceIntroUI;
import rotpa.core.graph.AnnouncementKinds;
import rotpa.core.graph.CompositeKey;
import rotpa.core.graph.ControlId;
import rotpa.core.graph.ControlTypes;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.graph.NodeAnnouncement;
import rotpa.core.graph.NodeVtable;
import rotpa.module.game.GameText;
import rotpa.module.game.Reflect;

/**
 * The race intro at the start of a game (RaceIntroUI, a glass pane over the
 * map): the home system and the story the game paints, then Begin. The
 * story exists only in the game's paint code, so it is rebuilt here with the
 * same token replacement (RaceIntroUI.drawIntroductionTitle/Text). Focus
 * lands on the story, which reads it whole; its paragraphs are the control
 * buffer's lines.
 */
public final class RaceIntroScreen extends rotpa.core.nav.AccessScreen {
    private static final ControlId STORY = ControlId.structural(CompositeKey.of("race-intro", "story"));

    @Override
    public String key() {
        return "race-intro";
    }

    @Override
    public int layer() {
        return 20;
    }

    @Override
    public boolean isActive() {
        RotPUI ui = RotPUI.instance();
        BasePanel glass = ui == null ? null : ui.glassPane();
        return glass instanceof RaceIntroUI && glass.isShowing() && GameSession.instance().galaxy() != null;
    }

    @Override
    public String screenName() {
        return title();
    }

    private static String title() {
        Empire pl = GameSession.instance().galaxy().player();
        List<String> intro = pl.introduction();
        if (intro == null || intro.isEmpty()) {
            return null;
        }
        String title = intro.get(0).replace("[race]", pl.raceName());
        return pl.replaceTokens(title, "player");
    }

    // RaceIntroUI.drawIntroductionText's paragraphs.
    private static List<String> paragraphs() {
        Empire pl = GameSession.instance().galaxy().player();
        List<String> out = new ArrayList<String>();
        List<String> intro = pl.introduction();
        for (int i = 1; intro != null && i < intro.size(); i++) {
            String p = intro.get(i).replace("[race]", pl.raceName());
            p = p.replace("[title]", pl.title());
            p = p.replace("[fulltitle]", pl.fullTitle());
            p = p.replace("[home]", pl.getHomeWorldName());
            out.add(pl.replaceTokens(p, "player").trim());
        }
        return out;
    }

    @Override
    public void build(GraphBuilder b) {
        Empire pl = GameSession.instance().galaxy().player();
        final String home = pl.sv.knownName(pl.homeSysId());
        NodeVtable story = new NodeVtable();
        story.controlType = ControlTypes.TEXT;
        List<NodeAnnouncement> parts = new ArrayList<NodeAnnouncement>();
        parts.add(NodeAnnouncement.kinded(() -> home, AnnouncementKinds.LABEL));
        for (String p : paragraphs()) {
            parts.add(NodeAnnouncement.kinded(() -> p, AnnouncementKinds.TOOLTIP));
        }
        story.announcements = parts;
        final RaceIntroUI ui = RotPUI.raceIntroUI();
        // The text column the game paints (drawIntroductionTitle/Text: from the
        // species' introTextX, title at y 230, down to above Begin) and the system name over it.
        story.hotspot = new rotpa.module.game.Hotspot(ui, () -> {
            int x0 = ui.scaled(pl.introTextX());
            java.awt.Component begin = Reflect.get(ui, "button");
            int bottom = begin != null && begin.getHeight() > 0 ? begin.getY() : ui.getHeight();
            int top = ui.scaled(200);
            return new java.awt.Rectangle(x0, top, ui.getWidth() - x0 - ui.scaled(40), bottom - top);
        });
        b.addItem(STORY, story);
        b.setStart(STORY);

        final RaceIntroUI intro = RotPUI.raceIntroUI();
        NodeVtable begin = new NodeVtable();
        begin.controlType = ControlTypes.BUTTON;
        begin.announcements = Arrays.asList(NodeAnnouncement.kinded(() -> GameText.t("INTRO_BEGIN"),
                AnnouncementKinds.LABEL));
        begin.onActivate = intro::finish;
        final java.awt.Component button = Reflect.get(intro, "button");
        if (button != null) {
            begin.hotspot = new rotpa.module.game.Hotspot(button,
                    () -> new java.awt.Rectangle(0, 0, button.getWidth(), button.getHeight()));
        }
        b.addItem(ControlId.structural(CompositeKey.of("race-intro", "begin")), begin);
    }
}
