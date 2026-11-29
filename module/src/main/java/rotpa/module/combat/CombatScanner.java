package rotpa.module.combat;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import rotp.model.combat.CombatStack;
import rotp.model.combat.ShipCombatManager;
import rotp.model.empires.Empire;
import rotpa.core.loc.Loc;
import rotpa.core.map.MapEntity;
import rotpa.core.map.MapFrame;
import rotpa.core.map.MapIndex;
import rotpa.core.map.Scanner;
import rotpa.core.map.ScannerCategory;

/**
 * The scanner over the battle's stacks (the map scanner's keys and rules,
 * over the combat grid): yours, enemy, missiles, planet; nearest to the
 * cursor first. The index is rebuilt from the drawn stacks on every press.
 * Grid cells are its coordinates: east is the column, north is minus the row.
 */
final class CombatScanner {
    static final int CATEGORY = 0;
    static final int ITEM = 1;

    private record Entity(CombatStack stack, Object kind, float gameX, float gameY) implements MapEntity {
        @Override
        public Object key() {
            return stack;
        }
    }

    private enum Kind {
        YOURS, ENEMY, MISSILES, PLANET
    }

    private final Scanner scanner = new Scanner();
    private Scanner.Result last;

    void forget() {
        scanner.forget();
        last = null;
    }

    private static List<ScannerCategory> taxonomy() {
        List<ScannerCategory> out = new ArrayList<ScannerCategory>();
        for (final Kind k : Kind.values()) {
            out.add(ScannerCategory.of(k, () -> Loc.get("ui", "combat.scan." + k.name().toLowerCase()),
                    Arrays.asList(new ScannerCategory.Sub(k, null, 0, e -> e.kind() == k))));
        }
        return out;
    }

    private static Scanner.Query query(ShipCombatManager mgr, int cx, int cy) {
        Empire pl = Battle.player();
        List<MapEntity> list = new ArrayList<MapEntity>();
        for (CombatStack st : Battle.drawn(mgr)) {
            Kind k = st.isMissile() ? Kind.MISSILES : st.isColony() ? Kind.PLANET
                    : st.empire() == pl && !st.isMonster() ? Kind.YOURS : Kind.ENEMY;
            list.add(new Entity(st, k, Battle.col(st), Battle.row(st)));
        }
        MapIndex index = new MapIndex(new MapFrame(0, 0), list);
        return new Scanner.Query(taxonomy(), index, cx, -cy);
    }

    /** One scanner press: which is CATEGORY or ITEM, delta -1 / +1. The sentence to say. */
    String press(ShipCombatManager mgr, int which, int delta, int cx, int cy) {
        Scanner.Query q = query(mgr, cx, cy);
        Scanner.Result r = which == CATEGORY ? scanner.category(delta, q) : scanner.item(delta, q);
        last = r;
        return say(mgr, r);
    }

    /** The cell of the item the scanner stands on (Alt+Home), or null. */
    int[] cell(ShipCombatManager mgr, int cx, int cy) {
        Scanner.Result r = scanner.current(query(mgr, cx, cy));
        if (r.item() == null) {
            return null;
        }
        CombatStack st = ((Entity) r.item().entity()).stack();
        return new int[] {Battle.col(st), Battle.row(st)};
    }

    private static String say(ShipCombatManager mgr, Scanner.Result r) {
        if (r.item() == null) {
            return r.category() == null ? Scanner.emptyText()
                    : Loc.get("ui", "combat.scan.empty", "category", r.category().labelText());
        }
        CombatStack st = ((Entity) r.item().entity()).stack();
        String item = Loc.get("ui", "combat.scan.item", "stack", Battle.describe(mgr, st),
                "index", r.index() + 1, "count", r.count(), "offset", r.item().offsetText(false));
        if (r.answer() == rotpa.core.map.ScannerCursor.Answer.SCOPE) {
            return Loc.get("ui", "combat.scan.scope", "category", r.category().labelText(), "item", item);
        }
        return item;
    }
}
