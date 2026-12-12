package git.artdeell.mojo.fragments;

import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Spinner;
import android.widget.AdapterView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.Locale;

import git.artdeell.mojo.MojoApplication;
import git.artdeell.mojo.R;
import git.artdeell.mojo.Tools;
import git.artdeell.mojo.instances.Instance;
import git.artdeell.mojo.instances.Instances;
import git.artdeell.mojo.modding.browser.ProjectResultsAdapter;

/** Searches Modrinth and installs a selected download into the active profile. */
public class ModsDownloadFragment extends Fragment {
    public static final String TAG = "ModsDownloadFragment";
    private int requestId;
    private int offset;
    private String activeQuery = "";
    private String activeVersion = "";
    private static final int PAGE_SIZE = 30;
    private static final String[] TYPES = {"mod", "resourcepack", "shader"};
    private static final String[] FOLDERS = {"mods", "resourcepacks", "shaderpacks"};

    public ModsDownloadFragment() { super(R.layout.fragment_mods_download); }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        EditText query = view.findViewById(R.id.mods_query);
        view.findViewById(R.id.download_previous).setOnClickListener(v -> {
            offset = Math.max(0, offset - PAGE_SIZE);
            searchPage(view);
        });
        view.findViewById(R.id.download_next).setOnClickListener(v -> {
            offset += PAGE_SIZE;
            searchPage(view);
        });
        view.findViewById(R.id.mods_search).setOnClickListener(v -> search(view, query.getText().toString()));
        query.setOnEditorActionListener((v, action, event) -> {
            if (action != EditorInfo.IME_ACTION_SEARCH) return false;
            search(view, query.getText().toString());
            return true;
        });
        EditText versionInput = view.findViewById(R.id.download_game_version);
        versionInput.setOnEditorActionListener((v, action, event) -> {
            if (action != EditorInfo.IME_ACTION_SEARCH && action != EditorInfo.IME_ACTION_DONE) return false;
            search(view, query.getText().toString());
            return true;
        });
        Spinner types = view.findViewById(R.id.download_type);
        ArrayAdapter<CharSequence> typesAdapter = ArrayAdapter.createFromResource(requireContext(), R.array.download_types, android.R.layout.simple_spinner_item);
        typesAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        types.setAdapter(typesAdapter);
        int[] categoryButtons = {R.id.download_mods, R.id.download_resources, R.id.download_shaders};
        for (int i = 0; i < categoryButtons.length; i++) {
            final int index = i;
            view.findViewById(categoryButtons[i]).setOnClickListener(v -> {
                if (types.getSelectedItemPosition() == index) search(view, query.getText().toString());
                else types.setSelection(index);
            });
        }
        view.findViewById(R.id.installed_mods_button).setOnClickListener(v ->
                Tools.swapFragment(requireActivity(), InstalledModsFragment.class, InstalledModsFragment.TAG, null));
        view.findViewById(R.id.download_modpacks).setOnClickListener(v ->
                Tools.swapFragment(requireActivity(), SearchModFragment.class, SearchModFragment.TAG, null));
        types.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View item, int position, long id) {
                for (int i = 0; i < categoryButtons.length; i++) {
                    view.findViewById(categoryButtons[i]).setAlpha(i == position ? 1f : 0.65f);
                }
                search(view, query.getText().toString());
            }
            @Override public void onNothingSelected(AdapterView<?> parent) { }
        });
    }

    private void status(View view, String text) {
        Tools.runOnUiThread(() -> {
            if (getView() == view) ((TextView) view.findViewById(R.id.mods_status)).setText(text);
        });
    }

    private HttpURLConnection open(String address) throws IOException {
        URL url = new URL(address);
        if (!"https".equals(url.getProtocol()) ||
                !("api.modrinth.com".equals(url.getHost()) || "cdn.modrinth.com".equals(url.getHost())))
            throw new IOException("Unexpected download host");
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        connection.setInstanceFollowRedirects(false);
        connection.setConnectTimeout(15000);
        connection.setReadTimeout(30000);
        connection.setRequestProperty("User-Agent", "MojoLauncher-ModBrowser/1.0");
        if (connection.getResponseCode() != 200) {
            int code = connection.getResponseCode();
            connection.disconnect();
            throw new IOException("HTTP " + code);
        }
        return connection;
    }

    private JsonElement json(String address) throws IOException {
        HttpURLConnection connection = open(address);
        try (InputStreamReader reader = new InputStreamReader(connection.getInputStream(), "UTF-8")) {
            return Tools.GLOBAL_GSON.fromJson(reader, JsonElement.class);
        } finally { connection.disconnect(); }
    }

    private void search(View view, String query) {
        offset = 0;
        activeQuery = query;
        activeVersion = ((EditText) view.findViewById(R.id.download_game_version)).getText().toString().trim();
        searchPage(view);
    }

    private void searchPage(View view) {
        final int pageOffset = offset;
        final String query = activeQuery;
        final String version = activeVersion;
        view.findViewById(R.id.download_previous).setEnabled(false);
        view.findViewById(R.id.download_next).setEnabled(false);
        final int request = ++requestId;
        final int type = ((Spinner) view.findViewById(R.id.download_type)).getSelectedItemPosition();
        if (type < 0 || type >= TYPES.length) return;
        status(view, getString(R.string.mods_loading));
        ((ListView) view.findViewById(R.id.mods_results)).setAdapter(null);
        MojoApplication.sExecutorService.execute(() -> {
            try {
                JsonArray facets = new JsonArray();
                JsonArray typeFacet = new JsonArray();
                typeFacet.add("project_type:" + TYPES[type]);
                facets.add(typeFacet);
                if (!version.isEmpty()) {
                    JsonArray versionFacet = new JsonArray();
                    versionFacet.add("versions:" + version);
                    facets.add(versionFacet);
                }
                String address = "https://api.modrinth.com/v2/search?limit=" + PAGE_SIZE + "&offset=" + pageOffset + "&facets=" +
                        URLEncoder.encode(facets.toString(), "UTF-8") + "&query=" + URLEncoder.encode(query, "UTF-8");
                JsonObject response = json(address).getAsJsonObject();
                JsonArray hits = response.getAsJsonArray("hits");
                int total = response.get("total_hits").getAsInt();
                List<ProjectResultsAdapter.Project> projects = new ArrayList<>();
                for (JsonElement hit : hits) {
                    JsonObject item = hit.getAsJsonObject();
                    String iconUrl = item.has("icon_url") && !item.get("icon_url").isJsonNull() ? item.get("icon_url").getAsString() : null;
                    projects.add(new ProjectResultsAdapter.Project(item.get("project_id").getAsString(),
                            item.get("title").getAsString(), item.get("description").getAsString(), iconUrl));
                }
                Tools.runOnUiThread(() -> {
                    if (getView() != view || request != requestId) return;
                    ListView list = view.findViewById(R.id.mods_results);
                    list.setAdapter(new ProjectResultsAdapter(requireContext(), projects));
                    list.setOnItemClickListener((parent, row, position, id) -> versions(view, projects.get(position).id, type));
                    ((TextView) view.findViewById(R.id.mods_status)).setText(projects.isEmpty()
                            ? getString(R.string.mods_empty) : getString(R.string.download_page, pageOffset + 1, pageOffset + projects.size(), total));
                    view.findViewById(R.id.download_previous).setEnabled(pageOffset > 0);
                    view.findViewById(R.id.download_next).setEnabled(pageOffset + projects.size() < total);
                });
            } catch (Exception e) {
                Tools.runOnUiThread(() -> {
                    if (getView() == view && request == requestId) {
                        ((TextView) view.findViewById(R.id.mods_status)).setText(getString(R.string.mods_error, e.getMessage()));
                        view.findViewById(R.id.download_previous).setEnabled(pageOffset > 0);
                    }
                });
            }
        });
    }

    private void versions(View view, String projectId, int type) {
        final String versionFilter = activeVersion;
        final int request = ++requestId;
        status(view, getString(R.string.mods_loading));
        MojoApplication.sExecutorService.execute(() -> {
            try {
                String address = "https://api.modrinth.com/v2/project/" + URLEncoder.encode(projectId, "UTF-8") + "/version";
                if (!versionFilter.isEmpty()) {
                    JsonArray gameVersions = new JsonArray();
                    gameVersions.add(versionFilter);
                    address += "?game_versions=" + URLEncoder.encode(gameVersions.toString(), "UTF-8");
                }
                JsonArray versions = json(address).getAsJsonArray();
                List<String> labels = new ArrayList<>();
                List<JsonObject> files = new ArrayList<>();
                List<JsonObject> versionData = new ArrayList<>();
                for (JsonElement element : versions) {
                    JsonObject version = element.getAsJsonObject();
                    JsonArray candidates = version.getAsJsonArray("files");
                    if (candidates == null || candidates.size() == 0) continue;
                    JsonObject file = candidates.get(0).getAsJsonObject();
                    for (JsonElement candidate : candidates) {
                        JsonObject obj = candidate.getAsJsonObject();
                        if (obj.has("primary") && obj.get("primary").getAsBoolean()) { file = obj; break; }
                    }
                    if (!file.has("hashes") || !file.getAsJsonObject("hashes").has("sha512")) continue;
                    labels.add(version.get("name").getAsString() + "\nMinecraft " + version.getAsJsonArray("game_versions") + " · " + version.getAsJsonArray("loaders"));
                    files.add(file);
                    versionData.add(version);
                }
                Tools.runOnUiThread(() -> {
                    if (getView() != view || request != requestId) return;
                    ((TextView) view.findViewById(R.id.mods_status)).setText("");
                    if (labels.isEmpty()) { status(view, getString(R.string.mods_no_versions)); return; }
                    new AlertDialog.Builder(requireContext()).setTitle(R.string.mods_choose_version)
                            .setItems(labels.toArray(new String[0]), (dialog, which) -> loadDependenciesAndConfirm(view, files.get(which), versionData.get(which), type))
                            .setNegativeButton(android.R.string.cancel, null).show();
                });
            } catch (Exception e) {
                Tools.runOnUiThread(() -> {
                    if (getView() == view && request == requestId)
                        ((TextView) view.findViewById(R.id.mods_status)).setText(getString(R.string.mods_error, e.getMessage()));
                });
            }
        });
    }

    private void loadDependenciesAndConfirm(View view, JsonObject file, JsonObject version, int type) {
        if (type != 0) { confirmInstall(view, file, type, ""); return; }
        final int request = ++requestId;
        status(view, getString(R.string.mods_loading_dependencies));
        MojoApplication.sExecutorService.execute(() -> {
            String summary;
            try { summary = dependencySummary(version, view.getResources()); }
            catch (Exception e) { summary = view.getContext().getString(R.string.mods_dependencies_unavailable); }
            final String result = summary;
            Tools.runOnUiThread(() -> {
                if (getView() != view || request != requestId) return;
                ((TextView) view.findViewById(R.id.mods_status)).setText("");
                confirmInstall(view, file, type, result);
            });
        });
    }

    private String dependencySummary(JsonObject version, android.content.res.Resources resources) {
        if (!version.has("dependencies") || !version.get("dependencies").isJsonArray())
            return resources.getString(R.string.mods_dependencies_unavailable);
        JsonArray dependencies = version.getAsJsonArray("dependencies");
        if (dependencies.size() == 0) return resources.getString(R.string.mods_dependencies_none);
        JsonArray ids = new JsonArray();
        for (JsonElement entry : dependencies) {
            if (ids.size() >= 40) break;
            if (!entry.isJsonObject()) continue;
            JsonObject dep = entry.getAsJsonObject();
            if (dep.has("project_id") && !dep.get("project_id").isJsonNull()) ids.add(dep.get("project_id").getAsString());
        }
        Map<String, String> titles = new HashMap<>();
        if (ids.size() > 0) {
            try {
                JsonArray projects = json("https://api.modrinth.com/v2/projects?ids=" + URLEncoder.encode(ids.toString(), "UTF-8")).getAsJsonArray();
                for (JsonElement item : projects) {
                    JsonObject project = item.getAsJsonObject();
                    titles.put(project.get("id").getAsString(), project.get("title").getAsString());
                }
            } catch (Exception ignored) { }
        }
        StringBuilder result = new StringBuilder(resources.getString(R.string.mods_dependencies_heading));
        int count = 0;
        for (JsonElement entry : dependencies) {
            if (count++ >= 40) { result.append("\n…"); break; }
            if (!entry.isJsonObject()) continue;
            JsonObject dep = entry.getAsJsonObject();
            String kind = dep.has("dependency_type") && !dep.get("dependency_type").isJsonNull() ? dep.get("dependency_type").getAsString() : "unknown";
            if (kind.length() > 40) kind = kind.substring(0, 40);
            String projectId = dep.has("project_id") && !dep.get("project_id").isJsonNull() ? dep.get("project_id").getAsString() : null;
            String name = projectId == null ? null : titles.get(projectId);
            if (name == null) name = projectId == null ? "" : "Project " + projectId;
            if (name.isEmpty() && dep.has("file_name") && !dep.get("file_name").isJsonNull()) name = dep.get("file_name").getAsString();
            if (name.isEmpty() && dep.has("version_id") && !dep.get("version_id").isJsonNull()) name = "Version " + dep.get("version_id").getAsString();
            if (name.isEmpty()) name = "Unknown";
            if (name.length() > 120) name = name.substring(0, 120) + "…";
            result.append("\n• ").append(kind).append(": ").append(name);
        }
        result.append("\n\n").append(resources.getString(R.string.mods_dependencies_manual));
        return result.toString();
    }

    private void confirmInstall(View view, JsonObject file, int type, String dependencyInfo) {
        Instance instance = Instances.loadSelectedInstance();
        if (instance == null) { status(view, getString(R.string.no_instance)); return; }
        String filename = file.get("filename").getAsString();
        File destination = new File(instance.getGameDirectory(), FOLDERS[type]);
        new AlertDialog.Builder(requireContext()).setTitle(R.string.mods_confirm_title)
                .setMessage(getString(R.string.mods_confirm, filename, FOLDERS[type]) + (dependencyInfo.isEmpty() ? "" : "\n\n" + dependencyInfo))
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.mods_install, (dialog, which) -> install(view, destination, filename,
                        file.get("url").getAsString(), file.getAsJsonObject("hashes").get("sha512").getAsString(), type))
                .show();
    }

    private void install(View view, File directory, String name, String url, String hash, int type) {
        status(view, getString(R.string.mods_installing));
        MojoApplication.sExecutorService.execute(() -> {
            File temp = null;
            try {
                if (!name.equals(new File(name).getName()) || !(name.toLowerCase(Locale.ROOT).endsWith(type == 0 ? ".jar" : ".zip")))
                    throw new IOException("Invalid mod filename");
                if (!directory.isDirectory() && !directory.mkdirs()) throw new IOException("Cannot create mods folder");
                File target = new File(directory, name);
                if (target.exists()) throw new IOException("A file with this name already exists");
                temp = File.createTempFile("mod-download-", ".tmp", directory);
                HttpURLConnection connection = open(url);
                MessageDigest digest = MessageDigest.getInstance("SHA-512");
                try (InputStream input = connection.getInputStream(); FileOutputStream output = new FileOutputStream(temp)) {
                    byte[] buffer = new byte[16384]; int count; long total = 0;
                    while ((count = input.read(buffer)) != -1) {
                        total += count;
                        if (total > 200L * 1024 * 1024) throw new IOException("File is too large");
                        digest.update(buffer, 0, count); output.write(buffer, 0, count);
                    }
                } finally { connection.disconnect(); }
                StringBuilder actual = new StringBuilder();
                for (byte b : digest.digest()) actual.append(String.format(Locale.ROOT, "%02x", b & 0xff));
                if (!actual.toString().equalsIgnoreCase(hash)) throw new IOException("Checksum mismatch");
                synchronized (ModsDownloadFragment.class) {
                    if (target.exists() || !temp.renameTo(target)) throw new IOException("Cannot save mod file");
                }
                status(view, view.getContext().getString(R.string.mods_installed, name));
            } catch (Exception e) {
                status(view, view.getContext().getString(R.string.mods_install_error, e.getMessage()));
            } finally { if (temp != null) temp.delete(); }
        });
    }
}
