package dev.tabstyle.common;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * The menu texts. Read straight from this jar, because Minecraft 1.8.9 without extra mods does not load language files
 * of mods, and the same way everywhere keeps all versions alike.
 */
public final class Lang {
    private static final String FALLBACK = "en_us";
    private static final Map<String, String> MAIN = new HashMap<>();
    private static final Map<String, Map<String, String>> FILES = new HashMap<>();

    static {
        MAIN.put("de", "de_de");
        MAIN.put("fr", "fr_fr");
        MAIN.put("es", "es_es");
        MAIN.put("pl", "pl_pl");
    }

    private Lang() {
    }

    public static String tr(String key, Object... args) {
        String language = TabStyle.platform() == null ? FALLBACK : TabStyle.platform().language().toLowerCase(Locale.ROOT);
        String text = file(language).get(key);
        if (text == null) {
            // Every kind of German, French, Spanish and so on falls back to the main one.
            String family = language.length() > 2 ? language.substring(0, 2) : language;
            text = MAIN.containsKey(family) ? file(MAIN.get(family)).get(key) : null;
        }
        if (text == null) {
            text = file(FALLBACK).get(key);
        }
        if (text == null) {
            return key;
        }
        if (args.length == 0) {
            return text;
        }
        try {
            return String.format(Locale.ROOT, text, args);
        } catch (RuntimeException e) {
            return text;
        }
    }

    /** All texts of one language, for versions that need them added to the game's own table. */
    public static Map<String, String> file(String language) {
        synchronized (FILES) {
            Map<String, String> file = FILES.get(language);
            if (file == null) {
                file = read(language);
                FILES.put(language, file);
            }
            return file;
        }
    }

    private static Map<String, String> read(String language) {
        Map<String, String> out = new HashMap<>();
        if (!language.matches("[a-z0-9_]+")) {
            return out;
        }
        try (InputStream in = Lang.class.getResourceAsStream("/assets/tabstyle/lang/" + language + ".json")) {
            if (in == null) {
                return out;
            }
            try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                JsonObject json = new Gson().fromJson(reader, JsonObject.class);
                if (json != null) {
                    for (Map.Entry<String, JsonElement> e : json.entrySet()) {
                        if (e.getValue().isJsonPrimitive()) {
                            out.put(e.getKey(), e.getValue().getAsString());
                        }
                    }
                }
            }
        } catch (Exception e) {
            Log.warn("Could not read the " + language + " texts", e);
        }
        return out;
    }
}
