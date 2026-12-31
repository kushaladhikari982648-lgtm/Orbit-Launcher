package git.artdeell.mojo.prefs.screens;

import android.app.Activity;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;

import androidx.activity.result.ActivityResultLauncher;
import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.SwitchPreferenceCompat;

import git.artdeell.mojo.BuildConfig;
import git.artdeell.mojo.R;

import git.artdeell.mojo.contracts.OpenDocumentWithExtension;
import git.artdeell.mojo.game.renderer.RendererCache;
import git.artdeell.mojo.game.renderer.extra.GLESProvider;
import git.artdeell.mojo.prefs.CustomSeekBarPreference;
import git.artdeell.mojo.prefs.LauncherPreferences;
import git.artdeell.mojo.utils.GpuUtils;
import git.artdeell.mojo.vulkan.DriverInstaller;
import git.artdeell.mojo.vulkan.DriverManager;
import git.artdeell.mojo.vulkan.driver.BuiltinDriver;
import git.artdeell.mojo.vulkan.driver.Driver;
import git.artdeell.mojo.vulkan.ui.DriverConfigDialog;

/**
 * Fragment for any settings video related
 */
public class LauncherPreferenceVideoFragment extends LauncherPreferenceFragment {
    private Boolean hasAngle = null;

    private DriverConfigDialog mDialogScreen;
    private final ActivityResultLauncher<Object> mInstallDriver =
            registerForActivityResult(new OpenDocumentWithExtension("zip"), data -> {
                if(data != null) DriverInstaller.installDriverFromUri(getContext(), data, this::openDriverDialog);
            });
    // Local plugin imports go through the system package installer; after the
    // user confirms, plugin discovery picks the APK up on the next refresh.
    private final ActivityResultLauncher<Object> mInstallPluginApk =
            registerForActivityResult(new OpenDocumentWithExtension("apk"), data -> {
                if (data == null || getContext() == null) return;
                android.content.Intent install = new android.content.Intent(android.content.Intent.ACTION_INSTALL_PACKAGE);
                install.setData(data);
                install.addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);
                try { startActivity(install); }
                catch (android.content.ActivityNotFoundException e) {
                    android.widget.Toast.makeText(getContext(), R.string.plugin_install_failed, android.widget.Toast.LENGTH_LONG).show();
                }
            });
    @Override
    public void onCreatePreferences(Bundle b, String str) {
        addPreferencesFromResource(R.xml.pref_video);
        int resolution = (int) (LauncherPreferences.PREF_SCALE_FACTOR * 100);

        CustomSeekBarPreference resolutionSeekbar = requirePreference("resolutionRatio",
                CustomSeekBarPreference.class);
        resolutionSeekbar.setSuffix(" %");

        // #724 bug fix
        if (resolution < 25) {
            resolutionSeekbar.setValue(100);
        } else {
            resolutionSeekbar.setValue(resolution);
        }

        requirePreference("high_refresh_rate", SwitchPreferenceCompat.class).setVisible(Build.VERSION.SDK_INT >= Build.VERSION_CODES.M);

        // Sustained performance is only available since Nougat
        SwitchPreferenceCompat sustainedPerfSwitch = requirePreference("sustainedPerformance",
                SwitchPreferenceCompat.class);
        sustainedPerfSwitch.setVisible(Build.VERSION.SDK_INT >= Build.VERSION_CODES.N);
        sustainedPerfSwitch.setChecked(LauncherPreferences.PREF_SUSTAINED_PERFORMANCE);

        requirePreference("alternate_surface", SwitchPreferenceCompat.class).setChecked(LauncherPreferences.PREF_USE_ALTERNATE_SURFACE);
        // Show ANGLE switch only if AnglePlugin is available
        if(hasAngle == null) {
            GLESProvider provider = GLESProvider.getGlesProvider(getContext(), true);
            hasAngle = provider instanceof GLESProvider.SystemAngleProvider;
        }

        SwitchPreferenceCompat angleSwitch = requirePreference("use_angle", SwitchPreferenceCompat.class);
        angleSwitch.setVisible(hasAngle);
        angleSwitch.setChecked(LauncherPreferences.PREF_USE_ANGLE);

        ListPreference rendererListPreference = requirePreference("renderer",
                ListPreference.class);
        RendererCache list = RendererCache.getCompatibleRenderers(getContext());
        rendererListPreference.setEntries(list.rendererDisplayNames);
        rendererListPreference.setEntryValues(list.rendererIds.toArray(new String[0]));
        rendererListPreference.setOnPreferenceChangeListener((preference, value) -> {
            // A profile-specific selection takes priority at launch. When the user
            // explicitly selects a bundled renderer or renderer plugin here, apply it to this profile
            // too so a previously auto-saved LTW override cannot silently win.
            String id = (String) value;
            if (id.equals("orbit_mobileglues") || id.equals("orbit_rustgl") || id.startsWith(git.artdeell.mojo.game.renderer.plugins.FclRendererPlugin.PREFIX)) {
                git.artdeell.mojo.instances.Instance instance = git.artdeell.mojo.instances.Instances.loadSelectedInstance();
                if (instance != null) {
                    instance.renderer = id;
                    try { instance.write(); }
                    catch (java.io.IOException e) {
                        git.artdeell.mojo.Tools.showErrorRemote(e);
                        return false;
                    }
                }
            }
            return true;
        });


        Preference drivers = requirePreference("manageDrivers");
        drivers.setOnPreferenceClickListener(pref -> {
            openDriverDialog();
            return true;
        });
        requirePreference("configure_plugins").setOnPreferenceClickListener(pref -> {
            showPluginConfigDialog();
            return true;
        });
        requirePreference("install_plugin_apk").setOnPreferenceClickListener(pref -> {
            mInstallPluginApk.launch(null);
            return true;
        });
        SwitchPreferenceCompat customVk = requirePreference("zinkPreferSystemDriver", SwitchPreferenceCompat.class);
        boolean gplay = BuildConfig.BUILD_TYPE.equals("gplay");
        boolean isAdreno = GpuUtils.getGlInfo().isAdreno();
        boolean hasSupport = DriverManager.isSupportedByDevice();
        customVk.setVisible(hasSupport && (!gplay || isAdreno));
        customVk.setChecked(LauncherPreferences.PREF_ZINK_PREFER_SYSTEM_DRIVER);

        computeVisibility();
    }

    @Override
    public void onResume() {
        super.onResume();
        Activity activity = getActivity();
        if(activity != null) {
            // Refresh after returning from installing or removing a renderer APK.
            RendererCache list = RendererCache.getCompatibleRenderers(activity);
            ListPreference renderer = requirePreference("renderer", ListPreference.class);
            renderer.setEntries(list.rendererDisplayNames);
            renderer.setEntryValues(list.rendererIds.toArray(new String[0]));
            requirePreference("ignoreNotch").setVisible(LauncherPreferences.hasNotch(activity));
        }
    }

    @Override
    public void onSharedPreferenceChanged(SharedPreferences p, String s) {
        super.onSharedPreferenceChanged(p, s);
        computeVisibility();
    }

    private void computeVisibility(){
        updateDriversPref();
    }

    private void openDriverDialog(){
        if(mDialogScreen == null) {
            mDialogScreen = new DriverConfigDialog();
            mDialogScreen.prepare(getContext(), mInstallDriver);
            mDialogScreen.onDismiss(this::updateDriversPref);
        }
        mDialogScreen.show();
    }
    private void updateDriversPref(){

        Preference preference = requirePreference("manageDrivers");
        boolean hasSupport = DriverManager.isSupportedByDevice();
        boolean gplay = BuildConfig.BUILD_TYPE.equals("gplay");
        if(LauncherPreferences.PREF_ZINK_PREFER_SYSTEM_DRIVER || gplay || !hasSupport){
            preference.setVisible(false);
            return;
        }
        Driver driver = DriverManager.getPreferredDriver();
        if(driver instanceof BuiltinDriver)
            preference.setSummary(BuiltinDriver.deviceHasDriver() ? R.string.driver_default_name : R.string.driver_config_pref_subtitle);
        else
            preference.setSummary(driver.getName());
        preference.setVisible(true);
    }

    /** Lists installed FCL/Zalith renderer plugins and opens the config sheet for the picked one. */
    private void showPluginConfigDialog() {
        java.util.List<git.artdeell.mojo.game.renderer.plugins.FclRendererPlugin> plugins =
                git.artdeell.mojo.game.renderer.plugins.FclRendererPlugin.discover(requireContext());
        if (plugins.isEmpty()) {
            new androidx.appcompat.app.AlertDialog.Builder(requireContext()).setTitle(R.string.plugin_config_title)
                    .setMessage(R.string.plugin_config_empty).setPositiveButton(android.R.string.ok, null).show();
            return;
        }
        String[] names = new String[plugins.size()];
        for (int i = 0; i < plugins.size(); i++) names[i] = plugins.get(i).label();
        new androidx.appcompat.app.AlertDialog.Builder(requireContext()).setTitle(R.string.plugin_config_title)
                .setItems(names, (dialog, which) -> showPluginSheet(plugins.get(which)))
                .setNegativeButton(android.R.string.cancel, null).show();
    }

    /** Renders the descriptor's Toggleable/Selectable/Customizable env entries. */
    private void showPluginSheet(git.artdeell.mojo.game.renderer.plugins.FclRendererPlugin plugin) {
        java.util.List<git.artdeell.mojo.game.renderer.plugins.FclRendererPlugin.ConfigEntry> entries = plugin.configEntries();
        if (entries.isEmpty()) {
            new androidx.appcompat.app.AlertDialog.Builder(requireContext()).setTitle(plugin.label())
                    .setMessage(R.string.plugin_config_none).setPositiveButton(android.R.string.ok, null).show();
            return;
        }
        android.widget.LinearLayout layout = new android.widget.LinearLayout(requireContext());
        layout.setOrientation(android.widget.LinearLayout.VERTICAL);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        layout.setPadding(pad, pad, pad, 0);
        java.util.List<android.widget.CompoundButton> toggles = new java.util.ArrayList<>();
        java.util.List<android.widget.Spinner> spinners = new java.util.ArrayList<>();
        java.util.List<android.widget.EditText> inputs = new java.util.ArrayList<>();
        for (git.artdeell.mojo.game.renderer.plugins.FclRendererPlugin.ConfigEntry entry : entries) {
            android.widget.TextView label = new android.widget.TextView(requireContext());
            label.setText(entry.label());
            label.setPadding(0, pad / 2, 0, pad / 4);
            layout.addView(label);
            if ("ToggleableEnv".equals(entry.kind) || "SelectableEnv".equals(entry.kind) && entry.showToggle) {
                androidx.appcompat.widget.SwitchCompat toggle = new androidx.appcompat.widget.SwitchCompat(requireContext());
                toggle.setText(entry.key);
                toggle.setChecked(entry.value != null || entry.defaultOn);
                toggle.setTag(entry.key);
                toggles.add(toggle);
                layout.addView(toggle);
            }
            if ("SelectableEnv".equals(entry.kind) && entry.options != null) {
                android.widget.Spinner spinner = new android.widget.Spinner(requireContext());
                spinner.setAdapter(new android.widget.ArrayAdapter<>(requireContext(),
                        android.R.layout.simple_spinner_dropdown_item,
                        entry.options.toArray(new String[0])));
                if (entry.value != null) {
                    int index = entry.options.indexOf(entry.value);
                    if (index >= 0) spinner.setSelection(index);
                }
                spinner.setTag(entry.key);
                spinners.add(spinner);
                layout.addView(spinner);
            }
            if ("CustomizableEnv".equals(entry.kind)) {
                android.widget.EditText input = new android.widget.EditText(requireContext());
                input.setSingleLine(true);
                input.setText(entry.value != null ? entry.value : "");
                input.setHint(entry.key);
                input.setTag(entry.key);
                inputs.add(input);
                layout.addView(input);
            }
        }
        new androidx.appcompat.app.AlertDialog.Builder(requireContext()).setTitle(plugin.label())
                .setView(layout)
                .setNeutralButton(R.string.plugin_config_reset, (d, w) -> {
                    git.artdeell.mojo.game.renderer.plugins.RendererPluginConfig.clearAll(requireContext(), plugin.packageName());
                })
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(android.R.string.ok, (d, w) -> {
                    for (android.widget.CompoundButton toggle : toggles) {
                        git.artdeell.mojo.game.renderer.plugins.RendererPluginConfig.setOverride(requireContext(),
                                plugin.packageName(), (String) toggle.getTag(), "ToggleableEnv",
                                toggle.isChecked() ? "true" : "false", null);
                    }
                    for (android.widget.Spinner spinner : spinners) {
                        String selected = (String) spinner.getSelectedItem();
                        git.artdeell.mojo.game.renderer.plugins.RendererPluginConfig.setOverride(requireContext(),
                                plugin.packageName(), (String) spinner.getTag(), "SelectableEnv", selected, null);
                    }
                    for (android.widget.EditText input : inputs) {
                        git.artdeell.mojo.game.renderer.plugins.RendererPluginConfig.setOverride(requireContext(),
                                plugin.packageName(), (String) input.getTag(), "CustomizableEnv",
                                input.getText().toString().trim(), null);
                    }
                }).show();
    }
}
