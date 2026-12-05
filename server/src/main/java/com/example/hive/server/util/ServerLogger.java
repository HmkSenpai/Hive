package com.example.hive.server.util;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * Journalisation serveur simple et sans données sensibles (aucun mot de passe, jeton ou corps de message).
 */
public final class ServerLogger {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
            .withZone(ZoneId.systemDefault());

    private ServerLogger() {
    }

    public static void info(String component, String message) {
        System.out.println(format("INFO", component, message));
    }

    public static void warn(String component, String message) {
        System.err.println(format("WARN", component, message));
    }

    public static void error(String component, String message, Throwable t) {
        System.err.println(format("ERROR", component, message + (t != null ? " : " + t.getMessage() : "")));
    }

    private static String format(String level, String component, String message) {
        return "[" + FMT.format(Instant.now()) + "] [" + level + "] [" + component + "] " + message;
    }
}
