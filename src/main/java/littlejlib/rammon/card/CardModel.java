package littlejlib.rammon.card;

import littlejlib.rammon.MemoryStats;
import littlejlib.rammon.journal.*;

import java.util.*;

import static littlejlib.rammon.card.Level.*;

/// The taskbar card: one row per pair (the PC's processor and RAM, each graphics card and its memory, the system disk and its space),
/// each with load, memory (used in percent, free in GB) and heat. Every figure has its own level, so several can stand out at once. What cannot be read is left out.
public record CardModel(List<Row> rows) {

    static final double GB = 1L << 30;

    public static CardModel of(MemoryStats ram, Vitals v) {
        var s = v.sensors();
        var t = s.thermal();
        var cards = v.graphics().adapters();
        var rows = new ArrayList<Row>();
        rows.add(new Row("PC", s.known() ? Math.round(s.cpu() / 10f) : -1, ram.percent(), gb(ram.available()), Level.of(ram.percent(), Headroom.RAM_CAREFUL, Headroom.RAM_NO),
            t.processorC(), processor(t.processorC())));
        for (var a : cards) {
            var g = a.sensors();
            var used = g.memoryTotal() > 0 && g.memoryFree() >= 0 ? (int) Math.round(100 - 100.0 * g.memoryFree() / g.memoryTotal()) : -1;
            rows.add(new Row(name(a, cards.size()), (int) Math.round(v.graphics().adapterPercent().getOrDefault(a.luid(), 0.0)), used,
                used < 0 ? "" : gb(g.memoryFree()), builtIn(a, t) || used < 0 ? PLAIN : memory(used), a.tempC(), graphics(a, t)));
        }
        s.volumes().stream().filter(Vitals::system).findFirst().ifPresent(d -> {
            var used = (int) Math.round(100 - 100.0 * d.free() / Math.max(1, d.total()));
            rows.add(new Row("DSK", v.diskLoad(), used, wholeGb(d.free()), diskSpace(used), t.diskC(), disk(t.diskC())));
        });
        return new CardModel(List.copyOf(rows));
    }

    static final int CARD_CAREFUL = 90, CARD_FULL = 97, DISK_CAREFUL = 90, DISK_FULL = 95;

    public static Level memory(int used) { return Level.of(used, CARD_CAREFUL, CARD_FULL); }

    public static Level diskSpace(int used) { return Level.of(used, DISK_CAREFUL, DISK_FULL); }

    public static Level disk(int celsius) { return Level.of(celsius, TooHot.DISK, TooHot.DISK + Headroom.DISK_BAND); }

    public static Level processor(int celsius) { return Level.of(celsius, TooHot.CPU - Headroom.WARM, TooHot.CPU); }

    /// Graphics built into the processor sit on its chip, so the processor's limits hold for them; they also borrow RAM when their own memory is used up.
    public static Level graphics(GpuAdapter a, Thermal t) { return builtIn(a, t) ? processor(a.tempC()) : Level.of(a.tempC(), TooHot.GPU - Headroom.WARM, TooHot.GPU); }

    public static boolean builtIn(GpuAdapter a, Thermal t) { return a.vendor() == GpuAdapter.AMD && t.cpuC() >= 0; }

    static String name(GpuAdapter a, int cards) {
        if (cards == 1) return "GPU";
        return switch (a.vendor()) {
            case GpuAdapter.NVIDIA -> "NVD";
            case GpuAdapter.AMD -> "AMD";
            case GpuAdapter.INTEL -> "INT";
            default -> "GPU";
        };
    }

    /// Gigabytes of memory without the unit (the heading says GB), with two decimals, so the half gigabyte of built-in graphics does not read 0.0 too soon.
    static String gb(long bytes) { return String.format(Locale.ROOT, "%.2f", bytes / GB); }

    /// A disk has plenty of gigabytes: whole ones.
    static String wholeGb(long bytes) { return String.format(Locale.ROOT, "%.0f", bytes / GB); }

    /// Height in card units: the heading and the rows.
    public int height() { return (int) Math.ceil(CardPainter.HEAD + rows.size() * CardPainter.ROW + CardPainter.FOOT); }
}
