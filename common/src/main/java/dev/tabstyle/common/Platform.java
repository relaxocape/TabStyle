package dev.tabstyle.common;

/**
 * What the shared code needs from the Minecraft version it runs on. Each supported version brings one implementation,
 * and only the one that fits the running game is ever loaded.
 */
public interface Platform {
    /** The name of the logged in account. */
    String username();

    TextMetrics metrics();

    /** The normal button click. Purely cosmetic, so any problem just means silence. */
    void clickSound();

    String clipboard();

    void setClipboard(String text);

    /** The game's language code, such as "en_us" or "de_de". */
    String language();
}
