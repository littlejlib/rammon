package littlejlib.rammon.pc;

import java.util.Locale;

/// How a figure is counted and written: in a list (the heading names the unit, nothing for almost nothing) and in a map or a sentence (with the unit).
public enum Unit {

    PERCENT(0.05, "%"), MEMORY(Unit.GB / 200.0, "GB"), SPACE(Unit.GB / 20.0, "GB"), RATE(Unit.MB / 20.0, "MB/s");

    static final long GB = 1L << 30, MB = 1L << 20;

    final double least;
    public final String word;

    Unit(double least, String word) {
        this.least = least;
        this.word = word;
    }

    public boolean shows(double v) { return v >= least; }

    /// A map counts in whole numbers: bytes, or hundredths of a percent.
    public long count(double v) { return this == PERCENT ? Math.round(v * 100) : Math.round(v); }

    public String cell(double v) {
        if (!shows(v)) return "";
        return switch (this) {
            case PERCENT -> text("%.1f", v);
            case MEMORY -> text("%.2f", v / GB);
            case SPACE -> text(v < 10 * GB ? "%.1f" : "%.0f", v / GB);
            case RATE -> text("%.1f", v / MB);
        };
    }

    /// `counted` as `count` gives it.
    public String amount(long counted) {
        return switch (this) {
            case PERCENT -> text("%.1f%%", counted / 100.0);
            case MEMORY -> counted < GB / 100 ? megabytes(counted) : text("%.2f GB", counted / (double) GB);
            case SPACE -> counted < GB ? megabytes(counted) : text(counted < 10 * GB ? "%.1f GB" : "%.0f GB", counted / (double) GB);
            case RATE -> counted < MB / 10 ? text("%.0f KB/s", counted / 1024.0) : text("%.1f MB/s", counted / (double) MB);
        };
    }

    static String megabytes(long bytes) { return text("%.0f MB", bytes / (double) MB); }

    static String text(String format, double v) { return String.format(Locale.ROOT, format, v); }
}
