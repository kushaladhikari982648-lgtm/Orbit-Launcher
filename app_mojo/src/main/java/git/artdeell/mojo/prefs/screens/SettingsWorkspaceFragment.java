package git.artdeell.mojo.prefs.screens;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;

import git.artdeell.mojo.R;
import git.artdeell.mojo.prefs.LauncherPreferences;

/** Tabbed host for the launcher's existing preference screens. */
public class SettingsWorkspaceFragment extends Fragment implements PreferenceFragmentCompat.OnPreferenceStartFragmentCallback,
        SharedPreferences.OnSharedPreferenceChangeListener {
    private static final String SELECTED = "selected_settings_tab";
    @SuppressWarnings("unchecked")
    private static final Class<? extends Fragment>[] SCREENS = new Class[]{
            LauncherPreferenceFragment.class, LauncherPreferenceLauncherFragment.class,
            LauncherPreferenceVideoFragment.class, LauncherPreferenceControlFragment.class,
            LauncherPreferenceJavaFragment.class, LauncherPreferenceMiscellaneousFragment.class,
            LauncherPreferenceExperimentalFragment.class
    };
    private static final int[] BUTTONS = {
            R.id.settings_general, R.id.settings_launcher, R.id.settings_video, R.id.settings_control,
            R.id.settings_java, R.id.settings_misc, R.id.settings_experimental
    };
    private int selected;

    public SettingsWorkspaceFragment() { super(R.layout.fragment_settings_workspace); }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        applyPanelOpacity(view);
        if (savedInstanceState != null) selected = savedInstanceState.getInt(SELECTED, 0);
        if (selected < 0 || selected >= SCREENS.length) selected = 0;
        for (int i = 0; i < BUTTONS.length; i++) {
            final int tab = i;
            view.findViewById(BUTTONS[i]).setOnClickListener(v -> selectTab(tab));
        }
        if (getChildFragmentManager().findFragmentById(R.id.settings_content) == null) selectTab(selected);
        else updateSelection();
    }

    private void applyPanelOpacity(View view) {
        Object tag = view.getTag();
        if (tag instanceof String && ("orbit_panel".equals(tag) || ((String) tag).startsWith("bento_")) && view.getBackground() != null) {
            int percent = Math.max(15, Math.min(100, LauncherPreferences.DEFAULT_PREF.getInt("launcher_panel_opacity", 80)));
            if (!LauncherPreferences.DEFAULT_PREF.getBoolean("launcher_transparency_enabled", true)) percent = 100;
            view.getBackground().mutate().setAlpha(Math.round(percent * 255f / 100f));
        }
        if (view instanceof android.view.ViewGroup) {
            android.view.ViewGroup group = (android.view.ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) applyPanelOpacity(group.getChildAt(i));
        }
    }

    private void updateSelection() {
        View view = getView();
        if (view == null) return;
        ((TextView) view.findViewById(R.id.settings_tab_title)).setText(((TextView) view.findViewById(BUTTONS[selected])).getText());
        for (int i = 0; i < BUTTONS.length; i++) {
            view.findViewById(BUTTONS[i]).setSelected(i == selected);
            view.findViewById(BUTTONS[i]).setAlpha(i == selected ? 1f : 0.65f);
        }
    }

    private void selectTab(int index) {
        if (getChildFragmentManager().isStateSaved()) return;
        selected = index;
        updateSelection();
        getChildFragmentManager().beginTransaction().setReorderingAllowed(true)
                .replace(R.id.settings_content, SCREENS[index], null).commit();
    }

    @Override
    public boolean onPreferenceStartFragment(@NonNull PreferenceFragmentCompat caller, @NonNull Preference preference) {
        String className = preference.getFragment();
        for (int i = 0; i < SCREENS.length; i++) {
            if (SCREENS[i].getName().equals(className)) { selectTab(i); return true; }
        }
        return false;
    }

    @Override
    public void onResume() {
        super.onResume();
        if (LauncherPreferences.DEFAULT_PREF != null) {
            LauncherPreferences.DEFAULT_PREF.registerOnSharedPreferenceChangeListener(this);
        }
        View view = getView();
        if (view != null) applyPanelOpacity(view);
    }

    @Override
    public void onPause() {
        if (LauncherPreferences.DEFAULT_PREF != null) {
            LauncherPreferences.DEFAULT_PREF.unregisterOnSharedPreferenceChangeListener(this);
        }
        super.onPause();
    }

    @Override
    public void onSharedPreferenceChanged(SharedPreferences preferences, String key) {
        if (!"launcher_panel_opacity".equals(key) && !"launcher_transparency_enabled".equals(key)) return;
        View view = getView();
        if (view != null) applyPanelOpacity(view);
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(SELECTED, selected);
    }
}
