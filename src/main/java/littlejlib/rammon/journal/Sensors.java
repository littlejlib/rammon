package littlejlib.rammon.journal;

import java.util.List;

/// CPU, GPU and disk readings at one moment. Percentages are tenths of a percent of the whole machine; -1 means unknown.
public record Sensors(int cpu, int gpu, int gpuTempC, int mhz, int maxMhz, List<AppLoad> busy, List<Volume> volumes, Thermal thermal) {

    public Sensors(int cpu, int gpu, int gpuTempC, int mhz, int maxMhz, List<AppLoad> busy, List<Volume> volumes) {
        this(cpu, gpu, gpuTempC, mhz, maxMhz, busy, volumes, Thermal.NONE);
    }

    public static final Sensors NONE = new Sensors(-1, -1, -1, -1, -1, List.of(), List.of());

    static final int BUSY = 200;

    /// Busy, yet even the fastest core stays far below the rated clock while the processor says it is limited:
    /// something other than the work (heat, a power limit, the charger or a power mode) holds it back.
    public boolean heldBack() {
        return thermal.limited() && cpu >= BUSY && thermal.fastestMhz() > 0 && thermal.fastestMhz() < maxMhz * 3 / 4;
    }

    public boolean known() { return cpu >= 0; }

    static String percent(int tenths) { return String.format(java.util.Locale.ROOT, "%.0f%%", tenths / 10.0); }
}
