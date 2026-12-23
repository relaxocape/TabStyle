package dev.tabstyle.core;

/** Finds a username inside the text a server shows in the tab list. */
public final class NameFinder {
    private NameFinder() {
    }

    /** Index of the name as a whole word, or -1. "Steve" is not found in "Steve2" or "xSteve". */
    public static int find(String text, String name) {
        return find(text, name, 0);
    }

    public static int find(String text, String name, int from) {
        if (name == null || name.isEmpty()) {
            return -1;
        }
        while (true) {
            int at = text.indexOf(name, from);
            if (at < 0) {
                return -1;
            }
            int end = at + name.length();
            if ((at == 0 || !isNameChar(text.charAt(at - 1))) && (end == text.length() || !isNameChar(text.charAt(end)))) {
                return at;
            }
            from = at + 1;
        }
    }

    private static boolean isNameChar(char c) {
        return c == '_' || (c >= '0' && c <= '9') || (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z');
    }
}
