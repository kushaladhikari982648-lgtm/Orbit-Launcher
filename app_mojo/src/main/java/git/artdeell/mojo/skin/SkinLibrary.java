package git.artdeell.mojo.skin;

import android.util.Log;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import git.artdeell.mojo.Tools;

/**
 * Launcher-side saved skin library. Skins are validated PNGs stored in the
 * launcher data folder with a small JSON index, so a skin can be previewed
 * and applied to any account or profile without re-importing the file.
 */
public final class SkinLibrary {
    private static final String TAG = "SkinLibrary";
    private static final int LIMIT = 1024 * 1024;
    private static final int MAX_SKINS = 64;

    public static final class Entry {
        public final String name;
        public final boolean slim;
        public final long created;
        public final File file;
        Entry(String name, boolean slim, long created, File file) {
            this.name = name; this.slim = slim; this.created = created; this.file = file;
        }
        public byte[] load() throws IOException {
            byte[] png = FileUtilsRead.read(this.file, LIMIT);
            if (png == null) throw new IOException("The saved skin file is missing.");
            return png;
        }
    }

    private SkinLibrary() { }

    private static File folder() {
        return new File(Tools.DIR_DATA, "skinlibrary");
    }

    private static File indexFile() {
        return new File(folder(), "skins.json");
    }

    /** Sanitized, traversal-safe file name for a saved skin. */
    private static String fileName(String name) {
        String clean = name.replaceAll("[^A-Za-z0-9 ._()-]", "_").trim();
        if (clean.isEmpty()) clean = "skin";
        if (clean.length() > 32) clean = clean.substring(0, 32);
        return clean;
    }

    private static List<Entry> readIndex() {
        List<Entry> entries = new ArrayList<>();
        File index = indexFile();
        if (!index.isFile()) return entries;
        try {
            byte[] raw = FileUtilsRead.read(index, LIMIT);
            String text = raw == null ? "" : new String(raw, java.nio.charset.StandardCharsets.UTF_8);
            JsonArray array = JsonParser.parseString(text).getAsJsonArray();
            for (JsonElement element : array) {
                if (!element.isJsonObject()) continue;
                JsonObject object = element.getAsJsonObject();
                String name = object.has("name") && object.get("name").isJsonPrimitive() ? object.get("name").getAsString() : null;
                String file = object.has("file") && object.get("file").isJsonPrimitive() ? object.get("file").getAsString() : null;
                if (name == null || file == null || file.contains("/") || file.contains("\\") || file.contains("..")) continue;
                boolean slim = object.has("slim") && object.get("slim").isJsonPrimitive() && object.get("slim").getAsBoolean();
                long created = object.has("created") && object.get("created").isJsonPrimitive() ? object.get("created").getAsLong() : 0L;
                File target = new File(folder(), file);
                if (target.isFile()) entries.add(new Entry(name, slim, created, target));
            }
        } catch (RuntimeException | IOException e) {
            Log.w(TAG, "Could not read the skin library index", e);
        }
        return entries;
    }

    private static void writeIndex(List<Entry> entries) throws IOException {
        File folder = folder();
        if (!folder.isDirectory() && !folder.mkdirs() && !folder.isDirectory())
            throw new IOException("Cannot create the skin library folder.");
        JsonArray array = new JsonArray();
        for (Entry entry : entries) {
            JsonObject object = new JsonObject();
            object.addProperty("name", entry.name);
            object.addProperty("slim", entry.slim);
            object.addProperty("created", entry.created);
            object.addProperty("file", entry.file.getName());
            array.add(object);
        }
        File index = indexFile();
        File temp = File.createTempFile("orbit-skins-", ".tmp", folder);
        try {
            try (FileOutputStream out = new FileOutputStream(temp)) {
                out.write(array.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
                out.getFD().sync();
            }
            try { android.system.Os.rename(temp.getAbsolutePath(), index.getAbsolutePath()); }
            catch (android.system.ErrnoException e) { throw new IOException("Cannot update the skin library.", e); }
        } finally { if (temp.exists()) temp.delete(); }
    }

    /** Newest skins first so the library dialog lists recent imports on top. */
    public static List<Entry> list() {
        List<Entry> entries = readIndex();
        Collections.sort(entries, (a, b) -> Long.compare(b.created, a.created));
        return entries;
    }

    public static Entry save(String name, SkinService.Skin skin) throws IOException {
        if (name == null) throw new IOException("Enter a name for the skin.");
        String clean = fileName(name);
        List<Entry> entries = readIndex();
        if (entries.size() >= MAX_SKINS) throw new IOException("The skin library is full (maximum " + MAX_SKINS + ").");
        for (Entry entry : entries) {
            if (entry.name.equals(clean)) throw new IOException("A skin named " + clean + " already exists.");
        }
        File folder = folder();
        if (!folder.isDirectory() && !folder.mkdirs() && !folder.isDirectory())
            throw new IOException("Cannot create the skin library folder.");
        File target = new File(folder, fileName(clean) + ".png");
        if (!target.getParentFile().equals(folder) || target.getName().startsWith(".")) throw new IOException("Invalid skin name.");
        SkinService.validate(skin.png, skin.slim);
        File temp = File.createTempFile("orbit-skin-", ".tmp", folder);
        try {
            try (FileOutputStream out = new FileOutputStream(temp)) {
                out.write(skin.png);
                out.getFD().sync();
            }
            try { android.system.Os.rename(temp.getAbsolutePath(), target.getAbsolutePath()); }
            catch (android.system.ErrnoException e) { throw new IOException("Cannot save the skin.", e); }
        } finally { if (temp.exists()) temp.delete(); }
        Entry entry = new Entry(clean, skin.slim, System.currentTimeMillis(), target);
        entries.add(entry);
        writeIndex(entries);
        return entry;
    }

    public static void delete(Entry entry) throws IOException {
        List<Entry> entries = readIndex();
        boolean removed = entries.removeIf(existing -> existing.file.equals(entry.file));
        if (entry.file.isFile() && !entry.file.delete()) throw new IOException("Cannot delete the skin file.");
        if (removed) writeIndex(entries);
    }

    /** Minimal bounded reader so the library never loads oversized files. */
    private static final class FileUtilsRead {
        static byte[] read(File file, int limit) throws IOException {
            if (!file.isFile()) return null;
            try (java.io.FileInputStream in = new java.io.FileInputStream(file);
                 java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream()) {
                byte[] buffer = new byte[8192];
                int n, total = 0;
                while ((n = in.read(buffer)) != -1) {
                    total += n;
                    if (total > limit) throw new IOException("The file is too large.");
                    out.write(buffer, 0, n);
                }
                return out.toByteArray();
            }
        }
    }
}
