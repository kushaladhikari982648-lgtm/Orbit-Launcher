package git.artdeell.mojo.prefs.screens;


import android.Manifest;
import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Rect;
import android.os.Bundle;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.PreferenceScreen;
import androidx.preference.PreferenceGroup;
import androidx.recyclerview.widget.RecyclerView;
import git.artdeell.mojo.prefs.BackButtonPreference;

import git.artdeell.mojo.LauncherActivity;
import git.artdeell.mojo.R;
import git.artdeell.mojo.prefs.LauncherPreferences;

/**
 * Preference for the main screen, any sub-screen should inherit this class for consistent behavior,
 * overriding only onCreatePreferences
 */
public class LauncherPreferenceFragment extends PreferenceFragmentCompat implements SharedPreferences.OnSharedPreferenceChangeListener {
    protected Runnable mVisibilityUpdater = () -> {};
    private boolean mSkinSlim;
    private final androidx.activity.result.ActivityResultLauncher<Object> mSkinFile =
            registerForActivityResult(new git.artdeell.mojo.contracts.OpenDocumentWithExtension("png"), uri -> {
                if (uri == null || getContext() == null) return;
                android.content.Context context = requireContext().getApplicationContext();
                loadSkin(() -> git.artdeell.mojo.skin.SkinService.fromFile(context, uri, mSkinSlim));
            });
    private interface SkinLoader { git.artdeell.mojo.skin.SkinService.Skin load() throws java.io.IOException; }


    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        boolean workspace = getParentFragment() instanceof SettingsWorkspaceFragment;
        view.setBackgroundColor(workspace ? Color.TRANSPARENT : getResources().getColor(R.color.background_app));
        super.onViewCreated(view, savedInstanceState);
        if (workspace) {
            setDivider(null);
            int padding = (int) (8 * getResources().getDisplayMetrics().density + 0.5f);
            getListView().setPadding(padding, padding, padding, padding);
            getListView().setClipToPadding(false);
            getListView().addItemDecoration(new RecyclerView.ItemDecoration() {
                @Override public void getItemOffsets(@NonNull Rect outRect, @NonNull View item,
                                                      @NonNull RecyclerView parent, @NonNull RecyclerView.State state) {
                    outRect.bottom = padding / 2;
                }
            });
        }
    }

    @NonNull
    @Override
    protected RecyclerView.Adapter<?> onCreateAdapter(@NonNull PreferenceScreen preferenceScreen) {
        if (!(getParentFragment() instanceof SettingsWorkspaceFragment)) return super.onCreateAdapter(preferenceScreen);
        for (int i = 0; i < preferenceScreen.getPreferenceCount(); i++) {
            Preference preference = preferenceScreen.getPreference(i);
            if (preference instanceof BackButtonPreference) preference.setVisible(false);
            if (preference instanceof PreferenceGroup && containsOnlyNavigation((PreferenceGroup) preference)) preference.setVisible(false);
        }
        return new OrbitPreferenceAdapter(preferenceScreen);
    }

    private boolean containsOnlyNavigation(PreferenceGroup group) {
        if (group.getPreferenceCount() == 0) return false;
        for (int i = 0; i < group.getPreferenceCount(); i++) {
            if (group.getPreference(i).getFragment() == null) return false;
        }
        return true;
    }

    @Override
    public void onCreatePreferences(Bundle b, String str) {
        mVisibilityUpdater = this::updateVisibility;
        if (b != null) mSkinSlim = b.getBoolean("skin_slim", false);
        addPreferencesFromResource(R.xml.pref_main);
        setupNotificationRequestPreference();
        requirePreference("account_skin").setOnPreferenceClickListener(preference -> {
            showSkinChoices();
            return true;
        });
        requirePreference("launcher_colour").setOnPreferenceClickListener(preference -> {
            showLauncherColourDialog();
            return true;
        });
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        outState.putBoolean("skin_slim", mSkinSlim);
        super.onSaveInstanceState(outState);
    }

    private void showSkinChoices() {
        git.artdeell.mojo.authenticator.accounts.Account account = git.artdeell.mojo.authenticator.accounts.Accounts.getCurrent();
        if (account == null) {
            new androidx.appcompat.app.AlertDialog.Builder(requireContext()).setMessage(R.string.skin_signin_required)
                    .setPositiveButton(android.R.string.ok, null).show();
            return;
        }
        // Search and file import first, then the saved skin library; Ely.by
        // accounts keep the web pointer, and local accounts with an offline
        // skin get a removal entry at the end.
        boolean canRemoveOffline = account.isLocal() && account.hasOfflineSkin();
        java.util.List<String> options = new java.util.ArrayList<>();
        options.add(getString(R.string.skin_search));
        options.add(getString(R.string.skin_file));
        options.add(getString(R.string.skin_library));
        if (account.authType == git.artdeell.mojo.authenticator.AuthType.ELY_BY) options.add(getString(R.string.skin_ely_site));
        if (canRemoveOffline) options.add(getString(R.string.skin_local_remove));
        new androidx.appcompat.app.AlertDialog.Builder(requireContext()).setTitle(R.string.skin_choices)
                .setItems(options.toArray(new String[0]), (dialog, item) -> {
                    if (canRemoveOffline && item == options.size() - 1) {
                        git.artdeell.mojo.MojoApplication.sExecutorService.execute(() -> {
                            try {
                                account.clearOfflineSkin();
                                git.artdeell.mojo.Tools.runOnUiThread(() -> {
                                    if (isAdded()) android.widget.Toast.makeText(requireContext(), R.string.skin_local_removed, android.widget.Toast.LENGTH_LONG).show();
                                });
                            } catch (Exception e) { skinError(e); }
                        });
                    } else if (account.authType == git.artdeell.mojo.authenticator.AuthType.ELY_BY && item == 3) {
                        new androidx.appcompat.app.AlertDialog.Builder(requireContext()).setMessage(R.string.skin_ely_info)
                                .setNegativeButton(android.R.string.cancel, null)
                                .setPositiveButton(android.R.string.ok, (d, w) -> git.artdeell.mojo.Tools.openURL(requireActivity(), "https://ely.by/skins/add"))
                                .show();
                    } else if (item == 0) {
                        android.widget.EditText input = new android.widget.EditText(requireContext());
                        input.setSingleLine(true);
                        input.setHint(R.string.skin_player_name);
                        new androidx.appcompat.app.AlertDialog.Builder(requireContext()).setTitle(R.string.skin_search).setView(input)
                                .setNegativeButton(android.R.string.cancel, null)
                                .setPositiveButton(android.R.string.ok, (d, w) -> {
                                    String name = input.getText().toString().trim();
                                    loadSkin(() -> git.artdeell.mojo.skin.SkinService.fromPlayer(name));
                                }).show();
                    } else if (item == 1) {
                        new androidx.appcompat.app.AlertDialog.Builder(requireContext()).setTitle(R.string.skin_model)
                                .setItems(new String[]{getString(R.string.skin_classic), getString(R.string.skin_slim)}, (d, selected) -> {
                                    mSkinSlim = selected == 1;
                                    mSkinFile.launch(null);
                                }).setNegativeButton(android.R.string.cancel, null).show();
                    } else {
                        showSkinLibrary();
                    }
                }).setNegativeButton(android.R.string.cancel, null).show();
    }

    /** Saved skin library: preview an entry, apply it, or delete saved skins. */
    private void showSkinLibrary() {
        java.util.List<git.artdeell.mojo.skin.SkinLibrary.Entry> entries = git.artdeell.mojo.skin.SkinLibrary.list();
        if (entries.isEmpty()) {
            new androidx.appcompat.app.AlertDialog.Builder(requireContext()).setTitle(R.string.skin_library)
                    .setMessage(R.string.skin_library_empty).setPositiveButton(android.R.string.ok, null).show();
            return;
        }
        String[] names = new String[entries.size()];
        for (int i = 0; i < entries.size(); i++) {
            git.artdeell.mojo.skin.SkinLibrary.Entry entry = entries.get(i);
            names[i] = entry.name + (entry.slim ? " · " + getString(R.string.skin_slim) : "");
        }
        new androidx.appcompat.app.AlertDialog.Builder(requireContext()).setTitle(R.string.skin_library)
                .setItems(names, (dialog, which) -> showLibrarySkin(entries.get(which)))
                .setNeutralButton(R.string.skin_library_delete, (d, w) -> deleteLibrarySkin(entries))
                .setNegativeButton(android.R.string.cancel, null).show();
    }

    private void showLibrarySkin(git.artdeell.mojo.skin.SkinLibrary.Entry entry) {
        loadSkin(() -> new git.artdeell.mojo.skin.SkinService.Skin(entry.load(), entry.slim));
    }

    private void deleteLibrarySkin(java.util.List<git.artdeell.mojo.skin.SkinLibrary.Entry> entries) {
        String[] names = new String[entries.size()];
        for (int i = 0; i < entries.size(); i++) names[i] = entries.get(i).name;
        new androidx.appcompat.app.AlertDialog.Builder(requireContext()).setTitle(R.string.skin_library_delete)
                .setItems(names, (dialog, which) -> git.artdeell.mojo.MojoApplication.sExecutorService.execute(() -> {
                    try {
                        git.artdeell.mojo.skin.SkinLibrary.delete(entries.get(which));
                        git.artdeell.mojo.Tools.runOnUiThread(() -> { if (isAdded()) android.widget.Toast.makeText(requireContext(), R.string.skin_library_deleted, android.widget.Toast.LENGTH_SHORT).show(); });
                    } catch (Exception e) { skinError(e); }
                })).setNegativeButton(android.R.string.cancel, null).show();
    }

    private void loadSkin(SkinLoader loader) {
        git.artdeell.mojo.authenticator.accounts.Account account = git.artdeell.mojo.authenticator.accounts.Accounts.getCurrent();
        if (account == null) {
            if (isAdded()) android.widget.Toast.makeText(requireContext(), R.string.skin_signin_required, android.widget.Toast.LENGTH_LONG).show();
            return;
        }
        android.widget.Toast.makeText(requireContext(), R.string.skin_working, android.widget.Toast.LENGTH_SHORT).show();
        git.artdeell.mojo.MojoApplication.sExecutorService.execute(() -> {
            try {
                git.artdeell.mojo.skin.SkinService.Skin skin = loader.load();
                git.artdeell.mojo.Tools.runOnUiThread(() -> { if (isAdded()) confirmSkin(account, skin); });
            } catch (Exception e) { skinError(e); }
        });
    }

    private void confirmSkin(git.artdeell.mojo.authenticator.accounts.Account account, git.artdeell.mojo.skin.SkinService.Skin skin) {
        git.artdeell.mojo.skin.SkinPreviewView preview = new git.artdeell.mojo.skin.SkinPreviewView(requireContext());
        try { preview.setSkin(skin.png, skin.slim); }
        catch (java.io.IOException e) { skinError(e); return; }
        int density = (int) (140 * getResources().getDisplayMetrics().density);
        preview.setMinimumWidth(density);
        preview.setMinimumHeight(density + (int) (20 * getResources().getDisplayMetrics().density));
        boolean microsoft = account.authType == git.artdeell.mojo.authenticator.AuthType.MICROSOFT && !account.isLocal();
        String message = microsoft ? getString(R.string.skin_confirm, account.username)
                : getString(R.string.skin_local_confirm, account.username);
        new androidx.appcompat.app.AlertDialog.Builder(requireContext()).setTitle(R.string.skin_title)
                .setMessage(message).setView(preview)
                .setNeutralButton(R.string.skin_library_save, (d, w) -> saveSkinToLibrary(skin))
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(microsoft ? R.string.skin_apply : R.string.skin_local_apply, (d, w) -> {
                    git.artdeell.mojo.authenticator.accounts.Account current = git.artdeell.mojo.authenticator.accounts.Accounts.getCurrent();
                    if (current == null || current.authType != account.authType || !java.util.Objects.equals(account.profileId, current.profileId)
                            || !java.util.Objects.equals(account.username, current.username)) {
                        android.widget.Toast.makeText(requireContext(), R.string.skin_account_changed, android.widget.Toast.LENGTH_LONG).show();
                        return;
                    }
                    android.widget.Toast.makeText(requireContext(), R.string.skin_uploading, android.widget.Toast.LENGTH_SHORT).show();
                    git.artdeell.mojo.MojoApplication.sExecutorService.execute(() -> {
                        try {
                            if (microsoft) git.artdeell.mojo.skin.SkinService.upload(current.accessToken, skin);
                            else current.saveOfflineSkin(skin.png, skin.slim);
                            git.artdeell.mojo.Tools.runOnUiThread(() -> {
                                if (isAdded()) android.widget.Toast.makeText(requireContext(), microsoft ? R.string.skin_success : R.string.skin_local_success, android.widget.Toast.LENGTH_LONG).show();
                            });
                        } catch (Exception e) { skinError(e); }
                    });
                }).show();
    }

    private void saveSkinToLibrary(git.artdeell.mojo.skin.SkinService.Skin skin) {
        android.widget.EditText input = new android.widget.EditText(requireContext());
        input.setSingleLine(true);
        input.setHint(R.string.skin_library_name_hint);
        new androidx.appcompat.app.AlertDialog.Builder(requireContext()).setTitle(R.string.skin_library_save).setView(input)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(android.R.string.ok, (d, w) -> {
                    String name = input.getText().toString().trim();
                    git.artdeell.mojo.MojoApplication.sExecutorService.execute(() -> {
                        try {
                            git.artdeell.mojo.skin.SkinLibrary.save(name, skin);
                            git.artdeell.mojo.Tools.runOnUiThread(() -> {
                                if (isAdded()) android.widget.Toast.makeText(requireContext(), R.string.skin_library_saved, android.widget.Toast.LENGTH_SHORT).show();
                            });
                        } catch (Exception e) { skinError(e); }
                    });
                }).show();
    }

    private void skinError(Exception error) {
        String message = error instanceof java.io.IOException ? error.getMessage() : "Could not process the skin.";
        git.artdeell.mojo.Tools.runOnUiThread(() -> {
            if (isAdded()) new androidx.appcompat.app.AlertDialog.Builder(requireContext()).setTitle(R.string.skin_title)
                    .setMessage(message).setPositiveButton(android.R.string.ok, null).show();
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

    private void updateVisibility(){
        requirePreference("notification_permission_request").setVisible(!getLauncherActivity().checkForPermission(33, Manifest.permission.POST_NOTIFICATIONS));
    }

    private void setupNotificationRequestPreference() {
        Preference mRequestNotificationPermissionPreference = requirePreference("notification_permission_request");
        Activity activity = getActivity();
        if(activity instanceof LauncherActivity) {
            mRequestNotificationPermissionPreference.setOnPreferenceClickListener(preference -> {
                ((LauncherActivity) activity).askForPermission(33, Manifest.permission.POST_NOTIFICATIONS);
                return true;
            });
        }else{
            mRequestNotificationPermissionPreference.setVisible(false);
        }
        updateVisibility();
    }

    @Override
    public void onResume() {
        super.onResume();
        SharedPreferences sharedPreferences = getPreferenceManager().getSharedPreferences();
        if(sharedPreferences != null) sharedPreferences.registerOnSharedPreferenceChangeListener(this);
        mVisibilityUpdater.run();
    }

    @Override
    public void onPause() {
        SharedPreferences sharedPreferences = getPreferenceManager().getSharedPreferences();
        if(sharedPreferences != null) sharedPreferences.unregisterOnSharedPreferenceChangeListener(this);
        super.onPause();
    }

    @Override
    public void onSharedPreferenceChanged(SharedPreferences p, String s) {
        LauncherPreferences.loadPreferences(getContext());
    }

    protected Preference requirePreference(CharSequence key) {
        Preference preference = findPreference(key);
        if(preference != null) return preference;
        throw new IllegalStateException("Preference "+key+" is null");
    }
    @SuppressWarnings("unchecked")
    protected <T extends Preference> T requirePreference(CharSequence key, Class<T> preferenceClass) {
        Preference preference = requirePreference(key);
        if(preferenceClass.isInstance(preference)) return (T)preference;
        throw new IllegalStateException("Preference "+key+" is not an instance of "+preferenceClass.getSimpleName());
    }
    protected LauncherActivity getLauncherActivity(){
        return ((LauncherActivity) getActivity());
    }
}
