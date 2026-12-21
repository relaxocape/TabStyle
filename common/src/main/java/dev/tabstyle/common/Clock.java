package dev.tabstyle.common;

/** Seconds since start. One shared clock keeps the tab list and the menu preview in step. */
public final class Clock {
    private static final long START = System.nanoTime();

    private Clock() {
    }

    public static double now() {
        return (System.nanoTime() - START) / 1.0e9;
    }
}
