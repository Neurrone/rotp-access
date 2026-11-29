package rotpa.module.tech;

import java.util.ArrayList;
import java.util.List;

import rotp.model.game.GameSession;
import rotp.model.tech.Tech;
import rotp.model.tech.TechCategory;
import rotp.ui.tech.AllocateTechUI;
import rotpa.module.game.GameText;

/**
 * The tiers of a field's tech tree exactly as AllocateTechUI.initVisualTree
 * lays them out: which tiers show (the free tier with "show free techs", the
 * extra tiers of the "more" button), which techs each holds, which tiers are
 * shown only as information, and the "Not Available Yet" tier past the last
 * researchable one. Recomputed on every read from the same model calls; the
 * game draws this into an image, so there is nothing painted to read back.
 */
final class TechTreeView {
    private TechTreeView() {
    }

    static final class Tier {
        int number;          // 0 = the free tier
        boolean asInfo;      // past the researchable tiers: shown, not offered
        boolean unknown;     // drawn as "Not Available Yet" with unknownDesc
        String unknownDesc;
        final List<Tech> techs = new ArrayList<Tech>();
    }

    static List<Tier> tiers(TechCategory cat) {
        boolean showFree = GameSession.instance().options().displayFreeTech();
        String currentT = cat.currentTech();
        int maxQCurr = cat.maxResearchableQuintile();
        int minQDisp = showFree ? 0 : 1;
        if (currentT == null) {
            maxQCurr--;
        }
        int maxQDisp = maxQCurr;
        boolean showMore = false;
        boolean showAll = false;
        String more = AllocateTechUI.moreTechBubbles.get();
        switch (more == null ? "" : more.toUpperCase()) {
            case "ALL":
                showMore = true;
                showAll = true;
                if (maxQDisp < 10) {
                    maxQDisp = 10;
                }
                break;
            case "FEW":
                showMore = true;
                break;
            default:
                break;
        }
        int minLvl = showFree ? 0 : 1;
        int maxLvl = (maxQDisp + 1) * 5;

        List<String> known = cat.knownTechs();
        List<String> possible = new ArrayList<String>(cat.possibleTechs());
        for (String id : known) {
            Tech t = TechText.tech(id);
            if (t != null && (showFree || !t.free)) {
                possible.add(id);
            }
        }
        Tech[] slots = new Tech[Math.max(0, maxLvl - minLvl + 7)];
        int freeId = 0;
        for (String id : showMore ? cat.allTechs() : possible) {
            Tech t = TechText.tech(id);
            if (t == null || t.level < minLvl || t.level > maxLvl || (showMore && t.restricted)) {
                continue;
            }
            int slot = t.free ? freeId++ : t.level + 5;
            if (slot >= 0 && slot < slots.length) {
                slots[slot] = t;
            }
        }

        List<Tier> tiers = new ArrayList<Tier>();
        for (int i = minQDisp; i <= maxQDisp + 1; i++) {
            Tier tier = new Tier();
            tier.number = i;
            tier.asInfo = i > maxQCurr;
            if (tier.asInfo && !showAll) {
                tier.unknown = true;
                int prev = i - 1;
                if (currentT == null) {
                    tier.unknownDesc = GameText.t("TECH_FIRST_TIER_DESC");
                } else if (prev < 10) {
                    tier.unknownDesc = GameText.t("TECH_NEXT_TIER_DESC");
                } else {
                    tier.unknownDesc = GameText.t("TECH_FUTURE_TIER_DESC");
                }
            } else {
                int minLevel = i == 0 ? 0 : 5 * i + 1;
                for (int j = minLevel; j <= minLevel + 4 && j < slots.length; j++) {
                    if (slots[j] != null) {
                        tier.techs.add(slots[j]);
                    }
                }
            }
            tiers.add(tier);
        }
        return tiers;
    }
}
