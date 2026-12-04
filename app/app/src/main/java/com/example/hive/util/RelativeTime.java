package com.example.hive.util;

/** Formate les horodatages du contrat en français, sans apostrophe sur « il y a ». */
public final class RelativeTime {

    private RelativeTime() { }

    public static String format(long publishedAt) {
        long minutes = Math.max(0, (System.currentTimeMillis() - publishedAt) / 60_000L);
        if (minutes < 60) {
            return minutes <= 1 ? "il y a 1 min" : "il y a " + minutes + " min";
        }
        long hours = minutes / 60;
        if (hours < 24) {
            return "il y a " + hours + " h";
        }
        long days = hours / 24;
        return days == 1 ? "hier" : "il y a " + days + " j";
    }
}
