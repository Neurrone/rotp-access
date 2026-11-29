package rotpa.module.settings.page;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import rotp.model.game.IBaseOptsTools;
import rotp.model.game.SafeListPanel;
import rotp.model.game.SafeListParam;
import rotp.ui.RotPUI;
import rotp.ui.game.BaseCompactOptionsUI;
import rotp.ui.options.AbstractOptionsSubUI;
import rotp.ui.options.AllSubUI;
import rotp.ui.options.ISubUiKeys;
import rotp.ui.util.IParam;
import rotp.ui.util.ParamTitle;
import rotp.util.LabelManager;
import rotpa.contracts.ModLog;
import rotpa.core.input.InputAction;
import rotpa.core.loc.Loc;
import rotpa.core.settings.BoolSetting;
import rotpa.core.settings.CategorySetting;
import rotpa.core.settings.PartOrder;
import rotpa.core.settings.Setting;
import rotpa.core.settings.StringSetting;
import rotpa.module.game.Hints;
import rotpa.module.game.Reflect;
import rotpa.module.keys.KeyBindings;
import rotpa.module.keys.KeyTables;
import rotpa.module.settings.Events;
import rotpa.module.settings.ModSettings;

/**
 * The mod's settings as pages of the game's own options (plan 6.4, owner
 * ruling: no hotkey). The game's "User Interface" page (SETTINGS_OPTIONS,
 * reached from Settings on the main menu and from the in-game options; in a
 * hot-seat match its display-only stand-in, MULTIPLAYER_DISPLAY) gets a
 * button "ROTP Access", which opens the mod's page; from there sub-pages for
 * the usage hints and announcement parts, the readouts, the events and the
 * keys. Every page is a sub-page the game's AllSubUI knows (registered here
 * by name, without patching the game) and draws with its own compact
 * options panel, so the mod's options reader reads it like any other.
 *
 * <p>Texts are the mod's Loc strings, put into the game's label table under
 * the pages' own names (the game's panel looks every label up there), and
 * put back whenever the game's labels change (language, a reload).</p>
 *
 * <p>Values live in settings.json only ({@link ModParams}). The module's
 * dispose takes every page out again and gives the game back its own
 * "User Interface" pages.</p>
 */
public final class ModPages {
    private ModPages() {
    }

    static final String TOP = "ROTPA_ACCESS";
    private static final String PARTS = "ROTPA_PARTS";
    private static final String READOUTS = "ROTPA_READOUTS";
    private static final String EVENTS = "ROTPA_EVENTS";
    private static final String KEYS = "ROTPA_KEYS";
    // In a hot-seat match the game shows this display-only page in place of its
    // settings pages, so the button goes at its end. Everywhere else the
    // button sits on the game's top-level settings pages (gameResult).
    private static final String HOSTS = "MULTIPLAYER_DISPLAY";

    private static IParam<?> topLink;

    /** Rows per column: the game's compact pages fit about a dozen. */
    private static final int ROWS = 13;

    private static boolean installed;
    private static boolean failed;
    private static final Map<String, AbstractOptionsSubUI> mine = new LinkedHashMap<String, AbstractOptionsSubUI>();
    private static final Map<String, AbstractOptionsSubUI> replaced = new LinkedHashMap<String, AbstractOptionsSubUI>();
    private static final Map<String, Supplier<String>> labels = new LinkedHashMap<String, Supplier<String>>();
    private static LabelManager labelsIn;

    /** A page of the mod's: its columns, built from params made once. */
    private static final class Page extends AbstractOptionsSubUI {
        private final String id;
        private final List<List<IParam<?>>> columns;

        Page(String id, List<List<IParam<?>>> columns) {
            this.id = id;
            this.columns = columns;
        }

        @Override public String optionId() {
            return id;
        }

        @Override public SafeListPanel optionsMap() {
            SafeListPanel map = new SafeListPanel(id);
            for (List<IParam<?>> c : columns) {
                SafeListParam list = new SafeListParam(id);
                list.addAll(c);
                map.add(list);
            }
            return map;
        }
    }

    /** One of the game's pages with the mod's button added at the end of its last column. */
    private static final class Host extends AbstractOptionsSubUI {
        private final AbstractOptionsSubUI original;
        private final IParam<?> link;

        Host(AbstractOptionsSubUI original, IParam<?> link) {
            this.original = original;
            this.link = link;
        }

        @Override public String optionId() {
            return original.optionId();
        }

        @Override public SafeListPanel optionsMap() {
            SafeListPanel map = original.optionsMap();
            if (map.isEmpty()) {
                map.add(new SafeListParam(original.optionId()));
            }
            SafeListParam last = map.get(map.size() - 1);
            last.add(IBaseOptsTools.HEADER_SPACER_50);
            last.add(link);
            return map;
        }
    }

    /**
     * The game built one of its top-level settings lists (the host's SYNC_EXIT
     * hooks): the ROTP Access button goes right after its "User Interface"
     * entry (owner ruling: the mod's settings are on the top-level page), or
     * at the end of the last column when that entry is not there.
     */
    public static void gameResult(String method, Object result) {
        IParam<?> link = topLink;
        if (link == null) {
            return;
        }
        Object ui = AllSubUI.getHandle(ISubUiKeys.SETTINGS_OPTIONS_UI_KEY).getUI();
        if (method.endsWith("MainOptions.vanillaSettingsUI") && result instanceof SafeListParam) {
            insertAfter((SafeListParam) result, ui, link);
        } else if (method.endsWith("RulesOptions.rulesOptionsMap") && result instanceof SafeListPanel) {
            SafeListPanel map = (SafeListPanel) result;
            for (SafeListParam column : map) {
                if (column.contains(ui)) {
                    insertAfter(column, ui, link);
                    return;
                }
            }
            if (!map.isEmpty()) {
                map.get(map.size() - 1).add(link);
            }
        }
    }

    private static void insertAfter(SafeListParam list, Object after, IParam<?> link) {
        if (list.contains(link)) {
            return;
        }
        int i = list.indexOf(after);
        if (i < 0) {
            list.add(link);
        } else {
            list.add(i + 1, link);
        }
    }

    /** Per frame: install once the game's options exist; keep the labels in the game's table. */
    public static void tick() {
        if (failed || RotPUI.instance() == null) {
            return;
        }
        if (!installed) {
            install();
            return;
        }
        LabelManager now = LabelManager.current();
        if (now != labelsIn || !now.hasLabel(TOP + "_TITLE")) {
            injectLabels();
        }
    }

    private static void install() {
        installed = true;
        try {
            AllSubUI.getHandle(TOP); // makes the game's instance
            Map<String, AbstractOptionsSubUI> map = uiMap();
            if (map == null) {
                fail("the game's AllSubUI page map was not found", null);
                return;
            }
            build();
            injectLabels();
            ModParams.Link top = new ModParams.Link(TOP);
            topLink = top;
            for (String host : HOSTS.split(" ")) {
                AbstractOptionsSubUI original = map.get(host);
                // An earlier generation's wrapper still there (its dispose not yet run): wrap what it wraps.
                while (original != null && original.getClass().getName().equals(Host.class.getName())) {
                    original = Reflect.get(original, "original");
                }
                if (original == null) {
                    ModLog.error("settings page: the game's " + host + " page is missing; no ROTP Access button there",
                            null);
                    continue;
                }
                replaced.put(host, original);
                map.put(host, new Host(original, top));
            }
            ModLog.info("settings page: " + mine.size() + " pages installed under " + replaced.keySet());
        } catch (Throwable t) {
            fail("installing the settings pages failed", t);
        }
    }

    private static void fail(String why, Throwable t) {
        failed = true;
        ModLog.error("settings page: " + why + "; the mod's settings are not in the game's options", t);
    }

    private static Map<String, AbstractOptionsSubUI> uiMap() {
        Object instance = Reflect.getStatic(AllSubUI.class, "instance");
        return instance == null ? null : Reflect.<Map<String, AbstractOptionsSubUI>>get(instance, "uiMap");
    }

    // A page joins AllSubUI before any button to it is made (ParamSubUI reads its map at once).
    private static void register(String id, List<List<IParam<?>>> columns, String title, String button,
            String description) {
        Page page = new Page(id, columns);
        mine.put(id, page);
        Map<String, AbstractOptionsSubUI> map = uiMap();
        map.put(id, page);
        label(id + "_TITLE", () -> Loc.get("ui", title));
        label(id + "_UI", () -> Loc.get("ui", button));
        label(id + "_UI_DESC", () -> Loc.get("ui", description));
    }

    private static void label(String key, Supplier<String> text) {
        labels.put(key, text);
    }

    // ---- the pages ----

    private static void build() {
        ModSettings ms = ModSettings.get();
        if (ms == null) {
            throw new IllegalStateException("no mod settings loaded");
        }

        // The global parts: speak and the comma after, per part.
        List<IParam<?>> parts = new ArrayList<IParam<?>>();
        CategorySetting global = (CategorySetting) ms.settings.find("announcements");
        for (Setting s : global.children()) {
            CategorySetting part = (CategorySetting) s;
            String p = part.key;
            parts.add(title("ROTPA_PART_" + p, () -> Loc.get("ui", "part." + p)));
            parts.add(bool("ROTPA_G_" + p + "_SPEAK", (BoolSetting) part.child("enabled"),
                    () -> Loc.get("ui", "settings.speak"),
                    () -> Loc.get("ui", "settings.desc.speak_global", "part", Loc.get("ui", "part." + p))));
            BoolSetting suffix = (BoolSetting) part.child("include_suffix");
            if (suffix != null) {
                parts.add(bool("ROTPA_G_" + p + "_SUFFIX", suffix, () -> Loc.get("ui", "settings.include_suffix"),
                        () -> Loc.get("ui", "settings.desc.suffix", "part", Loc.get("ui", "part." + p))));
            }
        }
        register(PARTS, groups(parts), "settings.page.parts", "settings.page.parts", "settings.page.parts_desc");

        // Each readout: its parts' order, speak and comma, each following the global until set.
        List<IParam<?>> readoutLinks = new ArrayList<IParam<?>>();
        CategorySetting readouts = (CategorySetting) ms.settings.find("readouts");
        for (Setting s : readouts.children()) {
            CategorySetting page = (CategorySetting) s;
            String r = page.key;
            String pageId = "ROTPA_RO_" + r;
            PartOrder order = page.partOrder;
            StringSetting saved = (StringSetting) page.child("order");
            List<IParam<?>> rows = new ArrayList<IParam<?>>();
            for (String p : order.defaults()) {
                CategorySetting part = (CategorySetting) page.child(p);
                String partName = "part." + p;
                Supplier<String> readoutName = () -> Loc.get("ui", "readouts." + r);
                rows.add(title("ROTPA_PART_" + p, () -> Loc.get("ui", partName)));
                rows.add(order(pageId + "_" + p + "_ORDER", order, saved, p,
                        () -> Loc.get("ui", "settings.desc.order", "part", Loc.get("ui", partName),
                                "readout", readoutName.get())));
                rows.add(bool(pageId + "_" + p + "_SPEAK", (BoolSetting) part.child("enabled"),
                        () -> Loc.get("ui", "settings.speak"),
                        () -> Loc.get("ui", "settings.desc.speak", "part", Loc.get("ui", partName),
                                "readout", readoutName.get())));
                BoolSetting suffix = (BoolSetting) part.child("include_suffix");
                if (suffix != null) {
                    rows.add(bool(pageId + "_" + p + "_SUFFIX", suffix,
                            () -> Loc.get("ui", "settings.include_suffix"),
                            () -> Loc.get("ui", "settings.desc.suffix", "part", Loc.get("ui", partName))));
                }
            }
            registerNamed(pageId, groups(rows), () -> Loc.get("ui", "readouts." + r),
                    () -> Loc.get("ui", "settings.desc.readout", "readout", Loc.get("ui", "readouts." + r)));
            readoutLinks.add(new ModParams.Link(pageId));
        }
        register(READOUTS, columns(readoutLinks), "settings.page.readouts", "settings.page.readouts",
                "settings.page.readouts_desc");

        // Each event: spoken, kept in the log.
        List<IParam<?>> events = new ArrayList<IParam<?>>();
        for (String e : Events.ALL) {
            CategorySetting page = (CategorySetting) ms.settings.find("events." + e);
            String name = "events." + e;
            events.add(title("ROTPA_EVENT_" + e, () -> Loc.get("ui", name)));
            events.add(bool("ROTPA_EV_" + e + "_ANNOUNCE", (BoolSetting) page.child("announce"),
                    () -> Loc.get("ui", "settings.announce"),
                    () -> Loc.get("ui", "settings.desc.announce", "event", Loc.get("ui", name))));
            events.add(bool("ROTPA_EV_" + e + "_LOG", (BoolSetting) page.child("log"),
                    () -> Loc.get("ui", "settings.log"),
                    () -> Loc.get("ui", "settings.desc.log", "event", Loc.get("ui", name))));
        }
        register(EVENTS, groups(events), "settings.page.events", "settings.page.events", "settings.page.events_desc");

        // The keys, one page per context.
        KeyBindings bindings = KeyBindings.get();
        List<IParam<?>> keyLinks = new ArrayList<IParam<?>>();
        if (bindings == null) {
            ModLog.error("settings page: no key bindings installed; the keys page is empty", null);
        } else {
            for (String c : KeyTables.CONTEXT_ORDER) {
                List<IParam<?>> rows = new ArrayList<IParam<?>>();
                for (InputAction a : bindings.inContext(c)) {
                    rows.add(key("ROTPA_KEY_" + a.id, a));
                }
                if (rows.isEmpty()) {
                    continue;
                }
                String pageId = "ROTPA_KEYS_" + c;
                registerNamed(pageId, columns(rows), () -> Loc.get("ui", "keys.page." + c),
                        () -> Loc.get("ui", "keys.context_desc", "context", Loc.get("ui", "keys.context." + c)));
                keyLinks.add(new ModParams.Link(pageId));
            }
            final KeyBindings kb = bindings;
            ModParams.Button resetAll = new ModParams.Button("ROTPA_KEYS_RESET_ALL", () -> {
                kb.resetAll();
                rotpa.module.Speech.say(Loc.get("ui", "keys.reset_all_done"));
            });
            label("ROTPA_KEYS_RESET_ALL", () -> Loc.get("ui", "keys.reset_all"));
            label("ROTPA_KEYS_RESET_ALL_DESC", () -> Loc.get("ui", "keys.reset_all_desc"));
            keyLinks.add(0, rotp.model.game.IBaseOptsTools.HEADER_SPACER_50);
            keyLinks.add(0, resetAll);
        }
        register(KEYS, columns(keyLinks), "settings.page.keys", "settings.page.keys", "settings.page.keys_desc");

        // The top page.
        List<IParam<?>> top = new ArrayList<IParam<?>>();
        CategorySetting hint = (CategorySetting) global.child(Hints.KIND);
        top.add(bool("ROTPA_TOOLTIPS", ModSettings.get().readTooltips, () -> Loc.get("ui", "settings.read_tooltips"),
                () -> Loc.get("ui", "settings.desc.read_tooltips")));
        top.add(bool("ROTPA_HINTS", (BoolSetting) hint.child("enabled"), () -> Loc.get("ui", "settings.hints"),
                () -> Loc.get("ui", "settings.desc.hints")));
        top.add(rotp.model.game.IBaseOptsTools.HEADER_SPACER_50);
        top.add(new ModParams.Link(PARTS));
        top.add(new ModParams.Link(READOUTS));
        top.add(new ModParams.Link(EVENTS));
        top.add(new ModParams.Link(KEYS));
        register(TOP, columns(top), "menu.settings", "settings.page.button", "settings.page.button_desc");
    }

    private static void registerNamed(String id, List<List<IParam<?>>> columns, Supplier<String> name,
            Supplier<String> description) {
        Page page = new Page(id, columns);
        mine.put(id, page);
        uiMap().put(id, page);
        label(id + "_TITLE", name);
        label(id + "_UI", name);
        label(id + "_UI_DESC", description);
    }

    private static ParamTitle title(String name, Supplier<String> text) {
        label(IBaseOptsTools.HEADERS + name, text);
        return new ParamTitle(name);
    }

    private static ModParams.Bool bool(String name, BoolSetting s, Supplier<String> label,
            Supplier<String> description) {
        label(name, () -> label.get() + ": %1");
        label(name + "_DESC", description);
        return new ModParams.Bool(name, s);
    }

    private static ModParams.Order order(String name, PartOrder order, StringSetting saved, String part,
            Supplier<String> description) {
        label(name, () -> Loc.get("ui", "settings.order") + ": %1");
        label(name + "_DESC", description);
        return new ModParams.Order(name, order, saved, part);
    }

    private static ModParams.Key key(String name, InputAction a) {
        label(name, () -> Loc.get("ui", a.labelKey) + ": %1");
        label(name + "_DESC", () -> Loc.get("ui", "keys.desc", "action", Loc.get("ui", a.labelKey),
                "chord", ModParams.defaultDisplay(a)));
        return new ModParams.Key(name, a);
    }

    // Rows split into columns of at most ROWS, never between a title and its rows.
    private static List<List<IParam<?>>> groups(List<IParam<?>> rows) {
        List<List<IParam<?>>> cols = new ArrayList<List<IParam<?>>>();
        List<IParam<?>> col = new ArrayList<IParam<?>>();
        List<IParam<?>> group = new ArrayList<IParam<?>>();
        for (IParam<?> p : rows) {
            if (p.isTitle() && !group.isEmpty()) {
                col = flush(cols, col, group);
                group = new ArrayList<IParam<?>>();
            }
            group.add(p);
        }
        col = flush(cols, col, group);
        if (!col.isEmpty()) {
            cols.add(col);
        }
        return cols;
    }

    private static List<IParam<?>> flush(List<List<IParam<?>>> cols, List<IParam<?>> col, List<IParam<?>> group) {
        if (!col.isEmpty() && col.size() + group.size() > ROWS) {
            cols.add(col);
            col = new ArrayList<IParam<?>>();
        }
        col.addAll(group);
        return col;
    }

    // Rows in as few columns as fit, each about as long as the others.
    private static List<List<IParam<?>>> columns(List<IParam<?>> rows) {
        List<List<IParam<?>>> cols = new ArrayList<List<IParam<?>>>();
        int count = Math.max(1, (rows.size() + ROWS - 1) / ROWS);
        int per = Math.max(1, (rows.size() + count - 1) / count);
        for (int i = 0; i < rows.size(); i += per) {
            cols.add(new ArrayList<IParam<?>>(rows.subList(i, Math.min(rows.size(), i + per))));
        }
        if (cols.isEmpty()) {
            cols.add(new ArrayList<IParam<?>>());
        }
        return cols;
    }

    // ---- the game's label table ----

    private static void injectLabels() {
        LabelManager lm = LabelManager.current();
        Map<String, byte[]> table = Reflect.get(lm, "labelMap");
        if (table == null) {
            fail("the game's label table was not found", null);
            return;
        }
        for (Map.Entry<String, Supplier<String>> e : labels.entrySet()) {
            String text;
            try {
                text = e.getValue().get();
            } catch (RuntimeException ex) {
                ModLog.error("settings page: label " + e.getKey() + " failed", ex);
                text = e.getKey();
            }
            table.put(e.getKey(), text.getBytes(StandardCharsets.UTF_8));
        }
        labelsIn = lm;
    }

    /** The module is going away: the game gets its own pages back, and keeps nothing of this generation's. */
    public static void uninstall() {
        rotpa.module.keys.KeyCapture.cancel();
        Map<String, AbstractOptionsSubUI> map = installed && !failed ? uiMap() : null;
        if (map != null) {
            // Only what is still this generation's: a newer one may have installed already.
            for (Map.Entry<String, AbstractOptionsSubUI> e : replaced.entrySet()) {
                AbstractOptionsSubUI now = map.get(e.getKey());
                if (now instanceof Host && ((Host) now).original == e.getValue()) {
                    map.put(e.getKey(), e.getValue());
                }
            }
            for (Map.Entry<String, AbstractOptionsSubUI> e : mine.entrySet()) {
                if (map.get(e.getKey()) == e.getValue()) {
                    map.remove(e.getKey());
                }
            }
            forgetInPanels();
        }
        LabelManager lm = LabelManager.current();
        Map<String, byte[]> table = lm == null ? null : Reflect.<Map<String, byte[]>>get(lm, "labelMap");
        if (table != null) {
            for (String k : labels.keySet()) {
                table.remove(k);
            }
        }
        replaced.clear();
        mine.clear();
        labels.clear();
        installed = false;
    }

    // The game's closed option panels keep the last page's parameters: one of
    // the mod's would pin this generation's classes after a reload.
    private static void forgetInPanels() {
        Scrub.all();
    }
}
