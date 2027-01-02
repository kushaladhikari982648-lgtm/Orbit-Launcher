package git.artdeell.mojo.skin;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.SecureRandom;
import java.security.Signature;
import java.util.Base64;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Local Yggdrasil authentication server for offline accounts, following the
 * approach of Zalith Launcher and HMCL: the game is started with the bundled
 * authlib-injector agent pointed at this server, and authlib resolves player
 * skins from here instead of the Mojang session servers. No mod is needed.
 *
 * Serves the classic Yggdrasil routes (root metadata, batch profile lookup,
 * hasJoined/joinServer, profile by UUID, texture blobs) and signs texture
 * properties with an RSA key published in the root metadata, exactly like a
 * third-party Yggdrasil server. Listens only on 127.0.0.1.
 */
public final class OfflineYggdrasilServer {
    private static final int MAX_HEADER_BYTES = 16384;
    private static final int MAX_BODY_BYTES = 16384;
    private static final int MAX_SKIN_BYTES = 1024 * 1024;

    private static OfflineYggdrasilServer sInstance;

    public static synchronized OfflineYggdrasilServer get() {
        if (sInstance == null) sInstance = new OfflineYggdrasilServer();
        return sInstance;
    }

    /** One offline player entry served to the game. */
    public static final class Character {
        public final String compactUuid;
        public final String name;
        public final byte[] skin;
        public final boolean slim;
        Character(String compactUuid, String name, byte[] skin, boolean slim) {
            this.compactUuid = compactUuid; this.name = name; this.skin = skin; this.slim = slim;
        }
    }

    private ServerSocket mServerSocket;
    private Thread mThread;
    private final Map<String, Character> mCharactersByUuid = new LinkedHashMap<>();
    private final Map<String, Character> mCharactersByName = new LinkedHashMap<>();
    private final Map<String, byte[]> mTextures = new HashMap<>();
    private final KeyPair mKeyPair;

    private OfflineYggdrasilServer() {
        KeyPair pair = null;
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            // Mojang uses 1024-bit keys for texture properties; keep parity so
            // property payloads stay small and key generation stays fast.
            generator.initialize(1024, new SecureRandom());
            pair = generator.generateKeyPair();
        } catch (Exception e) {
            throw new IllegalStateException("Cannot create the offline skin key pair", e);
        }
        mKeyPair = pair;
    }

    /** Offline UUID, identical to vanilla's OfflinePlayer derivation. */
    public static String offlineUuid(String username) {
        UUID uuid = UUID.nameUUIDFromBytes(("OfflinePlayer:" + username).getBytes(StandardCharsets.UTF_8));
        return uuid.toString().replace("-", "");
    }

    public static String skinHash(byte[] skin) {
        try {
            java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-256");
            StringBuilder result = new StringBuilder();
            for (byte b : digest.digest(skin)) result.append(String.format(Locale.ROOT, "%02x", b & 0xff));
            return result.toString();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /** Start listening on 127.0.0.1 with an ephemeral port; safe to call repeatedly. */
    public synchronized void startIfNeeded() throws IOException {
        if (mServerSocket != null && !mServerSocket.isClosed()) return;
        mServerSocket = new ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"));
        mThread = new Thread(this::serve, "OrbitOfflineYggdrasil");
        mThread.setDaemon(true);
        mThread.start();
    }

    public synchronized boolean isRunning() {
        return mServerSocket != null && !mServerSocket.isClosed();
    }

    /** Base URL the game should be pointed at. */
    public synchronized String url() {
        if (mServerSocket == null) throw new IllegalStateException("The offline skin server is not running");
        return "http://127.0.0.1:" + mServerSocket.getLocalPort();
    }

    public synchronized void clearCharacters() {
        mCharactersByUuid.clear();
        mCharactersByName.clear();
        mTextures.clear();
    }

    public synchronized void register(String name, byte[] skin, boolean slim) {
        if (name == null || !name.matches("[A-Za-z0-9_]{1,16}")) return;
        if (skin != null && skin.length == 0) skin = null; // no skin: serve the default vanilla look
        String compactUuid = offlineUuid(name);
        Character character = new Character(compactUuid, name, skin, slim);
        mCharactersByUuid.put(compactUuid, character);
        mCharactersByName.put(name.toLowerCase(Locale.ROOT), character);
        if (skin != null) mTextures.put(skinHash(skin), skin);
    }

    public synchronized int characterCount() {
        return mCharactersByUuid.size();
    }

    private void serve() {
        while (true) {
            final Socket socket;
            try { socket = mServerSocket.accept(); }
            catch (IOException e) { return; }
            Thread worker = new Thread(() -> handle(socket), "OrbitYggdrasilConn");
            worker.setDaemon(true);
            worker.start();
        }
    }

    private void handle(Socket socket) {
        try (Socket s = socket;
             BufferedReader reader = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.US_ASCII));
             OutputStream output = s.getOutputStream()) {
            s.setSoTimeout(10000);
            String requestLine = reader.readLine();
            if (requestLine == null) return;
            String[] parts = requestLine.split(" ");
            if (parts.length < 2) return;
            String method = parts[0];
            String target = parts[1];
            int contentLength = 0;
            int headerBytes = requestLine.length();
            String line;
            while ((line = reader.readLine()) != null && line.length() > 0) {
                headerBytes += line.length();
                if (headerBytes > MAX_HEADER_BYTES) return;
                String lower = line.toLowerCase(Locale.ROOT);
                if (lower.startsWith("content-length:")) {
                    try { contentLength = Integer.parseInt(line.substring(15).trim()); }
                    catch (NumberFormatException ignored) { }
                    if (contentLength < 0 || contentLength > MAX_BODY_BYTES) return;
                }
            }
            String path = target;
            String query = "";
            int queryStart = target.indexOf('?');
            if (queryStart >= 0) {
                path = target.substring(0, queryStart);
                query = target.substring(queryStart + 1);
            }
            byte[] body = contentLength > 0 ? readLimited(s.getInputStream(), contentLength) : new byte[0];
            Response response = route(method, path, query, body);
            if (response == null) response = notFound();
            writeResponse(output, response);
        } catch (Exception e) {
            // Connection errors are normal while the game probes the endpoints.
        }
    }

    private static byte[] readLimited(InputStream input, int length) throws IOException {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int remaining = length;
            while (remaining > 0) {
                int n = input.read(buffer, 0, Math.min(buffer.length, remaining));
                if (n == -1) break;
                out.write(buffer, 0, n);
                remaining -= n;
            }
            return out.toByteArray();
        }
    }

    private static final class Response {
        final int code;
        final String type;
        final byte[] body;
        Response(int code, String type, byte[] body) { this.code = code; this.type = type; this.body = body; }
    }

    private static void writeResponse(OutputStream output, Response response) throws IOException {
        String head = "HTTP/1.1 " + response.code + " " + reason(response.code)
                + "\r\nContent-Type: " + response.type
                + "\r\nContent-Length: " + response.body.length
                + "\r\nConnection: close\r\n\r\n";
        output.write(head.getBytes(StandardCharsets.US_ASCII));
        if (response.body.length > 0) output.write(response.body);
        output.flush();
    }

    private static String reason(int code) {
        switch (code) {
            case 200: return "OK";
            case 204: return "No Content";
            case 404: return "Not Found";
            default: return "Status";
        }
    }

    private static Response ok(String json) {
        return new Response(200, "application/json; charset=utf-8", json.getBytes(StandardCharsets.UTF_8));
    }

    private static Response notFound() {
        return new Response(404, "application/json; charset=utf-8", "{\"error\":\"NotFound\"}".getBytes(StandardCharsets.UTF_8));
    }

    private static final Response NO_CONTENT = new Response(204, "application/json; charset=utf-8", new byte[0]);

    private Response route(String method, String path, String query, byte[] body) throws IOException {
        if ("GET".equals(method)) {
            if ("/".equals(path) || "".equals(path)) return ok(rootJson());
            if ("/status".equals(path)) {
                JsonObject status = new JsonObject();
                status.addProperty("user.count", characterCount());
                status.addProperty("token.count", 0);
                status.addProperty("pendingAuthentication.count", 0);
                return ok(status.toString());
            }
            if (path.startsWith("/textures/")) {
                String hash = path.substring("/textures/".length());
                if (!hash.matches("[a-f0-9]{64}")) return notFound();
                byte[] texture;
                synchronized (this) { texture = mTextures.get(hash); }
                if (texture == null) return notFound();
                return new Response(200, "image/png", texture);
            }
            if (path.startsWith("/sessionserver/session/minecraft/hasJoined")) {
                String username = queryParam(query, "username");
                Character character = username == null ? null : byName(username);
                return character == null ? NO_CONTENT : ok(completeProfile(character));
            }
            if (path.startsWith("/sessionserver/session/minecraft/profile/")) {
                String uuid = path.substring("/sessionserver/session/minecraft/profile/".length());
                if (!uuid.matches("[a-f0-9]{32}")) return notFound();
                Character character = byUuid(uuid);
                return character == null ? NO_CONTENT : ok(completeProfile(character));
            }
        } else if ("POST".equals(method)) {
            if ("/sessionserver/session/minecraft/join".equals(path)) return NO_CONTENT;
            if ("/api/profiles/minecraft".equals(path)) {
                String payload = new String(body, StandardCharsets.UTF_8);
                JsonArray names = com.google.gson.JsonParser.parseString(payload).getAsJsonArray();
                JsonArray result = new JsonArray();
                for (int i = 0; i < names.size() && i < 64; i++) {
                    Character character = byName(names.get(i).getAsString());
                    if (character == null) continue;
                    JsonObject simple = new JsonObject();
                    simple.addProperty("id", character.compactUuid);
                    simple.addProperty("name", character.name);
                    result.add(simple);
                }
                return ok(result.toString());
            }
        }
        return null;
    }

    private synchronized Character byName(String name) {
        return mCharactersByName.get(name.toLowerCase(Locale.ROOT));
    }

    private synchronized Character byUuid(String compactUuid) {
        return mCharactersByUuid.get(compactUuid.toLowerCase(Locale.ROOT));
    }

    private static String queryParam(String query, String name) {
        for (String pair : query.split("&")) {
            int eq = pair.indexOf('=');
            if (eq < 0) continue;
            if (URLDecoder.decode(pair.substring(0, eq), StandardCharsets.UTF_8).equals(name))
                return URLDecoder.decode(pair.substring(eq + 1), StandardCharsets.UTF_8);
        }
        return null;
    }

    /** Yggdrasil API root metadata; signaturePublickey lets authlib-injector trust our signatures. */
    private String rootJson() {
        JsonObject meta = new JsonObject();
        meta.addProperty("serverName", "Orbit Launcher");
        meta.addProperty("implementationName", "Orbit Launcher");
        meta.addProperty("implementationVersion", "1.0");
        meta.addProperty("feature.non_email_login", true);
        JsonObject root = new JsonObject();
        root.addProperty("signaturePublickey", pemPublicKey());
        JsonArray skinDomains = new JsonArray();
        skinDomains.add("127.0.0.1");
        skinDomains.add("localhost");
        root.add("skinDomains", skinDomains);
        root.add("meta", meta);
        return root.toString();
    }

    /** Signed, base64 texture property, exactly the shape Minecraft's authlib expects. */
    private String completeProfile(Character character) {
        JsonObject textures = new JsonObject();
        if (character.skin != null) {
            JsonObject skinEntry = new JsonObject();
            skinEntry.addProperty("url", url() + "/textures/" + skinHash(character.skin));
            if (character.slim) {
                JsonObject metadata = new JsonObject();
                metadata.addProperty("model", "slim");
                skinEntry.add("metadata", metadata);
            }
            textures.add("SKIN", skinEntry);
        }
        JsonObject payload = new JsonObject();
        payload.addProperty("timestamp", System.currentTimeMillis());
        payload.addProperty("profileId", character.compactUuid);
        payload.addProperty("profileName", character.name);
        payload.add("textures", textures);
        String value = Base64.getEncoder().encodeToString(payload.toString().getBytes(StandardCharsets.UTF_8));

        JsonObject property = new JsonObject();
        property.addProperty("name", "textures");
        property.addProperty("value", value);
        property.addProperty("signature", sign(value));
        JsonArray properties = new JsonArray();
        properties.add(property);

        JsonObject profile = new JsonObject();
        profile.addProperty("id", character.compactUuid);
        profile.addProperty("name", character.name);
        profile.add("properties", properties);
        return profile.toString();
    }

    private String sign(String data) {
        try {
            Signature signature = Signature.getInstance("SHA1withRSA");
            signature.initSign(mKeyPair.getPrivate(), new SecureRandom());
            signature.update(data.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(signature.sign());
        } catch (Exception e) {
            throw new IllegalStateException("Cannot sign the texture property", e);
        }
    }

    /** PEM SubjectPublicKeyInfo block, the format authlib-injector accepts. */
    private String pemPublicKey() {
        java.security.PublicKey key = mKeyPair.getPublic();
        String encoded = Base64.getMimeEncoder(76, new byte[]{'\n'}).encodeToString(key.getEncoded());
        return "-----BEGIN PUBLIC KEY-----\n" + encoded + "\n-----END PUBLIC KEY-----";
    }
}
