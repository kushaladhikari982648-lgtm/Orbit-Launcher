package git.artdeell.mojo.game.renderer.plugins;

import android.content.Context;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Persists per-plugin renderer env overrides chosen in the config UI. One
 * preference JSON per plugin package; every value is re-validated when parsed
 * so a hand-edited preference can never inject unsafe environment content.
 */
public final class RendererPluginConfig {
    private static final String PREFIX = "fcl_plugin_env_";
    private static final int MAX_KEYS = 128;
    private static final int MAX_VALUE = 256;

    private RendererPluginConfig() { }

    private static String prefKey(String pkg) {
        return pkg != null && pkg.matches("[A-Za-z0-9_.]+") ? PREFIX + pkg : null;
    }

    /** Saved overrides for a plugin: env key to raw string value. */
    public static Map<String, String> overrides(Context context, String pkg) {
        Map<String, String> map = new LinkedHashMap<>();
        String key = prefKey(pkg);
        if (key == null) return map;
        String raw = git.artdeell.mojo.prefs.LauncherPreferences.DEFAULT_PREF.getString(key, null);
        if (raw == null || raw.length() > 65536) return map;
        try {
            JsonObject object = JsonParser.parseString(raw).getAsJsonObject();
            int count = 0;
            for (Map.Entry<String, JsonElement> entry : object.entrySet()) {
                if (++count > MAX_KEYS) break;
                String envKey = entry.getKey(), value = entry.getValue() != null && entry.getValue().isJsonPrimitive()
                        ? entry.getValue().getAsString() : null;
                if (envKey.matches("[A-Za-z_][A-Za-z0-9_]*") && value != null && value.length() <= MAX_VALUE
                        && value.indexOf('\0') < 0) {
                    map.put(envKey, value);
                }
            }
        } catch (RuntimeException ignored) { /* Corrupt overrides behave as unset. */ }
        return map;
    }

    /**
     * Store one override. Values are validated per entry kind:
     * toggles only true/false, selectable only one of the descriptor options,
     * custom any short string; an empty string clears a custom value and a
     * null override resets to the descriptor default.
     */
    public static void setOverride(Context context, String pkg, String key, String kind,
                                   String value, List<String> options) {
        String pref = prefKey(pkg);
        if (pref == null || key == null || !key.matches("[A-Za-z_][A-Za-z0-9_]*")) return;
        if ("ToggleableEnv".equals(kind)) {
            if (value != null && !"true".equals(value) && !"false".equals(value)) return;
        } else if ("SelectableEnv".equals(kind)) {
            if (value != null && options != null && !options.contains(value)) return;
        } else if (!"CustomizableEnv".equals(kind)) {
            return;
        }
        if (value != null && (value.length() > MAX_VALUE || value.indexOf('\0') >= 0)) return;
        Map<String, String> map = overrides(context, pkg);
        if (value == null) map.remove(key); else map.put(key, value);
        JsonObject object = new JsonObject();
        for (Map.Entry<String, String> entry : map.entrySet()) object.addProperty(entry.getKey(), entry.getValue());
        git.artdeell.mojo.prefs.LauncherPreferences.DEFAULT_PREF.edit().putString(pref, object.toString()).apply();
    }

    /** Removes every override stored for a plugin. */
    public static void clearAll(Context context, String pkg) {
        String pref = prefKey(pkg);
        if (pref != null) git.artdeell.mojo.prefs.LauncherPreferences.DEFAULT_PREF.edit().remove(pref).apply();
    }
}
