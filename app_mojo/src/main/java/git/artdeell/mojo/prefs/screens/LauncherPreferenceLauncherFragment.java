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
        requirePreference("launcher_download_site").setOnPreferenceClickListener(preference -> {
            Tools.openURL(getLauncherActivity(), AppUpdateChecker.DOWNLOAD_SITE_URL);
            return true;
        });
    }
}
