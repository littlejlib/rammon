package littlejlib.rammon.journal;

import java.util.Locale;

final class Size {

    static final long MB = 1L << 20, GB = 1L << 30;

    static String of(long bytes) {
        return Math.abs(bytes) >= GB ? String.format(Locale.ROOT, "%.1f GB", bytes / (double) GB) : bytes / MB + " MB";
    }

    static String signed(long bytes) { return (bytes > 0 ? "+" : "") + of(bytes); }
}
