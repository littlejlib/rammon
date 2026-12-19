package littlejlib.rammon.pc;

import littlejlib.rammon.journal.GpuAdapter;

import java.util.List;
import java.util.Locale;

/// The names of the graphics cards: in full, in three letters, and for programs.
public final class Cards {

    public static String brand(GpuAdapter a) {
        return switch (a.vendor()) {
            case GpuAdapter.NVIDIA -> "NVIDIA";
            case GpuAdapter.AMD -> "AMD";
            case GpuAdapter.INTEL -> "Intel";
            default -> a.name();
        };
    }

    public static String letters(String brand) { return brand.equals("NVIDIA") ? "NVD" : brand.equals("Intel") ? "INT" : brand; }

    /// `nvidia`, `amd`; a second card of the same make is `nvidia2`.
    public static String id(List<GpuAdapter> all, int at) {
        var brand = brand(all.get(at));
        var before = all.subList(0, at).stream().filter(a -> brand(a).equals(brand)).count();
        return brand.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-") + (before == 0 ? "" : before + 1);
    }
}
