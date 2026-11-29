package rotpa.module.settings;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import rotpa.contracts.ModLog;
import rotpa.core.graph.AnnouncementKinds;
import rotpa.core.graph.ControlType;
import rotpa.core.graph.ControlTypes;
import rotpa.core.graph.GraphAnnouncer;
import rotpa.core.graph.GraphBuilder;
import rotpa.core.loc.FlatJson;
import rotpa.core.settings.Announcements;
import rotpa.core.settings.CategorySetting;
import rotpa.core.settings.Setting;
import rotpa.core.settings.Settings;

/**
 * The mod's global preferences: the setting tree, kept in
 * {@code <game folder>\mods\rotp-access\settings.json} (the game folder is
 * where the game jar lives, {@code Rotp.jarPath()}: devgame\ for a dev launch,
 * the install for a player). Shared by every player of every game; per-player
 * state lives in each save's sidecar. Built fresh by every module generation
 * and re-read from the file, so a reload keeps what the player set. Every
 * change is written at once.
 */
public final class ModSettings {
    private static ModSettings current;

    public final Settings settings;
    public final Announcements announcements;
    /** Whether a control's tooltip is read after it when focus lands on it. */
    public final rotpa.core.settings.BoolSetting readTooltips;

    private ModSettings() {
        CategorySetting root = new CategorySetting("settings", Setting.loc("menu.settings"));
        CategorySetting general = root.add(new CategorySetting("general", Setting.loc("settings.general")));
        general.sortPriority = -1;
        readTooltips = general.add(new rotpa.core.settings.BoolSetting("read_tooltips",
                Setting.loc("settings.read_tooltips"), true));
        announcements = new Announcements(root);
        declareReadouts(announcements);
        settings = new Settings(root);
    }

    public static ModSettings get() {
        return current;
    }

    static File file() {
        return new File(new File(new File(rotp.Rotp.jarPath(), "mods"), "rotp-access"), "settings.json");
    }

    /** Build this generation's settings, restore the saved values, and hand the navigator the part settings. */
    public static ModSettings load() {
        ModSettings s = new ModSettings();
        s.settings.load(read());
        s.settings.setWriter(ModSettings::write);
        current = s;
        GraphAnnouncer.partPolicy = s.announcements;
        rotpa.core.nav.GraphNavigator.readTooltips = s.readTooltips::get;
        return s;
    }

    // Every readout the mod speaks, with its parts in their default order:
    // what the settings let the player reorder and silence.
    private static void declareReadouts(Announcements a) {
        for (ControlType type : ControlTypes.ALL) {
            List<String> parts = new ArrayList<String>(Arrays.asList(type.order));
            if (type.common == null) {
                parts.remove(AnnouncementKinds.ROLE); // a type with no role word
            }
            // Last: what the control's other clicks do (the usage-hint switch is this part's global "speak").
            parts.add(rotpa.module.game.Hints.KIND);
            a.readout(Announcements.READOUTS, type.key, parts);
        }
        a.readout(Announcements.READOUTS, GraphBuilder.CONTAINER_READOUT,
                Arrays.asList(AnnouncementKinds.LABEL, AnnouncementKinds.ROLE));
        for (String event : Events.ALL) {
            a.event(event, Collections.<String>emptyList());
        }
    }

    private static Map<String, String> read() {
        File file = file();
        if (!file.isFile()) {
            return new LinkedHashMap<String, String>();
        }
        String text;
        try {
            text = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
        } catch (IOException e) {
            ModLog.error("settings: reading " + file.getAbsolutePath() + " failed; starting from defaults", e);
            return new LinkedHashMap<String, String>();
        }
        try {
            return FlatJson.parse(text);
        } catch (IllegalArgumentException e) {
            // Kept aside, not overwritten by the next change.
            File aside = new File(file.getParentFile(), "settings.broken.json");
            ModLog.error("settings: " + file.getAbsolutePath() + " is not valid (" + e.getMessage()
                    + "); moved to " + aside.getName() + ", starting from defaults", null);
            try {
                Files.move(file.toPath(), aside.toPath(), StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException io) {
                ModLog.error("settings: moving the broken file aside failed", io);
            }
            return new LinkedHashMap<String, String>();
        }
    }

    // Written whole to a temporary file, then moved over the old one, so a
    // crash mid-write never leaves half a file.
    private static void write(Map<String, String> saved) {
        File file = file();
        File dir = file.getParentFile();
        File tmp = new File(dir, "settings.json.tmp");
        try {
            Files.createDirectories(dir.toPath());
            Files.write(tmp.toPath(), FlatJson.write(saved).getBytes(StandardCharsets.UTF_8));
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            ModLog.error("settings: writing " + file.getAbsolutePath() + " failed", e);
        }
    }
}
