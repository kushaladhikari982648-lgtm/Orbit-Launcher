package git.artdeell.mojo.fragments;

import static git.artdeell.mojo.Tools.openPath;
import static git.artdeell.mojo.Tools.shareLog;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.Toast;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.kdt.mcgui.ProgressLayout;
import com.kdt.mcgui.mcVersionSpinner;

import git.artdeell.mojo.CustomControlsActivity;
import git.artdeell.mojo.R;
import git.artdeell.mojo.LauncherActivity;
import git.artdeell.mojo.prefs.screens.SettingsWorkspaceFragment;
import git.artdeell.mojo.prefs.LauncherPreferences;
import git.artdeell.mojo.launcher.LauncherEditorFragment;

import git.artdeell.mojo.Tools;
import git.artdeell.mojo.contracts.OpenDocumentWithExtension;
import git.artdeell.mojo.extra.ExtraConstants;
import git.artdeell.mojo.extra.ExtraCore;
import git.artdeell.mojo.authenticator.accounts.Account;
import git.artdeell.mojo.authenticator.accounts.Accounts;
import git.artdeell.mojo.multirt.MultiRTConfigDialog;
import git.artdeell.mojo.instances.Instance;
import git.artdeell.mojo.instances.Instances;
import git.artdeell.mojo.utils.FileUtils;

import java.io.File;

public class MainMenuFragment extends Fragment {
    public static final String TAG = "MainMenuFragment";

    private mcVersionSpinner mVersionSpinner;

    private final ActivityResultLauncher<Object> mModInstallerLauncher =
            registerForActivityResult(new OpenDocumentWithExtension("jar"), (data)->{
                if(data != null) Tools.launchModInstaller(requireContext(), data);
            });

    private final ActivityResultLauncher<Object> mRuntimeInstallerLauncher =
            registerForActivityResult(new OpenDocumentWithExtension("xz"), (data)->{
                if(data != null) Tools.installRuntimeFromUri(requireContext(), data);
            });

    private MultiRTConfigDialog mRuntimeDialog;

    private final ActivityResultLauncher<String[]> mBackgroundPicker = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri == null) return;
                try {
                    requireContext().getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    LauncherPreferences.DEFAULT_PREF.edit().putString("launcher_video_background", uri.toString()).apply();
                    ((LauncherActivity) requireActivity()).applyLauncherBackground();
                } catch (SecurityException | IllegalArgumentException e) {
                    Toast.makeText(requireContext(), R.string.launcher_video_error, Toast.LENGTH_LONG).show();
                }
            });

    public MainMenuFragment(){
        super(R.layout.fragment_launcher);
    }

    private void applyPanelOpacity(View view) {
        Object tag = view.getTag();
        boolean tile = tag instanceof String && ("orbit_panel".equals(tag) || ((String) tag).startsWith("bento_"));
        if (tile && view.getBackground() != null) {
            int percent = Math.max(15, Math.min(100, LauncherPreferences.DEFAULT_PREF.getInt("launcher_panel_opacity", 65)));
            if (!LauncherPreferences.DEFAULT_PREF.getBoolean("launcher_transparency_enabled", true)) percent = 100;
            view.getBackground().mutate().setAlpha(Math.round(percent * 255f / 100f));
        }
        if (view instanceof android.view.ViewGroup) {
            android.view.ViewGroup group = (android.view.ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) applyPanelOpacity(group.getChildAt(i));
        }
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        applyPanelOpacity(view);
        Button mNewsButton = view.findViewById(R.id.news_button);
        Button mDiscordButton = view.findViewById(R.id.social_media_button);
        Button mCustomControlButton = view.findViewById(R.id.custom_control_button);
        Button mInstallJarButton = view.findViewById(R.id.install_jar_button);
        Button mShareLogsButton = view.findViewById(R.id.share_logs_button);
        Button mOpenDirectoryButton = view.findViewById(R.id.open_files_button);

        ImageButton mEditProfileButton = view.findViewById(R.id.edit_profile_button);
        Button mPlayButton = view.findViewById(R.id.play_button);
        mVersionSpinner = view.findViewById(R.id.mc_version_spinner);

        boolean landscapeDashboard = view.findViewById(R.id.versions_button) != null;
        if (landscapeDashboard) {
            // Circular glowing play button in the bottom dock (mockup 01).
            mPlayButton.setBackgroundTintList(null);
            mPlayButton.setBackgroundResource(R.drawable.orbit_play_fab);
            mPlayButton.setTextColor(android.graphics.Color.WHITE);
        } else {
            // MineButton sets its own background at construction; override in both layouts.
            mPlayButton.setBackgroundTintList(null);
            mPlayButton.setBackgroundResource(R.drawable.orbit_play_button);
            mPlayButton.setTextColor(android.graphics.Color.rgb(15, 18, 23));
        }

        Instance selected = Instances.loadSelectedInstance();
        TextView rendererSummary = view.findViewById(R.id.renderer_summary);
        if (rendererSummary != null) {
            rendererSummary.setText(selected == null ? LauncherPreferences.PREF_RENDERER : selected.getLaunchRenderer());
        }
        TextView memorySummary = view.findViewById(R.id.memory_summary);
        if (memorySummary != null) {
            memorySummary.setText("RAM " + LauncherPreferences.PREF_RAM_ALLOCATION + " MB");
        }
        TextView loaderSummary = view.findViewById(R.id.orbit_loader_summary);
        if (loaderSummary != null) {
            loaderSummary.setText(loaderName(selected));
        }

        if (landscapeDashboard) {
            view.findViewById(R.id.home_button).setOnClickListener(v -> {
                View toolsPanel = view.findViewById(R.id.tools_panel);
                if (toolsPanel != null) toolsPanel.setVisibility(View.GONE);
                Tools.backToMainMenu(requireActivity());
            });
            view.findViewById(R.id.versions_button).setOnClickListener(v -> openVersionProfiles());
            view.findViewById(R.id.mods_button).setOnClickListener(v ->
                    Tools.swapFragment(requireActivity(), ModsDownloadFragment.class, ModsDownloadFragment.TAG, null));
            view.findViewById(R.id.modpacks_button).setOnClickListener(v ->
                    Tools.swapFragment(requireActivity(), SearchModFragment.class, SearchModFragment.TAG, null));
            view.findViewById(R.id.settings_button).setOnClickListener(v ->
                    Tools.swapFragment(requireActivity(), SettingsWorkspaceFragment.class, LauncherActivity.SETTING_FRAGMENT_TAG, null));
            view.findViewById(R.id.tools_button).setOnClickListener(v -> toggleToolsPanel());
            View toolsClose = view.findViewById(R.id.tools_close_button);
            if (toolsClose != null) toolsClose.setOnClickListener(v -> toggleToolsPanel());
            View accountChip = view.findViewById(R.id.orbit_account_chip);
            if (accountChip != null) accountChip.setOnClickListener(v -> {
                View spinner = requireActivity().findViewById(R.id.account_spinner);
                if (spinner != null) spinner.performClick();
            });
            View settingsChip = view.findViewById(R.id.orbit_settings_chip);
            if (settingsChip != null) settingsChip.setOnClickListener(v ->
                    Tools.swapFragment(requireActivity(), SettingsWorkspaceFragment.class, LauncherActivity.SETTING_FRAGMENT_TAG, null));
            View searchChip = view.findViewById(R.id.orbit_search_chip);
            if (searchChip != null) searchChip.setOnClickListener(v -> openVersionProfiles());
            View runtimeManager = view.findViewById(R.id.runtime_manager_button);
            if (runtimeManager != null) runtimeManager.setOnClickListener(v -> openRuntimeManager());
            View javaInstaller = view.findViewById(R.id.java_installer_button);
            if (javaInstaller != null) javaInstaller.setOnClickListener(v -> openRuntimeManager());
            updateAccountChip(view);
        }

        view.findViewById(R.id.background_video_button).setOnClickListener(v ->
                new AlertDialog.Builder(requireContext()).setTitle(R.string.launcher_video_background)
                        .setItems(new String[]{getString(R.string.launcher_video_choose), getString(R.string.launcher_video_remove)}, (dialog, which) -> {
                            if (which == 0) mBackgroundPicker.launch(new String[]{"video/*", "image/*"});
                            else {
                                LauncherPreferences.DEFAULT_PREF.edit().remove("launcher_video_background").apply();
                                ((LauncherActivity) requireActivity()).applyLauncherBackground();
                            }
                        }).setNegativeButton(android.R.string.cancel, null).show());

        mNewsButton.setOnClickListener(v -> Tools.openURL(requireActivity(), Tools.URL_HOME));
        mDiscordButton.setOnClickListener(v -> Tools.openURL(requireActivity(), getString(R.string.social_media_invite)));
        mCustomControlButton.setOnClickListener(v -> startActivity(new Intent(requireContext(), CustomControlsActivity.class)));
        mInstallJarButton.setOnClickListener(v -> runInstallerWithConfirmation());
        mEditProfileButton.setOnClickListener(v -> mVersionSpinner.openProfileEditor(requireActivity()));

        mPlayButton.setOnClickListener(v -> ExtraCore.setValue(ExtraConstants.LAUNCH_GAME, true));

        mShareLogsButton.setOnClickListener((v) -> shareLog(requireContext()));

        mOpenDirectoryButton.setOnClickListener((v)-> openGameDirectory(v.getContext()));


        mNewsButton.setOnLongClickListener((v)->{
            Tools.swapFragment(requireActivity(), GamepadMapperFragment.class, GamepadMapperFragment.TAG, null);
            return true;
        });
    }

    /** Opens the profile list used by the dock search chip and the rail cube icon. */
    public void openVersionProfiles() {
        View root = getView();
        if (root != null) {
            View toolsPanel = root.findViewById(R.id.tools_panel);
            if (toolsPanel != null) toolsPanel.setVisibility(View.GONE);
        }
        if (mVersionSpinner != null) mVersionSpinner.performClick();
    }

    /** Shows or hides the tools grid overlay (mockup 06). */
    public void toggleToolsPanel() {
        View root = getView();
        if (root == null) return;
        View toolsPanel = root.findViewById(R.id.tools_panel);
        if (toolsPanel != null) {
            toolsPanel.setVisibility(toolsPanel.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE);
        }
    }

    private void openRuntimeManager() {
        if (mRuntimeDialog == null) {
            mRuntimeDialog = new MultiRTConfigDialog();
            mRuntimeDialog.prepare(requireContext(), mRuntimeInstallerLauncher);
        }
        mRuntimeDialog.show();
    }

    private void updateAccountChip(View view) {
        TextView name = view.findViewById(R.id.orbit_account_name);
        if (name != null) {
            Account current = Accounts.getCurrent();
            name.setText(current != null && current.username != null && !current.username.isEmpty()
                    ? current.username : getString(R.string.no_saved_accounts));
        }
        TextView version = view.findViewById(R.id.orbit_account_version);
        if (version != null) {
            Instance selected = Instances.loadSelectedInstance();
            version.setText(selected != null && selected.versionId != null ? selected.versionId : "");
        }
    }

    private static String loaderName(Instance instance) {
        if (instance == null || instance.versionId == null) return "Vanilla";
        String id = instance.versionId.toLowerCase(java.util.Locale.ROOT);
        if (id.contains("legacyfabric")) return "Legacy Fabric";
        if (id.contains("fabric")) return "Fabric";
        if (id.contains("neoforge")) return "NeoForge";
        if (id.contains("forge")) return "Forge";
        if (id.contains("quilt")) return "Quilt";
        if (id.contains("optifine")) return "OptiFine";
        if (id.contains("bta")) return "BTA";
        return "Vanilla";
    }

    /** Runs the same action as the corresponding built-in dashboard control. */
    public void performCustomAction(String action) {
        View root = getView();
        if (root == null || action == null) return;
        if ("play".equals(action)) {
            View button = root.findViewById(R.id.play_button);
            if (button != null) button.performClick();
        } else if ("versions".equals(action)) {
            if (mVersionSpinner != null) mVersionSpinner.performClick();
        } else if ("edit_profile".equals(action)) {
            View button = root.findViewById(R.id.edit_profile_button);
            if (button != null) button.performClick();
        } else if ("accounts".equals(action)) {
            View spinner = requireActivity().findViewById(R.id.account_spinner);
            if (spinner != null) spinner.performClick();
        } else if ("mods".equals(action)) {
            Tools.swapFragment(requireActivity(), ModsDownloadFragment.class, ModsDownloadFragment.TAG, null);
        } else if ("modpacks".equals(action)) {
            Tools.swapFragment(requireActivity(), SearchModFragment.class, SearchModFragment.TAG, null);
        } else if ("settings".equals(action)) {
            Tools.swapFragment(requireActivity(), SettingsWorkspaceFragment.class, LauncherActivity.SETTING_FRAGMENT_TAG, null);
        } else if ("launcher_editor".equals(action)) {
            Tools.swapFragment(requireActivity(), LauncherEditorFragment.class, LauncherEditorFragment.TAG, null);
        } else if ("home".equals(action)) {
            Tools.backToMainMenu(requireActivity());
        } else {
            int id = 0;
            if ("custom_controls".equals(action)) id = R.id.custom_control_button;
            else if ("install_jar".equals(action)) id = R.id.install_jar_button;
            else if ("open_files".equals(action)) id = R.id.open_files_button;
            else if ("share_logs".equals(action)) id = R.id.share_logs_button;
            else if ("wallpaper".equals(action)) id = R.id.background_video_button;
            else if ("news".equals(action)) id = R.id.news_button;
            else if ("discord".equals(action)) id = R.id.social_media_button;
            if (id != 0) {
                View button = root.findViewById(id);
                if (button != null) button.performClick();
            }
        }
    }

    private void openGameDirectory(Context context) {
        Instance instance = Instances.loadSelectedInstance();
        if(instance == null) {
            Toast.makeText(context, R.string.no_instance, Toast.LENGTH_LONG).show();
            return;
        }
        File gameDirectory = instance.getGameDirectory();
        if(FileUtils.ensureDirectorySilently(gameDirectory)) {
            openPath(context, gameDirectory, false);
        }else {
            Toast.makeText(context, R.string.gamedir_open_failed, Toast.LENGTH_LONG).show();
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        View view = getView();
        if (view != null) { applyPanelOpacity(view); updateAccountChip(view); }
        ExtraCore.setValue(ExtraConstants.REFRESH_ACCOUNT_SPINNER, true);
        if (getActivity() instanceof LauncherActivity) {
            ((LauncherActivity) getActivity()).refreshCustomLauncherButtons();
        }
    }

    private void runInstallerWithConfirmation() {
        if(!ProgressLayout.ensureNoOngoingTasks(requireContext())) return;
        mModInstallerLauncher.launch(null);
    }
}
