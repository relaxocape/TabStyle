package dev.tabstyle.common;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import dev.tabstyle.core.NameStyle;
import dev.tabstyle.core.StyleCodec;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Instant;
import java.util.Base64;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Trades designs with other TabStyle players. Only does anything after the player switched it on. All network work
 * happens on one background thread, so a slow or missing service is never felt in the game.
 *
 * <p>What is sent: the account's id, name and whole design, and the ids of players in the tab list to ask for theirs.
 * The Minecraft login never leaves for anyone but Mojang. The first part of every address is the version of the service:
 * what a released version of TabStyle asks for has to keep working the same way.
 */
public final class Online {
    public enum State { OFF, WORKING, SHARED, UNREACHABLE, REFUSED }

    /** Another address can be given for testing: -Dtabstyle.service=http://localhost:8787 */
    private static final String SERVICE = System.getProperty("tabstyle.service", "https://tabstyle.relaxocape.workers.dev");
    /** The game itself looks at the same setting. */
    private static final String MOJANG = System.getProperty("minecraft.api.services.host", "https://api.minecraftservices.com");
    private static final int MAX_ANSWER = 512 * 1024;
    private static final int BATCH = 100;
    private static final long FIRST_WAIT = 1_500;
    private static final long WAIT = 15_000;
    private static final long LONGEST_WAIT = 600_000;
    /** How long a design is used before asking whether it changed. */
    private static final long KEEP = 300_000;
    /** The same for players without a design. Shorter, since they may just be setting it up. */
    private static final long KEEP_NOTHING = 120_000;
    private static final long RETRY_UPLOAD = 600_000;

    private static final class Known {
        final String name;
        final String design;
        final NameStyle style;
        final long until;

        Known(String name, String design, NameStyle style, long until) {
            this.name = name;
            this.design = design;
            this.style = style;
            this.until = until;
        }
    }

    /** The service answered, but not with what was asked for. */
    private static final class Refused extends IOException {
        final int status;

        Refused(String host, int status) {
            super(URI.create(host).getHost() + " answered with status " + status);
            this.status = status;
        }
    }

    private static final Gson GSON = new Gson();
    private static final Map<UUID, Known> KNOWN = new ConcurrentHashMap<>();
    private static final Map<UUID, String> WANTED = new ConcurrentHashMap<>();
    private static final AtomicBoolean ASKING = new AtomicBoolean();
    /** Results that have to be written into the settings, which only the game's own thread does. */
    private static final Queue<Runnable> DONE = new ConcurrentLinkedQueue<>();
    private static ScheduledThreadPoolExecutor worker;
    private static volatile State state = State.OFF;
    private static volatile long nextAsk;
    private static long failWait = WAIT;
    private static volatile long nextSync;

    // Only used on the game's thread.
    private static int ticks;
    private static Set<UUID> present = Collections.emptySet();

    // Only used on the background thread.
    private static UUID tokenFor;
    private static String token;
    private static long tokenUntil;

    private Online() {
    }

    public static State state() {
        return state;
    }

    private static synchronized ScheduledThreadPoolExecutor worker() {
        if (worker == null) {
            worker = new ScheduledThreadPoolExecutor(1, task -> {
                Thread thread = new Thread(task, "TabStyle online");
                thread.setDaemon(true);
                return thread;
            });
        }
        return worker;
    }

    /** Called often from the game's thread. */
    static void deliver() {
        Runnable done;
        while ((done = DONE.poll()) != null) {
            done.run();
        }
    }

    // ---- designs of others --------------------------------------------------------------------------------------

    /** Another player's design if it is already here. Only a lookup, since this runs for every name that is drawn. */
    static NameStyle of(UUID id) {
        Known known = id == null || !Config.get().online ? null : KNOWN.get(id);
        return known == null ? null : known.style;
    }

    /**
     * Called on every game tick. Once a second it asks for the designs of players who just joined, and for those that
     * have been kept for a few minutes, so that changes by others show up.
     */
    public static void tick() {
        Platform platform = TabStyle.platform();
        if (++ticks % 20 != 0 || platform == null || !Config.get().online) {
            return;
        }
        long now = System.currentTimeMillis();
        if ((state == State.UNREACHABLE || state == State.REFUSED) && now > nextSync) {
            sync();
        }
        UUID self = platform.accountId();
        Set<UUID> here = new HashSet<>();
        platform.players((id, name) -> {
            // Real accounts have random ids (version 4). Made-up entries and characters of servers do not.
            if (id == null || id.version() != 4 || id.variant() != 2 || id.equals(self)) {
                return;
            }
            Known known = KNOWN.get(id);
            // When a question is on its way anyway, it takes along what runs out soon.
            boolean old = known == null || known.until < now + (ASKING.get() ? KEEP / 4 : 0);
            if ((present.contains(id) && !old) || want(id, name)) {
                here.add(id);
            }
        });
        present = here;
    }

    private static boolean want(UUID id, String name) {
        if (WANTED.size() >= 1000) {
            return false;
        }
        WANTED.put(id, name);
        planAsking();
        return true;
    }

    /** The names and designs that are already here. */
    static void addKnown(List<Names.Wearer> out) {
        if (Config.get().online) {
            for (Known known : KNOWN.values()) {
                if (known.style != null) {
                    out.add(new Names.Wearer(known.name, known.style));
                }
            }
        }
    }

    private static void planAsking() {
        if (ASKING.compareAndSet(false, true)) {
            // A moment for the rest of the tab list to come together, and never more than one question every 15 seconds.
            long wait = Math.max(FIRST_WAIT, nextAsk - System.currentTimeMillis());
            worker().schedule(Online::ask, wait, TimeUnit.MILLISECONDS);
        }
    }

    private static void ask() {
        Map<UUID, String> batch = new HashMap<>();
        try {
            for (Map.Entry<UUID, String> e : WANTED.entrySet()) {
                if (batch.size() < BATCH) {
                    batch.put(e.getKey(), e.getValue());
                }
            }
            if (batch.isEmpty() || !Config.get().online) {
                WANTED.clear();
                return;
            }
            JsonArray ids = new JsonArray();
            for (UUID id : batch.keySet()) {
                ids.add(GSON.toJsonTree(id.toString()));
            }
            JsonObject body = new JsonObject();
            body.add("ids", ids);
            JsonObject answer = send("POST", "/v1/looks/find", body, null);
            JsonObject looks = answer.getAsJsonObject("looks");
            long now = System.currentTimeMillis();
            KNOWN.values().removeIf(k -> k.until < now - KEEP);
            boolean changed = false;
            for (Map.Entry<UUID, String> e : batch.entrySet()) {
                JsonElement found = looks == null ? null : looks.get(e.getKey().toString());
                String design = found != null && found.isJsonObject() ? found.toString() : "";
                Known old = KNOWN.get(e.getKey());
                boolean same = design.equals(old == null ? "" : old.design);
                NameStyle style = design.isEmpty() ? null : same ? old.style : StyleCodec.fromJson(design);
                KNOWN.put(e.getKey(), new Known(e.getValue(), design, style, now + (style == null ? KEEP_NOTHING : KEEP)));
                WANTED.remove(e.getKey());
                changed |= !same;
            }
            if (changed) {
                DONE.add(Online::arrived);
            }
            failWait = WAIT;
            // A full lobby does not fit into one question.
            nextAsk = now + (WANTED.isEmpty() ? WAIT : FIRST_WAIT);
        } catch (IOException | RuntimeException e) {
            Log.debug("Could not ask for designs", e);
            nextAsk = System.currentTimeMillis() + failWait;
            failWait = Math.min(LONGEST_WAIT, failWait * 2);
        } finally {
            ASKING.set(false);
            if (!WANTED.isEmpty() && Config.get().online) {
                planAsking();
            }
        }
    }

    private static void arrived() {
        Config.touch();
        Platform platform = TabStyle.platform();
        if (platform != null && Config.get().chat) {
            platform.refreshChat();
        }
    }

    // ---- the own design -----------------------------------------------------------------------------------------

    /** Brings the service in line with the settings: sends a changed design, or removes it after switching off. */
    public static void sync() {
        Config config = Config.get();
        Config.Account account = config.account();
        Platform platform = TabStyle.platform();
        if (platform == null || account.id.isEmpty()) {
            return;
        }
        if (!config.online) {
            KNOWN.clear();
            WANTED.clear();
            present = Collections.emptySet();
        }
        nextSync = System.currentTimeMillis() + RETRY_UPLOAD;
        // Online shows the usual design. A design made for one server stays a matter of that server.
        String wanted = config.online ? StyleCodec.toJson(account.style) : "";
        if (wanted.equals(account.shared)) {
            state = config.online ? State.SHARED : State.OFF;
            return;
        }
        UUID id = platform.accountId();
        state = config.online ? State.WORKING : State.OFF;
        worker().execute(() -> {
            try {
                upload(platform, id, wanted);
                DONE.add(() -> {
                    account.shared = wanted;
                    Config.get().save();
                });
                state = wanted.isEmpty() ? State.OFF : State.SHARED;
            } catch (Exception | LinkageError e) {
                // Tried again after a while, when the menu closes the next time and when the game starts.
                Log.warn("Could not update the online design: " + e, null);
                state = wanted.isEmpty() ? State.OFF
                        : e instanceof IOException && !(e instanceof Refused) ? State.UNREACHABLE : State.REFUSED;
            }
        });
    }

    private static void upload(Platform platform, UUID id, String design) throws Exception {
        for (int attempt = 0; ; attempt++) {
            if (token == null || !id.equals(tokenFor) || tokenUntil < System.currentTimeMillis()) {
                signIn(platform, id);
            }
            try {
                if (design.isEmpty()) {
                    send("DELETE", "/v1/looks/me", null, token);
                } else {
                    JsonObject body = new JsonObject();
                    body.add("style", GSON.fromJson(design, JsonObject.class));
                    send("PUT", "/v1/looks/me", body, token);
                }
                return;
            } catch (Refused e) {
                token = null;
                if (e.status != 401 || attempt > 0) {
                    throw e;
                }
            }
        }
    }

    /**
     * Proves to the service which account this is, with the key pair that Mojang gives every account for signed chat:
     * Mojang certifies that the public key belongs to the account, and only the account's owner gets the private key to
     * sign with. The login goes to Mojang alone, the private key goes nowhere.
     */
    private static void signIn(Platform platform, UUID id) throws Exception {
        ChatKeys own = null;
        try {
            own = platform.chatKeys();
        } catch (Exception | LinkageError e) {
            Log.debug("The game has no chat keys", e);
        }
        if (own != null && own.expires > System.currentTimeMillis()) {
            try {
                signIn(id, own);
                return;
            } catch (Refused e) {
                Log.debug("The service did not take the game's chat keys", e);
            }
        }
        signIn(id, requestKeys(platform));
    }

    /** The same request the game makes for signed chat. 1.8.9 does not have that yet, and some mods switch it off. */
    private static ChatKeys requestKeys(Platform platform) throws Exception {
        JsonObject pair = send(MOJANG, "POST", "/player/certificates", null, platform.accessToken());
        JsonObject keys = pair.getAsJsonObject("keyPair");
        return new ChatKeys(KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(pem(keys, "privateKey"))),
                pem(keys, "publicKey"), Base64.getDecoder().decode(pair.get("publicKeySignatureV2").getAsString()),
                Instant.parse(pair.get("expiresAt").getAsString()).toEpochMilli());
    }

    private static void signIn(UUID id, ChatKeys keys) throws Exception {
        String nonce = send("POST", "/v1/challenge", new JsonObject(), null).get("nonce").getAsString();
        Signature signature = Signature.getInstance("SHA256withRSA");
        signature.initSign(keys.privateKey);
        signature.update(("tabstyle:" + nonce).getBytes(StandardCharsets.UTF_8));

        JsonObject body = new JsonObject();
        body.addProperty("id", id.toString());
        body.addProperty("expires", keys.expires);
        body.addProperty("key", Base64.getEncoder().encodeToString(keys.publicKey));
        body.addProperty("certificate", Base64.getEncoder().encodeToString(keys.certificate));
        body.addProperty("nonce", nonce);
        body.addProperty("signature", Base64.getEncoder().encodeToString(signature.sign()));
        JsonObject answer = send("POST", "/v1/session", body, null);
        token = answer.get("token").getAsString();
        tokenUntil = System.currentTimeMillis() + answer.get("seconds").getAsLong() * 1000 - 60_000;
        tokenFor = id;
    }

    private static byte[] pem(JsonObject keys, String name) {
        return Base64.getMimeDecoder().decode(keys.get(name).getAsString().replaceAll("-----[^-]+-----", ""));
    }

    // ---- network ------------------------------------------------------------------------------------------------

    private static JsonObject send(String method, String path, JsonObject body, String bearer) throws IOException {
        return send(SERVICE, method, path, body, bearer);
    }

    private static JsonObject send(String host, String method, String path, JsonObject body, String bearer) throws IOException {
        HttpURLConnection http = (HttpURLConnection) new URL(host + path).openConnection();
        http.setRequestMethod(method);
        http.setConnectTimeout(8_000);
        http.setReadTimeout(12_000);
        http.setInstanceFollowRedirects(false);
        http.setRequestProperty("User-Agent", "TabStyle");
        http.setRequestProperty("Accept", "application/json");
        if (bearer != null) {
            http.setRequestProperty("Authorization", "Bearer " + bearer);
        }
        if (body != null || method.equals("POST")) {
            // Also without a body, or Java calls it a web form, which Mojang does not take.
            http.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            http.setDoOutput(true);
            try (OutputStream out = http.getOutputStream()) {
                out.write(body == null ? new byte[0] : GSON.toJson(body).getBytes(StandardCharsets.UTF_8));
            }
        }
        int status = http.getResponseCode();
        if (status == 429 || status >= 500) {
            http.disconnect();
            throw new IOException("The service is busy, status " + status);
        }
        if (status != 200) {
            http.disconnect();
            throw new Refused(host, status);
        }
        try (InputStream in = http.getInputStream()) {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int n;
            while ((n = in.read(buffer)) > 0) {
                bytes.write(buffer, 0, n);
                if (bytes.size() > MAX_ANSWER) {
                    throw new IOException("The answer is too long");
                }
            }
            JsonObject json = GSON.fromJson(new String(bytes.toByteArray(), StandardCharsets.UTF_8), JsonObject.class);
            if (json == null) {
                throw new IOException("The answer is empty");
            }
            return json;
        } catch (JsonParseException e) {
            throw new IOException("The answer is not readable", e);
        }
    }
}
