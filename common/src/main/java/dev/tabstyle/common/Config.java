package dev.tabstyle.common;

import dev.tabstyle.core.NameStyle;
import dev.tabstyle.core.StyleCodec;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** The saved settings. Lives in config/tabstyle.json. */
public final class Config {
    public static final int MAX_LOOKS = 48;
    public static final int MAX_FRIENDS = 64;
    public static final int MAX_RECENT = 8;
    public static final String SINGLEPLAYER = "singleplayer";

    public static final class Look {
        public String name = "";
        public NameStyle style = new NameStyle();
    }

    /** A design that is only used on one server. Switched off it stays here, so switching it on again brings it back. */
    public static final class ServerLook {
        public String address = "";
        public boolean active = true;
        public NameStyle style = new NameStyle();
    }

    /** What belongs to one Minecraft account. Everything else in the settings is shared by all accounts. */
    public static final class Account {
        public String id = "";
        public NameStyle style = new NameStyle();
        public List<ServerLook> servers = new ArrayList<>();
        /** The design the online service has for this account, as JSON. Empty when it has none. */
        public String shared = "";
    }

    public static final class Friend {
        public String name = "";
        public NameStyle style = new NameStyle();
    }

    public boolean enabled = true;
    /** Keep ranks, clan tags and other text the server puts around the name. */
    public boolean keepServerText = true;
    /** Also restyle the name inside entries that are not the real player entry, such as custom tab lists. */
    public boolean findInCustomLists = true;
    /** Show the design above the own head too, which Minecraft normally leaves empty. */
    public boolean nameTag = true;
    /** Show designs in chat messages. */
    public boolean chat = true;
    public boolean reduceMotion = false;
    /** See the looks of other TabStyle players and show them the own one. One switch for both directions. */
    public boolean online = false;
    /** The menu asks once whether to turn that on, since it sends data to the online service. */
    public boolean onlineAsked = false;
    /** What "Surprise me" leaves alone. */
    public boolean lockColors;
    public boolean lockLetters;
    public boolean lockBackground;
    public boolean lockEffects;
    public List<Account> accounts = new ArrayList<>();
    public List<Look> looks = new ArrayList<>();
    public List<Friend> friends = new ArrayList<>();
    public List<Integer> recentColors = new ArrayList<>();
    /** The one design of TabStyle 1.2 and older. The first account that starts the game takes it over. */
    private NameStyle style;

    private transient Account account = new Account();
    private transient UUID accountId;
    private transient ServerLook serverLook;
    private transient String server;
    private transient String serverAsTyped;

    private static Config instance = new Config();
    private static int stamp;

    public static Config get() {
        return instance;
    }

    /** A number that changes whenever a design or setting may have changed. */
    public static int stamp() {
        return stamp;
    }

    public static void touch() {
        stamp++;
    }

    // ---- which design is in use ---------------------------------------------------------------------------------

    /** The design in use right now: the one for this server if there is one, otherwise the account's. */
    public NameStyle style() {
        return serverLook != null && serverLook.active ? serverLook.style : account.style;
    }

    public void setStyle(NameStyle style) {
        if (serverLook != null && serverLook.active) {
            serverLook.style = style;
        } else {
            account.style = style;
        }
        touch();
    }

    public Account account() {
        return account;
    }

    /** The server being played on in a tidy form, or null. */
    public String server() {
        return server;
    }

    public boolean hasServerLook() {
        return serverLook != null && serverLook.active;
    }

    /** Gives this server a design of its own, starting from the current one, or goes back to the usual design. */
    public void setServerLook(boolean own) {
        if (server == null || own == hasServerLook()) {
            return;
        }
        if (serverLook == null) {
            serverLook = new ServerLook();
            serverLook.address = server;
            serverLook.style = account.style.copy();
            account.servers.add(serverLook);
        }
        serverLook.active = own;
        touch();
    }

    public void removeServerLook(ServerLook look) {
        account.servers.remove(look);
        if (look == serverLook) {
            serverLook = null;
        }
        touch();
    }

    /**
     * Notices a changed account or server. Called for every name that is drawn, so nothing happens as long as both
     * stay the same.
     */
    public static void refresh() {
        Platform platform = TabStyle.platform();
        if (platform == null) {
            return;
        }
        Online.deliver();
        Config c = instance;
        UUID id = platform.accountId();
        String typed = platform.server();
        boolean otherAccount = id != null && !id.equals(c.accountId);
        if (otherAccount) {
            c.accountId = id;
            c.account = c.accountFor(id.toString());
        }
        if (otherAccount || (typed == null ? c.serverAsTyped != null : !typed.equals(c.serverAsTyped))) {
            c.serverAsTyped = typed;
            c.server = tidy(typed);
            c.serverLook = null;
            for (ServerLook look : c.account.servers) {
                if (look.address.equals(c.server)) {
                    c.serverLook = look;
                }
            }
            touch();
        }
        if (otherAccount) {
            Online.sync();
        }
    }

    private Account accountFor(String id) {
        for (Account known : accounts) {
            if (known.id.equals(id)) {
                return known;
            }
        }
        Account fresh = new Account();
        fresh.id = id;
        if (style != null) {
            fresh.style = style;
            style = null;
        } else if (!accounts.isEmpty()) {
            // Another account starts with the same design, but never with the first one's name.
            fresh.style = accounts.get(0).style.copy();
            fresh.style.nickname = "";
        }
        accounts.add(fresh);
        return fresh;
    }

    /** "MC.Hypixel.net:25565" and "hypixel.net" are the same place. */
    static String tidy(String address) {
        if (address == null) {
            return null;
        }
        String s = address.trim().toLowerCase(Locale.ROOT);
        if (s.endsWith(":25565")) {
            s = s.substring(0, s.length() - 6);
        }
        if (s.endsWith(".")) {
            s = s.substring(0, s.length() - 1);
        }
        for (String front : new String[]{"mc.", "play.", "www."}) {
            if (s.startsWith(front) && s.indexOf('.', front.length()) > 0) {
                s = s.substring(front.length());
                break;
            }
        }
        return s.isEmpty() ? null : s;
    }

    public Friend friend(String name) {
        for (Friend f : friends) {
            if (f.name.equalsIgnoreCase(name)) {
                return f;
            }
        }
        return null;
    }

    // ---- file ---------------------------------------------------------------------------------------------------

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("tabstyle.json");
    }

    public static void load() {
        Path file = path();
        if (!Files.exists(file)) {
            return;
        }
        try {
            Config read = StyleCodec.GSON.fromJson(new String(Files.readAllBytes(file), StandardCharsets.UTF_8), Config.class);
            if (read != null) {
                instance = read.sanitize();
            }
        } catch (IOException | RuntimeException e) {
            Log.warn("Could not read " + file + ", starting with default settings", e);
            try {
                Files.move(file, file.resolveSibling("tabstyle.broken.json"), StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException ignored) {
                // The default settings still work; the old file is simply overwritten on the next save.
            }
        }
    }

    private static NameStyle clean(NameStyle style) {
        return (style == null ? new NameStyle() : style).sanitize();
    }

    private Config sanitize() {
        style = style == null ? null : style.sanitize();

        List<Account> cleanAccounts = new ArrayList<>();
        if (accounts != null) {
            for (Account a : accounts) {
                if (a == null || a.id == null) {
                    continue;
                }
                a.style = clean(a.style);
                a.shared = a.shared == null ? "" : a.shared;
                List<ServerLook> cleanServers = new ArrayList<>();
                if (a.servers != null) {
                    for (ServerLook s : a.servers) {
                        if (s != null && s.address != null && !s.address.isEmpty()) {
                            s.style = clean(s.style);
                            cleanServers.add(s);
                        }
                    }
                }
                a.servers = cleanServers;
                cleanAccounts.add(a);
            }
        }
        accounts = cleanAccounts;

        List<Look> cleanLooks = new ArrayList<>();
        if (looks != null) {
            for (Look look : looks) {
                if (look != null && look.style != null && cleanLooks.size() < MAX_LOOKS) {
                    look.name = NameStyle.clean(look.name, 24);
                    look.style.sanitize();
                    cleanLooks.add(look);
                }
            }
        }
        looks = cleanLooks;

        List<Friend> cleanFriends = new ArrayList<>();
        if (friends != null) {
            for (Friend f : friends) {
                if (f != null && StyleCodec.isUsername(f.name) && cleanFriends.size() < MAX_FRIENDS) {
                    f.style = clean(f.style);
                    cleanFriends.add(f);
                }
            }
        }
        friends = cleanFriends;

        List<Integer> cleanColors = new ArrayList<>();
        if (recentColors != null) {
            for (Integer c : recentColors) {
                if (c != null && cleanColors.size() < MAX_RECENT) {
                    cleanColors.add(c & 0xFFFFFF);
                }
            }
        }
        recentColors = cleanColors;
        return this;
    }

    public void save() {
        Path file = path();
        Path temp = file.resolveSibling("tabstyle.json.tmp");
        try {
            Files.createDirectories(file.getParent());
            Files.write(temp, StyleCodec.GSON.toJson(this).getBytes(StandardCharsets.UTF_8));
            try {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            Log.error("Could not save " + file, e);
        }
    }

    public void rememberColor(int rgb) {
        recentColors.remove(Integer.valueOf(rgb));
        recentColors.add(0, rgb);
        while (recentColors.size() > MAX_RECENT) {
            recentColors.remove(recentColors.size() - 1);
        }
    }
}
