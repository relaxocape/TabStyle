package dev.tabstyle.common;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** Log4j is part of every supported Minecraft version, from 1.8.9 to today. */
public final class Log {
    private static final Logger LOGGER = LogManager.getLogger("TabStyle");

    private Log() {
    }

    public static void info(String message) {
        LOGGER.info(message);
    }

    public static void warn(String message, Throwable error) {
        LOGGER.warn(message, error);
    }

    public static void error(String message, Throwable error) {
        LOGGER.error(message, error);
    }

    public static void debug(String message, Throwable error) {
        LOGGER.debug(message, error);
    }
}
