package git.artdeell.mojo.prefs.screens;

import android.os.Bundle;

import androidx.preference.SwitchPreferenceCompat;

import git.artdeell.mojo.R;
import git.artdeell.mojo.Tools;
import git.artdeell.mojo.launcher.LauncherEditorFragment;
import git.artdeell.mojo.launcher.LauncherLayout;
import git.artdeell.mojo.updates.AppUpdateChecker;
import git.artdeell.mojo.prefs.CustomSeekBarPreference;

/** Launcher-specific dashboard and appearance preferences. */
public class LauncherPreferenceLauncherFragment extends LauncherPreferenceFragment {
    @Override
    public void onCreatePreferences(Bundle bundle, String rootKey) {
        addPreferencesFromResource(R.xml.pref_launcher);
        CustomSeekBarPreference opacity = requirePreference("launcher_panel_opacity",
                CustomSeekBarPreference.class);
        opacity.setSuffix(" %");
        opacity.setValue(LauncherLayout.getOpacity(requireContext()));
        SwitchPreferenceCompat transparency = requirePreference("launcher_transparency_enabled",
                SwitchPreferenceCompat.class);
        transparency.setChecked(LauncherLayout.isTransparencyEnabled(requireContext()));
        requirePreference("edit_launcher_layout").setOnPreferenceClickListener(preference -> {
            Tools.swapFragment(getLauncherActivity(), LauncherEditorFragment.class,
                    LauncherEditorFragment.TAG, null);
            return true;
        });
        requirePreference("launcher_colour").setOnPreferenceClickListener(preference -> {
            showLauncherColourDialog();
            return true;
        });
        requirePreference("launcher_download_site").setOnPreferenceClickListener(preference -> {
            Tools.openURL(getLauncherActivity(), AppUpdateChecker.DOWNLOAD_SITE_URL);
            return true;
        });
    }
    /** Launcher colour: swatch pickers for the interface background and outlines. */
    private void showLauncherColourDialog() {
        int[] swatches = {0xFF000000, 0xFF101114, 0xFF17181D, 0xFF1E2025, 0xFF26282E,
                0xFF12151F, 0xFF1D2A4A, 0xFF2A1B36, 0xFF12322E, 0xFF808088, 0xFFFFFFFF};
        android.widget.LinearLayout column = new android.widget.LinearLayout(requireContext());
        column.setOrientation(android.widget.LinearLayout.VERTICAL);
        int pad = (int) (16 * getResources().getDisplayMetrics().density);
        column.setPadding(pad, pad / 2, pad, 0);

        column.addView(swatchLabel(R.string.launcher_colour_background));
        column.addView(swatchRow(swatches, true));
        column.addView(swatchLabel(R.string.launcher_colour_outline));
        column.addView(swatchRow(swatches, false));

        new androidx.appcompat.app.AlertDialog.Builder(requireContext())
                .setTitle(R.string.launcher_colour_title)
                .setView(column)
                .setNeutralButton(R.string.launcher_colour_reset, (dialog, which) -> {
                    git.artdeell.mojo.orbit.ui.BentoTheme.resetColors();
                    applyLauncherColours();
                })
                .setPositiveButton(android.R.string.ok, (dialog, which) -> {
                    applyLauncherColours();
                    if (isAdded() && getActivity() != null) getActivity().recreate();
                }).show();
    }

    private android.widget.TextView swatchLabel(int textRes) {
        android.widget.TextView label = new android.widget.TextView(requireContext());
        label.setText(textRes);
        label.setTextColor(0xFFF4F5F7);
        label.setAllCaps(true);
        label.setTextSize(12);
        int pad = (int) (10 * getResources().getDisplayMetrics().density);
        label.setPadding(0, pad, 0, pad / 2);
        return label;
    }

    private android.widget.LinearLayout swatchRow(int[] swatches, boolean background) {
        android.widget.LinearLayout row = new android.widget.LinearLayout(requireContext());
        row.setOrientation(android.widget.LinearLayout.HORIZONTAL);
        int size = (int) (34 * getResources().getDisplayMetrics().density);
        int gap = (int) (6 * getResources().getDisplayMetrics().density);
        for (int color : swatches) {
            android.view.View swatch = new android.view.View(requireContext());
            android.widget.LinearLayout.LayoutParams params = new android.widget.LinearLayout.LayoutParams(size, size);
            params.rightMargin = gap;
            params.bottomMargin = gap;
            swatch.setLayoutParams(params);
            android.graphics.drawable.GradientDrawable tile = new android.graphics.drawable.GradientDrawable();
            tile.setShape(android.graphics.drawable.GradientDrawable.RECTANGLE);
            tile.setCornerRadius(size / 3f);
            tile.setColor(color);
            tile.setStroke(2, color == git.artdeell.mojo.orbit.ui.BentoTheme.DEFAULT_BACKGROUND || color == 0xFF000000 ? 0xFF5A5C66 : 0xFF333333);
            swatch.setBackground(tile);
            swatch.setContentDescription(String.format("#%08X", color));
            swatch.setOnClickListener(v -> applySwatch(color, background));
            row.addView(swatch);
        }
        return row;
    }

    private void applySwatch(int color, boolean background) {
        if (background) git.artdeell.mojo.orbit.ui.BentoTheme.saveColors(color, git.artdeell.mojo.orbit.ui.BentoTheme.outlineColor());
        else git.artdeell.mojo.orbit.ui.BentoTheme.saveColors(git.artdeell.mojo.orbit.ui.BentoTheme.backgroundColor(), color);
        applyLauncherColours();
    }

    private void applyLauncherColours() {
        if (!isAdded() || getActivity() == null) return;
        android.view.View content = getActivity().findViewById(android.R.id.content);
        if (content != null) git.artdeell.mojo.orbit.ui.BentoTheme.apply(content);
    }


}
