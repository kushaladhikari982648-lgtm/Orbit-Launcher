package git.artdeell.mojo.orbit.ui;

import android.content.SharedPreferences;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;

import git.artdeell.mojo.prefs.LauncherPreferences;

/**
 * User-tunable bento tile colours. Layouts tag their tiles with a geometry
 * tag (android:tag), and this walker rebuilds every tagged tile background
 * from the launcher colour preferences, so the "Launcher colour" setting can
 * restyle the interface background and outlines without new resources.
 *
 * Accent gradients (play button, primary actions) are left untouched: the
 * cyan-to-violet gradient stays reserved for primary actions.
 */
public final class BentoTheme {
    public static final int ACCENT = 0xFF38E1FF;
    /** Default tile fill: a lighter shade of black, translucent for wallpapers. */
    public static final int DEFAULT_BACKGROUND = 0xCC141519;
    /** Default hairline outline. */
    public static final int DEFAULT_OUTLINE = 0x30FFFFFF;

    private BentoTheme() { }

    public static int backgroundColor() {
        return pref().getInt("launcher_background_color", DEFAULT_BACKGROUND);
    }

    public static int outlineColor() {
        return pref().getInt("launcher_outline_color", DEFAULT_OUTLINE);
    }

    public static void saveColors(int background, int outline) {
        pref().edit().putInt("launcher_background_color", background)
                .putInt("launcher_outline_color", outline).apply();
    }

    public static void resetColors() {
        pref().edit().remove("launcher_background_color")
                .remove("launcher_outline_color").apply();
    }

    private static SharedPreferences pref() {
        return LauncherPreferences.DEFAULT_PREF;
    }

    private static float dp(View view, float value) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value,
                view.getResources().getDisplayMetrics());
    }

    private static int lift(int color, float amount) {
        int r = color >> 16 & 0xFF, g = color >> 8 & 0xFF, b = color & 0xFF, a = color >>> 24;
        r = Math.min(255, Math.round(r + (255 - r) * amount));
        g = Math.min(255, Math.round(g + (255 - g) * amount));
        b = Math.min(255, Math.round(b + (255 - b) * amount));
        return a << 24 | r << 16 | g << 8 | b;
    }

    /** Rebuild every tagged tile background under {@code root}. Alpha is handled by the fragments. */
    public static void apply(View root) {
        if (root == null) return;
        restyle(root);
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) apply(group.getChildAt(i));
        }
    }

    private static void restyle(View view) {
        Object tag = view.getTag();
        if (!(tag instanceof String) || ((String) tag).isEmpty()) return;
        view.setBackground(backgroundFor(view, (String) tag));
    }

    private static Drawable backgroundFor(View view, String tag) {
        switch (tag) {
            case "bento_tile":
                return solid(view, 22, 1);
            case "bento_chip":
                return solid(view, 14, 1);
            case "bento_row":
                return solid(view, 16, 1);
            case "bento_dock":
                return solid(view, 40, 1);
            case "bento_hero":
                return solid(view, 28, 1);
            case "bento_squircle": {
                StateListDrawable states = new StateListDrawable();
                states.addState(new int[]{android.R.attr.state_pressed}, solid(view, 18, 1, 0.35f, 0xFFFFFFFF, 1f));
                states.addState(new int[]{}, solid(view, 18, 1));
                return states;
            }
            case "bento_squircle_select": {
                StateListDrawable states = new StateListDrawable();
                states.addState(new int[]{android.R.attr.state_selected}, solid(view, 18, 2, 0.22f, ACCENT, 1f));
                states.addState(new int[]{android.R.attr.state_pressed}, solid(view, 18, 1, 0.35f, 0xFFFFFFFF, 1f));
                states.addState(new int[]{}, solid(view, 18, 1));
                return states;
            }
            case "bento_tile_press": {
                StateListDrawable states = new StateListDrawable();
                states.addState(new int[]{android.R.attr.state_pressed}, solid(view, 22, 1.5f, 0.35f, ACCENT, 1f));
                states.addState(new int[]{}, solid(view, 22, 1));
                return states;
            }
            case "bento_nav": {
                StateListDrawable states = new StateListDrawable();
                states.addState(new int[]{android.R.attr.state_selected}, solid(view, 18, 1.5f, 0.22f, ACCENT, 1f));
                states.addState(new int[]{android.R.attr.state_pressed}, solid(view, 18, 1, 0.35f, 0xFFFFFFFF, 1f));
                states.addState(new int[]{-android.R.attr.state_enabled}, flat(0x66565E6E, 18, 0));
                states.addState(new int[]{}, solid(view, 18, 1));
                return states;
            }
            case "bento_choice": {
                StateListDrawable states = new StateListDrawable();
                states.addState(new int[]{android.R.attr.state_pressed}, solid(view, 18, 1.5f, 0.35f, ACCENT, 1f));
                states.addState(new int[]{android.R.attr.state_focused}, solid(view, 18, 1.5f, 0.35f, ACCENT, 1f));
                states.addState(new int[]{}, solid(view, 18, 1));
                return states;
            }
            case "bento_input": {
                StateListDrawable states = new StateListDrawable();
                states.addState(new int[]{android.R.attr.state_focused}, solid(view, 16, 1.5f, 0.12f, ACCENT, 1f));
                states.addState(new int[]{}, solid(view, 16, 1));
                return states;
            }
            default:
                return view.getBackground(); // orbit_panel and unknown tags keep their drawable
        }
    }

    private static GradientDrawable solid(View view, float radiusDp, float strokeDp) {
        return solid(view, radiusDp, strokeDp, 0f, 0, 0f);
    }

    private static GradientDrawable solid(View view, float radiusDp, float strokeDp, float liftAmount, int liftedStroke, float strokeScale) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.RECTANGLE);
        drawable.setCornerRadius(dp(view, radiusDp));
        int fill = backgroundColor();
        drawable.setColor(liftAmount > 0f ? lift(fill, liftAmount) : fill);
        int strokeColor = liftedStroke != 0 ? liftedStroke : outlineColor();
        drawable.setStroke(Math.max(1, (int) (dp(view, strokeDp) * (strokeScale > 0f ? strokeScale : 1f))), strokeColor);
        return drawable;
    }

    private static GradientDrawable flat(int color, float radiusDp, float strokeDp) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.RECTANGLE);
        drawable.setCornerRadius(radiusDp);
        drawable.setColor(color);
        if (strokeDp > 0f) drawable.setStroke(1, DEFAULT_OUTLINE);
        return drawable;
    }
}
