package dev.buildwithbanerjee.arsenal.util;

/**
 * Formats durations such as "29m 41s" or "4.2s".
 */
public final class TimeUtil {

    private TimeUtil() {
    }

    public static String format(long millis) {
        if (millis <= 0) {
            return "0s";
        }
        if (millis < 10_000) {
            return String.format(java.util.Locale.ROOT, "%.1fs", millis / 1000.0);
        }
        long totalSeconds = millis / 1000;
        long hours = totalSeconds / 3600;
        long minutes = (totalSeconds % 3600) / 60;
        long seconds = totalSeconds % 60;
        StringBuilder sb = new StringBuilder();
        if (hours > 0) {
            sb.append(hours).append("h ");
        }
        if (minutes > 0 || hours > 0) {
            sb.append(minutes).append("m ");
        }
        sb.append(seconds).append("s");
        return sb.toString().trim();
    }
}
