package rotpa.module.map;

import rotp.model.empires.Empire;
import rotp.ui.main.overlay.MapOverlayAdvice;
import rotp.ui.main.overlay.MapOverlayAllocateSystems;
import rotp.ui.main.overlay.MapOverlayAutosaveFailed;
import rotp.ui.main.overlay.MapOverlayBombardPrompt;
import rotp.ui.main.overlay.MapOverlayBombardedNotice;
import rotp.ui.main.overlay.MapOverlayColonizePrompt;
import rotp.ui.main.overlay.MapOverlayEspionageMission;
import rotp.ui.main.overlay.MapOverlayJava32Bit;
import rotp.ui.main.overlay.MapOverlayMemoryLow;
import rotp.ui.main.overlay.MapOverlayShipCombatPrompt;
import rotp.ui.main.overlay.MapOverlayShipsConstructed;
import rotp.ui.main.overlay.MapOverlaySpies;
import rotp.ui.main.overlay.MapOverlaySystemsScouted;
import rotpa.core.loc.Loc;
import rotpa.module.game.GameText;
import rotpa.module.game.Reflect;

/**
 * The title of a map prompt (MapOverlay*), in the game's words, for the
 * prompts the mod does not read yet: so the player at least knows what the
 * turn waits on, and that its own keys answer it (phases 3 and 5 read them).
 * Composed as each overlay's paint composes it; fields the overlay keeps
 * private are read by name (a renamed field is logged by {@link Reflect}).
 */
final class Prompts {
    private Prompts() {
    }

    static String title(Object overlay) {
        String title = titleOf(overlay);
        if (title == null) {
            return Loc.get("ui", "prompt.unknown", "name", overlay.getClass().getSimpleName());
        }
        return Loc.get("ui", "prompt.title", "title", title);
    }

    private static String titleOf(Object o) {
        Empire pl = GameMap.player();
        if (o instanceof MapOverlayAdvice) {
            String t = GameText.t("MAIN_ADVISOR_TITLE", pl.civilizationName(), pl.leader().name());
            t = pl.replaceTokens(t, "player");
            String key = Reflect.get(o, "textKey");
            if (key != null) {
                String v1 = Reflect.get(o, "var1");
                String v2 = Reflect.get(o, "var2");
                String v3 = Reflect.get(o, "var3");
                String desc = v1 == null ? GameText.t(key) : v2 == null ? GameText.t(key, v1)
                        : v3 == null ? GameText.t(key, v1, v2) : GameText.t(key, v1, v2, v3);
                desc = pl.replaceTokens(desc, "player");
                Empire e1 = Reflect.get(o, "emp1");
                if (e1 != null) {
                    desc = e1.replaceTokens(desc, "alien");
                }
                t = t + ". " + desc;
            }
            return t;
        }
        if (o instanceof MapOverlayColonizePrompt) {
            Integer id = Reflect.get(o, "sysId");
            return id == null ? null : GameText.t("MAIN_COLONIZE_TITLE", pl.sv.name(id));
        }
        if (o instanceof MapOverlayBombardPrompt) {
            Integer id = Reflect.get(o, "sysId");
            return id == null ? null : GameText.t("MAIN_BOMBARD_TITLE", pl.sv.knownName(id));
        }
        if (o instanceof MapOverlayBombardedNotice) {
            Integer id = Reflect.get(o, "sysId");
            Empire attacker = Reflect.get(o, "attacker");
            if (id == null || attacker == null) {
                return null;
            }
            return attacker.replaceTokens(GameText.t("MAIN_BOMBARDED_TITLE", pl.sv.knownName(id),
                    attacker.raceName()), "alien");
        }
        if (o instanceof MapOverlayShipCombatPrompt) {
            Integer id = Reflect.get(o, "sysId");
            return id == null ? GameText.t("SHIP_COMBAT_TITLE_UNSCOUTED")
                    : GameText.t("SHIP_COMBAT_TITLE_SYSTEM", pl.sv.name(id));
        }
        if (o instanceof MapOverlayShipsConstructed) {
            return GameText.t("MAIN_FLEET_PRODUCTION_TITLE");
        }
        if (o instanceof MapOverlaySystemsScouted) {
            return GameText.t("MAIN_SCOUT_TITLE");
        }
        if (o instanceof MapOverlayAllocateSystems) {
            return GameText.t("MAIN_ALLOCATE_TITLE");
        }
        if (o instanceof MapOverlayEspionageMission) {
            // The title names the victim ("a Meklar base"), as the overlay draws it.
            Integer empId = Reflect.get(o, "empId");
            String t = GameText.t("NOTICE_ESPIONAGE_TITLE");
            return empId == null ? t : GameMap.galaxy().empire(empId).replaceTokens(t, "alien");
        }
        if (o instanceof MapOverlaySpies) {
            return GameText.t("NOTICE_SPIES_TITLE");
        }
        if (o instanceof MapOverlayMemoryLow) {
            return GameText.t("MAIN_MEMORY_LOW_TITLE");
        }
        if (o instanceof MapOverlayJava32Bit) {
            return GameText.t("MAIN_JAVA_32BIT_TITLE");
        }
        if (o instanceof MapOverlayAutosaveFailed) {
            return GameText.t("MAIN_AUTOSAVE_FAILED_TITLE");
        }
        return null;
    }
}
