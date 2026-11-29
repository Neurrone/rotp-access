package rotpa.module;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import rotpa.contracts.ModLog;
import rotpa.core.loc.FlatJson;
import rotpa.core.loc.Loc;

/**
 * Loads the mod's own strings from module-jar resources
 * (locale/&lt;game language dir&gt;/&lt;table&gt;.json) into core's {@link Loc}:
 * English always as the per-key fallback, plus the game's current language
 * when the mod has a file for it. The game's language is a live option, so
 * {@link #tick()} polls it and reinstalls on change. Adding a language is
 * adding its files under the game's language directory name ("de", "zh2").
 */
final class Locales {
    private Locales() {
    }

    private static final String[] TABLES = {"ui"};

    /** Called once from module load, before anything speaks. */
    static void load() {
        Map<String, Map<String, String>> en = read(Loc.FALLBACK_LANGUAGE);
        if (en.isEmpty()) {
            ModLog.error("no English locale tables in the module jar; mod strings will read as keys", null);
        }
        Loc.installFallback(en);
        install(gameLanguage());
    }

    /** Per-frame poll: a field read and a string compare. */
    static void tick() {
        String lang = gameLanguage();
        if (!lang.equals(Loc.language())) {
            install(lang);
        }
    }

    private static void install(String lang) {
        if (Loc.FALLBACK_LANGUAGE.equals(lang)) {
            Loc.install(lang, Collections.<String, Map<String, String>>emptyMap());
        } else {
            Map<String, Map<String, String>> tables = read(lang);
            Loc.install(lang, tables);
            if (tables.isEmpty()) {
                ModLog.info("no mod locale tables for '" + lang + "'; mod strings fall back to English");
            }
        }
        ModLog.info("locale installed: " + lang);
    }

    // The game's language directory ("en", "fr", "zh2"); English while the
    // game has none selected yet.
    static String gameLanguage() {
        String dir = rotp.util.LanguageManager.selectedLanguageDir();
        return dir == null || dir.isEmpty() ? Loc.FALLBACK_LANGUAGE : dir;
    }

    private static Map<String, Map<String, String>> read(String lang) {
        Map<String, Map<String, String>> tables = new HashMap<String, Map<String, String>>();
        for (String table : TABLES) {
            String path = "locale/" + lang + "/" + table + ".json";
            InputStream in = Locales.class.getClassLoader().getResourceAsStream(path);
            if (in == null) {
                continue; // an untranslated language; load() flags a missing English set
            }
            try {
                tables.put(table, FlatJson.parse(readAll(in)));
            } catch (Exception e) {
                ModLog.error("failed to load locale table " + path, e);
            }
        }
        return tables;
    }

    private static String readAll(InputStream in) throws IOException {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) != -1) {
                out.write(buf, 0, n);
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        } finally {
            in.close();
        }
    }
}
