package dev.tabstyle.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;

/** JSON for the config file, and short share codes for the clipboard. */
public final class StyleCodec {
    public static final String CODE_START = "TABSTYLE1-";
    public static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final Gson COMPACT = new GsonBuilder().disableHtmlEscaping().create();
    private static final String OWNER = "from";
    private static final int MAX_JSON = 16 * 1024;

    private StyleCodec() {
    }

    public static String toJson(NameStyle style) {
        return COMPACT.toJson(style);
    }

    public static NameStyle fromJson(String json) {
        NameStyle style = COMPACT.fromJson(json, NameStyle.class);
        return (style == null ? new NameStyle() : style).sanitize();
    }

    /** A share code. With an owner, whoever pastes it can add that player as a friend without typing the name. */
    public static String toCode(NameStyle style, String owner) {
        JsonObject json = COMPACT.toJsonTree(style).getAsJsonObject();
        if (isUsername(owner)) {
            json.addProperty(OWNER, owner); // older TabStyle versions simply skip it
        }
        return pack(COMPACT.toJson(json));
    }

    public static boolean isUsername(String name) {
        return name != null && name.matches("[A-Za-z0-9_]{1,16}");
    }

    private static String pack(String json) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DeflaterOutputStream out = new DeflaterOutputStream(bytes)) {
            out.write(json.getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return CODE_START + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes.toByteArray());
    }

    private static byte[] readUpTo(java.io.InputStream in, int max) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[4096];
        int n;
        while (out.size() < max && (n = in.read(buffer, 0, Math.min(buffer.length, max - out.size()))) > 0) {
            out.write(buffer, 0, n);
        }
        return out.toByteArray();
    }

    /** Returns null when the text is not a valid share code. Never throws on bad input. */
    public static NameStyle fromCode(String code) {
        try {
            JsonObject json = unpack(code);
            NameStyle style = json == null ? null : COMPACT.fromJson(json, NameStyle.class);
            return style == null ? null : style.sanitize();
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** The player a share code came from, or null when the code does not say. */
    public static String ownerOf(String code) {
        try {
            JsonObject json = unpack(code);
            String owner = json == null || !json.has(OWNER) ? null : json.get(OWNER).getAsString();
            return isUsername(owner) ? owner : null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static JsonObject unpack(String code) {
        if (code == null) {
            return null;
        }
        String s = Text.strip(code);
        if (!s.startsWith(CODE_START) || s.length() > MAX_JSON) {
            return null;
        }
        try (InflaterInputStream in = new InflaterInputStream(
                new ByteArrayInputStream(Base64.getUrlDecoder().decode(s.substring(CODE_START.length()))))) {
            byte[] json = readUpTo(in, MAX_JSON + 1);
            return json.length > MAX_JSON ? null
                    : COMPACT.fromJson(new String(json, StandardCharsets.UTF_8), JsonObject.class);
        } catch (IOException e) {
            return null;
        }
    }
}
