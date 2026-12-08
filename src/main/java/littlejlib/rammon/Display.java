package littlejlib.rammon;

import java.util.List;
import java.util.Locale;

/// What a tray shows for one reading: the number on the icon and the lines behind it.
/// `full` marks 100%, which does not fit in two digits and shows as 99 on red.
public record Display(String number, boolean full, List<String> lines) {

    static final double GB = 1L << 30;

    public static Display of(MemoryStats s) {
        var p = s.percent();
        return new Display(Integer.toString(Math.min(p, 99)), p >= 100, List.of(
            "RAM " + p + "%: " + gb(s.used()) + " of " + gb(s.total()) + " GB",
            "Committed " + gb(s.committed()) + " of " + gb(s.commitLimit()) + " GB",
            "Kernel pool " + gb(s.pagedPool() + s.nonPagedPool()) + " GB",
            "paged " + gb(s.pagedPool()) + ", non-paged " + gb(s.nonPagedPool())));
    }

    public String tooltip() { return String.join("\n", lines); }

    static String gb(long bytes) { return String.format(Locale.ROOT, "%.1f", bytes / GB); }
}
