package rotpa.module.tech;

import java.util.ArrayList;
import java.util.List;

import rotp.model.empires.Empire;
import rotp.model.game.GameSession;
import rotp.model.tech.Tech;
import rotp.model.tech.TechCategory;
import rotp.model.tech.TechLibrary;
import rotp.ui.RotPUI;
import rotpa.module.game.GameText;

/**
 * The research facts the tech screens draw, recomputed from the same model
 * calls their paint code makes (AllocateTechUI, SelectNewTechUI): a field's
 * project and its cost or discovery chance, a field's level effects. Game words throughout.
 */
public final class TechText {
    private TechText() {
    }

    public static Empire player() {
        return GameSession.instance().galaxy().player();
    }

    public static Tech tech(String id) {
        return id == null ? null : TechLibrary.current().tech(id);
    }

    /** The field's name, as the screen titles it. */
    public static String field(TechCategory cat) {
        return GameText.t(cat.id());
    }

    /**
     * What a tech costs, as the tree's box shows it (AllocateTechUI.techCostString):
     * the RP still to spend, or for the project in progress once its cost is
     * met, the discovery chance.
     */
    public static String cost(TechCategory cat, Tech tech) {
        if (tech == null) {
            return "";
        }
        float costRP = cat.costForTech(tech);
        float chance = 1;
        if (cat.currentTech() != null && cat.currentTech().equals(tech.id)) {
            costRP -= cat.totalBC();
            chance = cat.upcomingDiscoveryChance();
        }
        int cost = Math.max(0, (int) Math.ceil(costRP));
        if (chance > 1) {
            int pct = (int) (100 * (chance - 1));
            return GameText.t("TECH_DISCOVERY_PCT", String.valueOf(pct));
        }
        return RotPUI.instance().compactFmt(cost, 0, "NUM_FORMAT_RP");
    }

    /** "Researching: X" or "Research Completed", as a field's header draws it. */
    public static String researching(TechCategory cat) {
        if (cat.researchCompleted()) {
            return GameText.t("TECH_RESEARCH_COMPLETED");
        }
        Tech tech = tech(cat.currentTech());
        String name = tech == null ? GameText.t("TECH_NONE_RESEARCHED") : tech.name();
        return GameText.t("TECH_RESEARCHING") + " " + name;
    }

    /** The project with its cost or chance, as the field's header and its tree box show them together. */
    public static String project(TechCategory cat) {
        String line = researching(cat);
        Tech tech = tech(cat.currentTech());
        if (!cat.researchCompleted() && tech != null) {
            line = line + ", " + cost(cat, tech);
        }
        return line;
    }

    /** The field's level effects, as its header draws them ("Factory Controls 2 per colonist"). */
    public static List<String> effects(TechCategory cat) {
        List<String> lines = new ArrayList<String>();
        add(lines, cat.techDescription1(true) + " " + cat.techDescription1(false));
        String key2 = cat.techDescription2(true);
        if (!key2.isEmpty()) {
            add(lines, key2 + " " + cat.techDescription2(false));
        }
        return lines;
    }

    private static void add(List<String> lines, String line) {
        if (line == null) {
            return;
        }
        String t = line.replaceAll("<[^>]*>", " ").replace("&ensp;", " ").replace("&emsp;", " ")
                .replace("&nbsp;", " ").replaceAll("\\s+", " ").trim();
        if (!t.isEmpty()) {
            lines.add(t);
        }
    }
}
