package dev.tabstyle.common;

import java.util.UUID;
import java.util.function.BiConsumer;

/**
 * What the shared code needs from the Minecraft version it runs on. Each supported version brings one implementation,
 * and only the one that fits the running game is ever loaded.
 */
public interface Platform {
    /** The name of the logged in account. */
    String username();

    /** The id of the logged in account. */
    UUID accountId();

    /** The address of the server as the player typed it, {@link Config#SINGLEPLAYER}, or null outside of any world. */
    String server();

    /** The login of this account. Only ever sent to Mojang, see {@link Online}. */
    String accessToken();

    /** The account's keys for signed chat if the game has them already, or null. May wait, so never call it from the game's thread. */
    default ChatKeys chatKeys() throws Exception {
        return null;
    }

    /** Hands over the id and name of everyone in the tab list. */
    void players(BiConsumer<UUID, String> to);

    /** Puts the lines that are already in the chat through the styling again. */
    void refreshChat();

    TextMetrics metrics();

    /** The normal button click. Purely cosmetic, so any problem just means silence. */
    void clickSound();

    String clipboard();

    void setClipboard(String text);

    /** The game's language code, such as "en_us" or "de_de". */
    String language();
}
