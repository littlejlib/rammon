package littlejlib.rammon.journal;

import java.util.List;

/// CPU, GPU and disk readings at one moment. Percentages are tenths of a percent of the whole machine; -1 means unknown.
public record Sensors(int cpu, int gpu, int gpuTempC, int mhz, int maxMhz, List<AppLoad> busy, List<Volume> volumes) {

    public static final Sensors NONE = new Sensors(-1, -1, -1, -1, -1, List.of(), List.of());

    public boolean known() { return cpu >= 0; }

    static String percent(int tenths) { return String.format(java.util.Locale.ROOT, "%.0f%%", tenths / 10.0); }
}
