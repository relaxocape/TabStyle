package dev.tabstyle.common;

/** What each version part offers to the shared code. Implemented by the class named Start in each version package. */
public interface Entry extends Runnable {
    /** Starts the mod: key, command and hooks. */
    @Override
    void run();

    /** A new menu screen that returns to the given screen when closed. */
    Object menuScreen(Object parent);
}
