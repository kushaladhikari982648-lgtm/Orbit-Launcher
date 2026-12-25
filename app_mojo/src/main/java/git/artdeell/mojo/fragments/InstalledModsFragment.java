package git.artdeell.mojo.fragments;

import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Spinner;
import android.widget.AdapterView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import git.artdeell.mojo.R;
import git.artdeell.mojo.Tools;
import git.artdeell.mojo.instances.Instance;
import git.artdeell.mojo.instances.Instances;

/** Manages downloaded files in the selected instance's game directory. */
public class InstalledModsFragment extends Fragment {
    public static final String TAG = "InstalledModsFragment";
    private File currentDirectory;
    private int contentType;
    private static final String[] FOLDERS = {"mods", "resourcepacks", "shaderpacks"};

    public InstalledModsFragment() { super(R.layout.fragment_installed_mods); }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        Spinner types = view.findViewById(R.id.installed_content_type);
        ArrayAdapter<CharSequence> adapter = ArrayAdapter.createFromResource(requireContext(), R.array.download_types, android.R.layout.simple_spinner_item);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        types.setAdapter(adapter);
        types.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View item, int position, long id) {
                contentType = position;
                refresh(view);
            }
            @Override public void onNothingSelected(AdapterView<?> parent) { }
        });
        view.findViewById(R.id.installed_mods_refresh).setOnClickListener(v -> refresh(view));
        view.findViewById(R.id.installed_mods_download).setOnClickListener(v ->
                Tools.swapFragment(requireActivity(), ModsDownloadFragment.class, ModsDownloadFragment.TAG, null));
        refresh(view);
    }

    @Override
    public void onResume() {
        super.onResume();
        if (getView() != null) refresh(getView());
    }

    private void refresh(View view) {
        TextView status = view.findViewById(R.id.installed_mods_status);
        ListView list = view.findViewById(R.id.installed_mods_list);
        Instance instance = Instances.loadSelectedInstance();
        if (instance == null) {
            currentDirectory = null;
            status.setText(R.string.no_instance);
            list.setAdapter(null);
            return;
        }
        currentDirectory = new File(instance.getGameDirectory(), FOLDERS[contentType]);
        File[] files = currentDirectory.listFiles(file -> {
            String name = file.getName().toLowerCase(Locale.ROOT);
            return file.isFile() && (contentType == 0
                    ? name.endsWith(".jar") || name.endsWith(".jar.disabled") : name.endsWith(".zip"));
        });
        if (files == null && currentDirectory.exists()) {
            status.setText(R.string.installed_mods_unavailable);
            list.setAdapter(null);
            return;
        }
        if (files == null) files = new File[0];
        Arrays.sort(files, (left, right) -> String.CASE_INSENSITIVE_ORDER.compare(left.getName(), right.getName()));
        List<File> mods = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        for (File file : files) {
            if (!isDirectChild(currentDirectory, file)) continue;
            mods.add(file);
            boolean disabled = file.getName().toLowerCase(Locale.ROOT).endsWith(".disabled");
            labels.add(contentType == 0 ? file.getName() + "\n" + getString(disabled ? R.string.installed_mod_disabled : R.string.installed_mod_enabled) : file.getName());
        }
        status.setText(mods.isEmpty() ? getString(R.string.installed_content_empty, instance.name)
                : getString(R.string.installed_content_count, instance.name, mods.size()));
        list.setAdapter(new ArrayAdapter<>(requireContext(), R.layout.item_installed_content, android.R.id.text1, labels));
        File directory = currentDirectory;
        list.setOnItemClickListener((parent, row, position, id) -> showActions(view, directory, mods.get(position)));
    }

    private boolean isDirectChild(File directory, File file) {
        try { return directory.getCanonicalFile().equals(file.getCanonicalFile().getParentFile()); }
        catch (IOException e) { return false; }
    }

    private boolean isCurrentFile(File directory, File file) {
        Instance current = Instances.loadSelectedInstance();
        if (current == null || !new File(current.getGameDirectory(), FOLDERS[contentType]).equals(directory)) return false;
        return file.isFile() && isDirectChild(directory, file);
    }

    private void showActions(View view, File directory, File file) {
        if (!isCurrentFile(directory, file)) { refresh(view); return; }
        boolean disabled = file.getName().toLowerCase(Locale.ROOT).endsWith(".disabled");
        boolean mod = contentType == 0;
        String[] actions = mod ? new String[]{getString(disabled ? R.string.installed_mod_enable : R.string.installed_mod_disable), getString(R.string.installed_mod_delete)}
                : new String[]{getString(R.string.installed_mod_delete)};
        new AlertDialog.Builder(requireContext()).setTitle(file.getName()).setItems(actions, (dialog, which) -> {
            if (mod && which == 0) toggle(view, directory, file, disabled);
            else new AlertDialog.Builder(requireContext()).setTitle(R.string.installed_mod_delete)
                    .setMessage(getString(R.string.installed_mod_delete_confirm, file.getName()))
                    .setNegativeButton(android.R.string.cancel, null)
                    .setPositiveButton(R.string.installed_mod_delete, (d, w) -> {
                        if (!isCurrentFile(directory, file) || !file.delete()) showError();
                        refresh(view);
                    }).show();
        }).setNegativeButton(android.R.string.cancel, null).show();
    }

    private void toggle(View view, File directory, File file, boolean disabled) {
        String name = file.getName();
        String targetName = disabled ? name.substring(0, name.length() - ".disabled".length()) : name + ".disabled";
        File target = new File(directory, targetName);
        if (!isCurrentFile(directory, file) || target.exists() || !file.renameTo(target)) showError();
        refresh(view);
    }

    private void showError() {
        new AlertDialog.Builder(requireContext()).setMessage(R.string.installed_mods_operation_failed)
                .setPositiveButton(android.R.string.ok, null).show();
    }
}
