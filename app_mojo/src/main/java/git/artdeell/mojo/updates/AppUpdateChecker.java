package git.artdeell.mojo.updates;

import android.app.Activity;
import android.content.SharedPreferences;
import android.util.Log;

import androidx.appcompat.app.AlertDialog;
import androidx.preference.PreferenceManager;

import git.artdeell.mojo.BuildConfig;
import git.artdeell.mojo.MojoApplication;
import git.artdeell.mojo.R;
import git.artdeell.mojo.Tools;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Checks published GitHub releases and shows at most one notice for each release. */
public final class AppUpdateChecker {
    public static final String REPOSITORY = "kushaladhikari982648-lgtm/Orbit-Launcher";
    public static final String GITHUB_RELEASE_URL = "https://github.com/" + REPOSITORY + "/releases/latest";
    public static final String DOWNLOAD_SITE_URL =
            "https://kushaladhikari982648-lgtm.github.io/Orbit-Launcher/";
    public static final String APK_DOWNLOAD_URL = DOWNLOAD_SITE_URL + "download/latest.apk";

    private static final String LATEST_RELEASE_API =
            "https://api.github.com/repos/" + REPOSITORY + "/releases/latest";
    private static final String PREF_NOTICED_RELEASE = "app_update_noticed_release";
    private static final AtomicBoolean CHECKING = new AtomicBoolean(false);
    private static final Pattern VERSION_PATTERN = Pattern.compile("(\\d+(?:\\.\\d+)+)");

    private AppUpdateChecker() {}

    public static void checkForUpdate(Activity activity) {
        if (activity == null || activity.isFinishing() || !CHECKING.compareAndSet(false, true)) return;
        MojoApplication.sExecutorService.execute(() -> {
            try {
                ReleaseInfo release = fetchLatestRelease();
                if (release != null && release.hasApk && isNewerRelease(release, activity)) {
                    showNotice(activity, release);
                }
            } catch (Exception error) {
                Log.w("OrbitUpdate", "Update check failed", error);
            } finally {
                CHECKING.set(false);
            }
        });
    }

    private static ReleaseInfo fetchLatestRelease() throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(LATEST_RELEASE_API).openConnection();
        try {
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(10000);
            connection.setRequestProperty("Accept", "application/vnd.github+json");
            connection.setRequestProperty("User-Agent", "Orbit-Launcher-Updater");
            connection.setRequestProperty("X-GitHub-Api-Version", "2022-11-28");
            if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) return null;
            InputStream input = connection.getInputStream();
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int count;
            while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
            input.close();
            JSONObject json = new JSONObject(new String(output.toByteArray(), StandardCharsets.UTF_8));
            ReleaseInfo release = new ReleaseInfo();
            release.tag = json.optString("tag_name", "");
            release.name = json.optString("name", release.tag);
            release.url = json.optString("html_url", GITHUB_RELEASE_URL);
            JSONArray assets = json.optJSONArray("assets");
            if (assets != null) {
                for (int i = 0; i < assets.length(); i++) {
                    JSONObject asset = assets.optJSONObject(i);
                    if (asset != null && asset.optString("name", "").toLowerCase(Locale.ROOT).endsWith(".apk")) {
                        release.hasApk = true;
                        break;
                    }
                }
            }
            return release;
        } finally {
            connection.disconnect();
        }
    }

    private static boolean isNewerRelease(ReleaseInfo release, Activity activity) {
        String current = BuildConfig.VERSION_NAME;
        String releaseVersion = extractVersion(release.tag + " " + release.name);
        String currentVersion = extractVersion(current);
        if (releaseVersion != null && currentVersion != null) {
            return compareVersions(releaseVersion, currentVersion) > 0;
        }
        if (releaseVersion != null) return true;
        String noticed = preferences(activity).getString(PREF_NOTICED_RELEASE, "");
        return release.tag.length() > 0 && !release.tag.equals(noticed)
                && !release.tag.equals(current);
    }

    private static String extractVersion(String value) {
        if (value == null) return null;
        Matcher matcher = VERSION_PATTERN.matcher(value);
        return matcher.find() ? matcher.group(1) : null;
    }

    private static int compareVersions(String first, String second) {
        String[] left = first.split("\\.");
        String[] right = second.split("\\.");
        int count = Math.max(left.length, right.length);
        for (int i = 0; i < count; i++) {
            int a = i < left.length ? parsePart(left[i]) : 0;
            int b = i < right.length ? parsePart(right[i]) : 0;
            if (a != b) return a < b ? -1 : 1;
        }
        return 0;
    }

    private static int parsePart(String value) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    private static void showNotice(Activity activity, ReleaseInfo release) {
        activity.runOnUiThread(() -> {
            if (activity.isFinishing() || activity.isDestroyed()) return;
            SharedPreferences preferences = preferences(activity);
            if (release.tag.equals(preferences.getString(PREF_NOTICED_RELEASE, ""))) return;
            preferences.edit().putString(PREF_NOTICED_RELEASE, release.tag).apply();
            String title = release.name == null || release.name.length() == 0 ? release.tag : release.name;
            new AlertDialog.Builder(activity)
                    .setTitle(R.string.update_available_title)
                    .setMessage(activity.getString(R.string.update_available_message, title))
                    .setPositiveButton(R.string.update_download_apk, (dialog, which) ->
                            Tools.openURL(activity, APK_DOWNLOAD_URL))
                    .setNegativeButton(R.string.update_github_release, (dialog, which) ->
                            Tools.openURL(activity, release.url))
                    .setNeutralButton(android.R.string.cancel, null)
                    .show();
        });
    }

    private static SharedPreferences preferences(Activity activity) {
        return PreferenceManager.getDefaultSharedPreferences(activity.getApplicationContext());
    }

    private static final class ReleaseInfo {
        String tag = "";
        String name = "";
        String url = GITHUB_RELEASE_URL;
        boolean hasApk;
    }
}
