package git.artdeell.mojo.game.renderer.plugins;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.util.Log;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import git.artdeell.mojo.R;
import git.artdeell.mojo.game.renderer.RenderSpec;
import git.artdeell.mojo.game.renderer.RendererNative;
import git.artdeell.mojo.Logger;
import git.artdeell.mojoexec.MojoExec;

/** Experimental adapter for installed FCL/Zalith APK renderer plugins. */
public final class FclRendererPlugin implements RenderSpec {
    public static final String PREFIX = "fcl-apk:";
    private static final String RUSTGL_PACKAGE = "np.com.gurkha.rustgl.plugin";

    /** One user-configurable env entry from the V2 descriptor. */
    public static final class ConfigEntry {
        public final String key;
        public final String kind; // ToggleableEnv, SelectableEnv or CustomizableEnv
        public final String title; // resolved from the plugin's own string resources
        public final String value; // effective default value (null = unset/off)
        public final String rawValue; // descriptor value, kept for file-backed toggles
        public final boolean showToggle;
        public final boolean defaultOn;
        public final List<String> options;
        ConfigEntry(String key, String kind, String title, String value, String rawValue,
                    boolean showToggle, boolean defaultOn, List<String> options) {
            this.key = key; this.kind = kind; this.title = title; this.value = value;
            this.rawValue = rawValue; this.showToggle = showToggle; this.defaultOn = defaultOn; this.options = options;
        }
        public String label() { return title != null && !title.isEmpty() ? title : key; }
    }

    private static String pluginTitle(String packageName, String gl, String fallback) {
        // Match both the official package and its renderer library; keep all other
        // installed plugins' own labels unchanged.
        return RUSTGL_PACKAGE.equals(packageName) && "librustgl.so".equals(gl)
                ? "Rust gl [experimental] (installed plugin)" : fallback;
    }
    private final String packageName, title, libraryDir, gl, egl;
    private final boolean pluginEgl, forceGles;
    private final int glesVersion;
    private final Map<String, String> environment;
    private final List<String> dependencies;
    private final List<ConfigEntry> config;
    private final String minMcVer, maxMcVer;

    private FclRendererPlugin(String pkg, String title, String dir, String gl, String egl,
                              boolean pluginEgl, boolean forceGles, int glesVersion, Map<String, String> env, List<String> deps) {
        this(pkg, title, dir, gl, egl, pluginEgl, forceGles, glesVersion, env, deps,
                Collections.emptyList(), null, null);
    }

    private FclRendererPlugin(String pkg, String title, String dir, String gl, String egl,
                              boolean pluginEgl, boolean forceGles, int glesVersion, Map<String, String> env, List<String> deps,
                              List<ConfigEntry> config, String minMcVer, String maxMcVer) {
        this.packageName = pkg; this.title = title; this.libraryDir = dir;
        this.gl = gl; this.egl = egl; this.pluginEgl = pluginEgl; this.forceGles = forceGles; this.glesVersion = glesVersion;
        this.environment = env; this.dependencies = deps;
        this.config = config; this.minMcVer = minMcVer; this.maxMcVer = maxMcVer;
    }

    /** The plugin package, used as the override key in RendererPluginConfig. */
    public String packageName() { return packageName; }
    /** User-configurable env entries from the V2 descriptor; empty for legacy plugins. */
    public List<ConfigEntry> configEntries() { return config; }

    /**
     * Version constraint check against minMCVer/maxMCVer. Versions without a
     * dotted numeric prefix (snapshots, unknown formats) stay allowed so the
     * check can never brick a launch.
     */
    public boolean supportsVersion(String versionId) {
        if ((minMcVer == null && maxMcVer == null) || versionId == null) return true;
        String numeric = versionId.toLowerCase(java.util.Locale.ROOT).replaceAll("^[a-z]+", "");
        int dash = numeric.indexOf('-');
        if (dash > 0) numeric = numeric.substring(0, dash);
        if (!numeric.matches("[0-9]+(\\.[0-9]+)*")) return true;
        if (minMcVer != null && numeric.matches("[0-9]+(\\.[0-9]+)*") && compareDotted(numeric, minMcVer) < 0) return false;
        if (maxMcVer != null && compareDotted(numeric, maxMcVer) > 0) return false;
        return true;
    }

    private static int compareDotted(String a, String b) {
        if (!b.matches("[0-9]+(\\.[0-9]+)*")) return 0;
        String[] pa = a.split("\\."), pb = b.split("\\.");
        int len = Math.max(pa.length, pb.length);
        for (int i = 0; i < len; i++) {
            int va = i < pa.length ? Integer.parseInt(pa[i]) : 0;
            int vb = i < pb.length ? Integer.parseInt(pb[i]) : 0;
            if (va != vb) return Integer.compare(va, vb);
        }
        return 0;
    }

    private static String metadataString(Context context, ApplicationInfo info, String key) {
        Object value = info.metaData.get(key);
        if (value instanceof String) return (String) value;
        if (value instanceof Integer) {
            try { return context.getPackageManager().getResourcesForApplication(info).getString((Integer) value); }
            catch (Exception e) { Log.w("FclRenderer", "Cannot resolve " + key + " in " + info.packageName, e); }
        }
        return null;
    }

    private static FclRendererPlugin parse(Context ctx, ApplicationInfo info) {
        Bundle meta = info.metaData;
        if (meta == null || info.nativeLibraryDir == null || (info.flags & ApplicationInfo.FLAG_SYSTEM) != 0) return null;
        if (meta.containsKey("fclPlugin_V2")) {
            FclRendererPlugin v2 = parseV2(ctx, info);
            if (v2 != null) return v2;
        }
        if (!meta.getBoolean("fclPlugin", false) && !meta.getBoolean("zalithRendererPlugin", false)) return null;
        String renderer = metadataString(ctx, info, "renderer"), description = metadataString(ctx, info, "des"), envString = metadataString(ctx, info, "pojavEnv");
        if (renderer == null || info.nativeLibraryDir == null) return null;
        if (description == null || description.isEmpty()) description = info.packageName;
        if (envString == null) envString = "";
        String[] parts = RendererPluginPolicy.legacyRenderer(renderer);
        if (parts == null) return null;
        String egl = parts[2];
        boolean pluginEgl = egl.startsWith("/") || egl.equals(parts[1]);
        if (egl.startsWith("/")) egl = egl.substring(1);
        if (!RendererPluginPolicy.libraryName(egl)) return null;
        File directory = new File(info.nativeLibraryDir);
        if (!new File(directory, parts[1]).isFile() || (pluginEgl && !new File(directory, egl).isFile())) return null;
        Map<String, String> env = new LinkedHashMap<>();
        String rendererId = parts[0];
        List<String> dependencies = new ArrayList<>();
        for (String entry : envString.split(":")) {
            int eq = entry.indexOf('=');
            if (eq <= 0) continue;
            String key = entry.substring(0, eq), value = entry.substring(eq + 1);
            if (!key.matches("[A-Za-z_][A-Za-z0-9_]*") || value.indexOf('\0') >= 0) return null;
            if ("POJAV_RENDERER".equals(key)) { rendererId = value; continue; }
            if ("DLOPEN".equals(key)) {
                for (String dep : value.split(",")) {
                    if (!RendererPluginPolicy.libraryName(dep) || !new File(directory, dep).isFile()) return null;
                    dependencies.add(dep);
                }
            } else if ("MESA_LIBRARY".equals(key) || "LIB_MESA_NAME".equals(key)) {
                if (!RendererPluginPolicy.libraryName(value) || !new File(directory, value).isFile()) return null;
                env.put(key, new File(directory, value).getAbsolutePath());
            } else if (!key.equals("LD_PRELOAD") && !key.equals("LD_LIBRARY_PATH")) {
                env.put(key, value);
            }
        }
        if (rendererId != null && !rendererId.isEmpty()) env.put("POJAV_RENDERER", rendererId);
        if (!env.containsKey("LIBGL_ES")) env.put("LIBGL_ES", defaultGlesVersion(rendererId));
        String label;
        try { label = ctx.getPackageManager().getApplicationLabel(info).toString(); }
        catch (RuntimeException e) { label = info.packageName; }
        return new FclRendererPlugin(info.packageName, pluginTitle(info.packageName, parts[1], description + " (" + label + ")"), directory.getAbsolutePath(), parts[1], egl, pluginEgl, RendererPluginPolicy.forceGles(rendererId, pluginEgl), glesVersion(env), env, dependencies);
    }

    private static String defaultGlesVersion(String rendererId) {
        return rendererId != null && rendererId.toLowerCase(java.util.Locale.ROOT).startsWith("opengles2") ? "2" : "3";
    }

    private static int glesVersion(Map<String, String> env) {
        return "2".equals(env.get("LIBGL_ES")) ? 2 : 3;
    }

    private static String string(JsonObject object, String key) {
        JsonElement element = object.get(key);
        return element != null && element.isJsonPrimitive() && element.getAsJsonPrimitive().isString() ? element.getAsString() : null;
    }
    private static String pluginFile(String value) {
        if (value != null && value.startsWith("**|")) value = value.substring(3);
        else return null;
        return RendererPluginPolicy.libraryName(value) ? value : null;
    }
    private static String envValue(String value, File dir) {
        if (value != null && value.startsWith("**|")) {
            String name = pluginFile(value);
            return name != null && new File(dir, name).isFile() ? new File(dir, name).getAbsolutePath() : null;
        }
        return value;
    }

    /** Resolve a descriptor title MetaString against the plugin's own resources. */
    private static String configTitle(Context context, ApplicationInfo info, JsonElement title) {
        if (title == null || !title.isJsonObject()) return null;
        JsonElement key = title.getAsJsonObject().get("key");
        if (key == null || !key.isJsonPrimitive()) return null;
        try {
            android.content.res.Resources resources = context.getPackageManager().getResourcesForApplication(info);
            int id = resources.getIdentifier(key.getAsString(), "string", info.packageName);
            if (id != 0) return resources.getString(id);
        } catch (Exception ignored) { /* Fall back to the env key. */ }
        return null;
    }

    /** Parse the public Zalith renderer-v2 descriptor and use its declared defaults. */
    private static FclRendererPlugin parseV2(Context context, ApplicationInfo info) {
        try {
            String json = metadataString(context, info, "fclPlugin_V2");
            if (json == null || json.length() > 65536) return null;
            JsonObject config = new JsonParser().parse(json).getAsJsonObject();
            File dir = new File(info.nativeLibraryDir);
            String gl = pluginFile(string(config, "rendererGLPath"));
            String eglPath = string(config, "rendererEGLPath");
            String eglPlugin = pluginFile(eglPath);
            boolean pluginEgl = eglPlugin != null;
            String egl = pluginEgl ? eglPlugin : eglPath;
            if (gl == null || !RendererPluginPolicy.libraryName(egl) || !new File(dir, gl).isFile() || (pluginEgl && !new File(dir, egl).isFile())) return null;
            String minMcVer = string(config, "minMCVer"), maxMcVer = string(config, "maxMCVer");
            List<String> deps = new ArrayList<>();
            JsonArray libraries = config.has("dlopenLibPaths") && config.get("dlopenLibPaths").isJsonArray() ? config.getAsJsonArray("dlopenLibPaths") : new JsonArray();
            if (libraries.size() > 64) return null;
            for (JsonElement item : libraries) {
                if (!item.isJsonPrimitive() || !item.getAsJsonPrimitive().isString()) return null;
                String name = pluginFile(item.getAsString());
                if (name == null || !new File(dir, name).isFile()) return null;
                deps.add(name);
            }
            Map<String, String> overrides = RendererPluginConfig.overrides(context, info.packageName);
            List<ConfigEntry> configEntries = new ArrayList<>();
            Map<String, String> env = new LinkedHashMap<>();
            JsonArray entries = config.has("env") && config.get("env").isJsonArray() ? config.getAsJsonArray("env") : new JsonArray();
            if (entries.size() > 128) return null;
            for (JsonElement item : entries) {
                if (!item.isJsonObject()) return null;
                JsonObject entry = item.getAsJsonObject();
                String type = string(entry, "type"), key = string(entry, "key"), value = null;
                if (key == null || !key.matches("[A-Za-z_][A-Za-z0-9_]*")) return null;
                String title = configTitle(context, info, entry.get("title"));
                String rawValue = null;
                boolean configurable = false, showToggle = false, defaultOn = true;
                List<String> options = null;
                if ("NormalEnv".equals(type)) value = string(entry, "value");
                else if ("ToggleableEnv".equals(type)) {
                    rawValue = string(entry, "value");
                    defaultOn = !entry.has("toggle") || entry.get("toggle").getAsBoolean();
                    value = defaultOn ? rawValue : null;
                    configurable = true; showToggle = true;
                } else if ("SelectableEnv".equals(type)) {
                    // check: true/false is the switch default, null hides the switch
                    // and always enables the variable. items carries defaultValue + values.
                    JsonElement check = entry.get("check");
                    showToggle = check != null && !check.isJsonNull();
                    defaultOn = showToggle && check.getAsBoolean();
                    if (!entry.has("items") || !entry.get("items").isJsonObject()) return null;
                    JsonObject items = entry.getAsJsonObject("items");
                    String def = string(items, "defaultValue");
                    options = new ArrayList<>();
                    JsonArray values = items.has("values") && items.get("values").isJsonArray() ? items.getAsJsonArray("values") : new JsonArray();
                    for (JsonElement option : values) {
                        if (!option.isJsonPrimitive() || !option.getAsJsonPrimitive().isString()) return null;
                        String optionValue = option.getAsString();
                        if (optionValue.length() > 256 || optionValue.indexOf('\0') >= 0) return null;
                        options.add(optionValue);
                    }
                    if (def != null && !options.contains(def)) options.add(0, def);
                    value = defaultOn ? def : null;
                    configurable = true;
                } else if ("CustomizableEnv".equals(type)) {
                    value = string(entry, "defaultValue");
                    configurable = true;
                } else return null;
                // Apply the user's saved override; invalid ones fall back to the default.
                if (configurable && overrides.containsKey(key)) {
                    String override = overrides.get(key);
                    if ("ToggleableEnv".equals(type)) {
                        if ("true".equals(override)) value = rawValue;
                        else if ("false".equals(override)) value = null;
                    } else if ("SelectableEnv".equals(type)) {
                        if ("false".equals(override) && !options.contains("false")) value = null;
                        else if (options != null && options.contains(override)) value = override;
                    } else if ("CustomizableEnv".equals(type)) {
                        value = override.isEmpty() ? null : override;
                    }
                }
                if (configurable) configEntries.add(new ConfigEntry(key, type, title, value, rawValue, showToggle, defaultOn, options));
                if (value != null && !key.equals("POJAV_RENDERER") && !key.equals("LD_PRELOAD") && !key.equals("LD_LIBRARY_PATH")) {
                    value = envValue(value, dir);
                    if (value == null || value.indexOf('\0') >= 0) return null;
                    env.put(key, value);
                }
            }
            String rendererId = string(config, "rendererId");
            if (!env.containsKey("LIBGL_ES")) env.put("LIBGL_ES", defaultGlesVersion(rendererId));
            if (rendererId != null && !rendererId.isEmpty()) env.put("POJAV_RENDERER", rendererId);
            String title = string(config, "displayName");
            if (title == null || title.isEmpty()) title = info.packageName;
            String label = context.getPackageManager().getApplicationLabel(info).toString();
            return new FclRendererPlugin(info.packageName, pluginTitle(info.packageName, gl, title + " (" + label + ")"), dir.getAbsolutePath(), gl, egl, pluginEgl, RendererPluginPolicy.forceGles(rendererId, pluginEgl), glesVersion(env), env, deps, configEntries, minMcVer, maxMcVer);
        } catch (RuntimeException e) {
            Log.w("FclRenderer", "Invalid V2 descriptor from " + info.packageName, e);
            return null;
        }
    }

    public static List<FclRendererPlugin> discover(Context ctx) {
        List<FclRendererPlugin> plugins = new ArrayList<>();
        try {
            for (ApplicationInfo info : ctx.getPackageManager().getInstalledApplications(PackageManager.GET_META_DATA)) {
                try {
                    FclRendererPlugin plugin = parse(ctx, info);
                    if (plugin != null) plugins.add(plugin);
                } catch (RuntimeException e) { Log.w("FclRenderer", "Skipping invalid plugin " + info.packageName, e); }
            }
        } catch (RuntimeException e) { Log.w("FclRenderer", "Could not discover plugins", e); }
        Collections.sort(plugins, (a, b) -> a.title.compareToIgnoreCase(b.title));
        return plugins;
    }

    public static FclRendererPlugin find(Context ctx, String id) {
        if (id == null || !id.startsWith(PREFIX)) return null;
        try {
            ApplicationInfo info = ctx.getPackageManager().getApplicationInfo(id.substring(PREFIX.length()), PackageManager.GET_META_DATA);
            return parse(ctx, info);
        } catch (PackageManager.NameNotFoundException | RuntimeException e) { return null; }
    }

    public String label() { return title; }
    @Override public boolean compatibleDevice(Context context) { return true; }
    @Override public String name() { return title; }
    @Override public int displayName() { return R.string.fcl_plugin_renderer; }
    @Override public String tag() { return PREFIX + packageName; }
    @Override public String library() { return new File(libraryDir, gl).getAbsolutePath(); }
    @Override public String librarySearchPath() { return libraryDir; }
    @Override public void setupEnvironment(Context context, Map<String, String> env) { env.putAll(environment); }
    @Override public boolean setupRenderer() {
        try {
            Logger.appendToLog("Renderer plugin: " + packageName + "; EGL=" + egl + "; GL=" + gl);
            for (String dep : dependencies) {
                if (!RendererNative.loadDependencyInNamespace(new File(libraryDir, dep).getAbsolutePath())) {
                    Logger.appendToLog("Renderer plugin dependency failed: " + dep + "; check logcat for linker details.");
                    return false;
                }
            }
            // Many plugins, including official MobileGlues, export GL and EGL
            // from the same library. Loading that library first in another
            // namespace creates two incompatible copies of its GL state.
            File pluginEgl = new File(libraryDir, egl);
            String eglPath = this.pluginEgl ? pluginEgl.getAbsolutePath() : egl;
            RendererNative.clearGlLibrary();
            boolean loaded = MojoExec.prepareEgl(eglPath, this.pluginEgl, forceGles, forceGles ? glesVersion : 0);
            if (!loaded) { Log.e("FclRenderer", "Cannot load EGL " + eglPath); Logger.appendToLog("Renderer plugin EGL failed: " + eglPath); return false; }
            if (this.pluginEgl && gl.equals(egl)) {
                if (!RendererNative.usePreparedEglForGl()) {
                    Logger.appendToLog("Renderer plugin could not reuse its EGL library for GL.");
                    return false;
                }
            } else if (!RendererNative.setGlLibraryInNamespace(library())) {
                Log.e("FclRenderer", "Cannot load separate GL library " + library());
                Logger.appendToLog("Renderer plugin GL load failed: " + library() + "; check logcat for linker details.");
                return false;
            }
            Log.i("FclRenderer", "Loaded " + packageName + " EGL=" + eglPath + " GL=" + library());
            return true;
        } catch (RuntimeException | LinkageError e) {
            Log.e("FclRenderer", "Failed to load plugin " + packageName, e);
            return false;
        }
    }
}
