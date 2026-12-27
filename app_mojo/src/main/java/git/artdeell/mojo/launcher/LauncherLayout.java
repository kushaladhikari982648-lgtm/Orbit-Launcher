package git.artdeell.mojo.launcher;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.preference.PreferenceManager;

import git.artdeell.mojo.R;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Persistent, screen-independent description of the buttons on the launcher dashboard. */
public final class LauncherLayout {
    public static final String PREF_LAYOUT = "launcher_custom_buttons_v1";
    public static final String PREF_OPACITY = "launcher_panel_opacity";
    public static final String PREF_TRANSPARENCY = "launcher_transparency_enabled";
    public static final int MAX_BUTTONS = 24;

    private static final List<Action> ACTIONS = Collections.unmodifiableList(Arrays.asList(
            new Action("play", R.string.main_play, R.drawable.ic_px_zap),
            new Action("versions", R.string.launcher_profile_heading, R.drawable.orbit_modern_versions),
            new Action("edit_profile", R.string.launcher_edit_profile, R.drawable.ic_px_edit),
            new Action("accounts", R.string.launcher_accounts, R.drawable.ic_px_accounts),
            new Action("mods", R.string.launcher_mods, R.drawable.orbit_modern_mods),
            new Action("modpacks", R.string.launcher_modpacks, R.drawable.orbit_modern_mods),
            new Action("settings", R.string.launcher_settings, R.drawable.orbit_modern_settings),
            new Action("custom_controls", R.string.mcl_option_customcontrol, R.drawable.orbit_tool_gamepad),
            new Action("install_jar", R.string.main_install_jar_file, R.drawable.orbit_tool_java_run),
            new Action("open_files", R.string.mcl_button_open_directory, R.drawable.orbit_tool_folder),
            new Action("share_logs", R.string.main_share_logs, R.drawable.orbit_tool_sharelog),
            new Action("wallpaper", R.string.launcher_video_background, R.drawable.orbit_tool_image),
            new Action("news", R.string.mcl_tab_wiki, R.drawable.orbit_tool_book),
            new Action("discord", R.string.launcher_discord, R.drawable.orbit_social_compact),
            new Action("home", R.string.launcher_home, R.drawable.orbit_modern_home),
            new Action("launcher_editor", R.string.launcher_edit_layout, R.drawable.ic_px_edit)
    ));

    private LauncherLayout() {}

    /** An action that can be placed on the dashboard. */
    public static final class Action {
        private final String id;
        private final int labelResource;
        private final int iconResource;

        Action(String id, int labelResource, int iconResource) {
            this.id = id;
            this.labelResource = labelResource;
            this.iconResource = iconResource;
        }

        public String getId() { return id; }
        public int getIconResource() { return iconResource; }
        public String getLabel(Context context) { return context.getString(labelResource); }
    }

    /** A button position is stored as a center point between zero and one. */
    public static final class ButtonSpec {
        public String action;
        public String label;
        public float x;
        public float y;

        public ButtonSpec(String action, String label, float x, float y) {
            this.action = action == null ? "" : action;
            this.label = label == null ? "" : label;
            this.x = clamp(x);
            this.y = clamp(y);
        }

        public ButtonSpec copy() {
            return new ButtonSpec(action, label, x, y);
        }

        private JSONObject toJson() throws JSONException {
            JSONObject object = new JSONObject();
            object.put("action", action);
            object.put("label", label);
            object.put("x", x);
            object.put("y", y);
            return object;
        }
    }

    public static List<Action> getActions() { return ACTIONS; }

    public static Action findAction(String id) {
        for (Action action : ACTIONS) {
            if (action.id.equals(id)) return action;
        }
        return null;
    }

    public static List<ButtonSpec> load(Context context) {
        List<ButtonSpec> result = new ArrayList<>();
        String stored = preferences(context).getString(PREF_LAYOUT, "");
        if (stored == null || stored.length() == 0) return result;
        try {
            JSONArray buttons = new JSONObject(stored).optJSONArray("buttons");
            if (buttons == null) return result;
            for (int i = 0; i < buttons.length() && result.size() < MAX_BUTTONS; i++) {
                JSONObject object = buttons.optJSONObject(i);
                if (object == null) continue;
                Action action = findAction(object.optString("action", ""));
                if (action == null) continue;
                String label = object.optString("label", action.getLabel(context));
                result.add(new ButtonSpec(action.id, label,
                        (float) object.optDouble("x", 0.5), (float) object.optDouble("y", 0.5)));
            }
        } catch (JSONException ignored) {
            // A damaged preference should not prevent the launcher from opening.
        }
        return result;
    }

    public static boolean save(Context context, List<ButtonSpec> buttons) {
        try {
            JSONArray array = new JSONArray();
            for (ButtonSpec button : buttons) {
                if (button == null || findAction(button.action) == null) continue;
                if (array.length() >= MAX_BUTTONS) break;
                ButtonSpec clean = button.copy();
                if (clean.label.length() > 48) clean.label = clean.label.substring(0, 48);
                array.put(clean.toJson());
            }
            JSONObject root = new JSONObject();
            root.put("buttons", array);
            return preferences(context).edit().putString(PREF_LAYOUT, root.toString()).commit();
        } catch (JSONException e) {
            return false;
        }
    }

    public static int getOpacity(Context context) {
        return Math.max(15, Math.min(100, preferences(context).getInt(PREF_OPACITY, 80)));
    }

    public static void setOpacity(Context context, int opacity) {
        preferences(context).edit().putInt(PREF_OPACITY, Math.max(15, Math.min(100, opacity))).apply();
    }

    public static boolean isTransparencyEnabled(Context context) {
        return preferences(context).getBoolean(PREF_TRANSPARENCY, true);
    }

    private static SharedPreferences preferences(Context context) {
        return PreferenceManager.getDefaultSharedPreferences(context.getApplicationContext());
    }

    private static float clamp(float value) {
        if (Float.isNaN(value) || Float.isInfinite(value)) return 0.5f;
        return Math.max(0.05f, Math.min(0.95f, value));
    }
}
