package littlejlib.rammon.pc;

import littlejlib.rammon.journal.*;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class FiguresTest {

    static final long GB = 1L << 30;

    static ProcessInfo p(long pid, String name) { return new ProcessInfo(pid, 1, name, 5 * GB, 0, 2 * GB, 0, Instant.EPOCH); }

    static CpuReading at(long idle, long userAll, Map<Long, Long> user) {
        return new CpuReading(0, 8, List.of(p(10, "model-server.exe"), p(20, "editor.exe")), user, Map.of(10L, 0L, 20L, 0L), idle, idle, userAll, 0, 0, 2000, 3200, 3200);
    }

    @Test void everyFigureOfAProcessInTheOrderOfTheColumns() {
        var nv = new GpuAdapter("N", "Card", GpuAdapter.NVIDIA, 6 * GB, GpuSensors.UNKNOWN);
        var amd = new GpuAdapter("A", "Built-in", GpuAdapter.AMD, GB / 2, GpuSensors.UNKNOWN);
        var engines = List.of(new GpuEngine(10, "N", "3D", 30), new GpuEngine(10, "N", "3D", 10), new GpuEngine(10, "N", "Copy", 5), new GpuEngine(20, "A", "3D", 12));
        var cards = List.of(amd, nv);
        var v = Figures.values(at(0, 0, Map.of(10L, 0L, 20L, 0L)), at(600, 400, Map.of(10L, 200L, 20L, 50L)), Map.of(10L, 7.0), cards, engines,
            Map.of(10L, Map.of("N", 3 * GB), 20L, Map.of("A", GB / 4)), Map.of(10L, Map.of("N", GB / 8)), Map.of(10L, new long[] {100, 0}, 20L, new long[2]),
            Map.of(10L, new long[] {1100, 400}), 2);
        assertEquals(List.of("cpu", "kernel", "minute", "ram", "committed", "amd.load", "amd.memory", "nvidia.load", "nvidia.memory", "borrowed", "disk.load", "read", "write", "amd.borrowed", "nvidia.borrowed"),
            Figures.columns(cards).stream().map(Column::id).toList());
        assertArrayEquals(new double[] {20, 0, 7, 2 * GB, 5 * GB, 0, 0, 40, 3 * GB, GB / 8.0, 700, 500, 200, 0, GB / 8.0}, v.get(10L), 1e-9, "the busiest engine type counts, rates are per second");
        assertEquals(0, v.get(20L)[10], "a process that has ended its traffic, or is new, has none");
    }

    @Test void aSecondCardOfTheSameMakeHasItsOwnName() {
        var a = new GpuAdapter("1", "x", GpuAdapter.NVIDIA, 0, GpuSensors.UNKNOWN);
        assertEquals(List.of("nvidia", "nvidia2"), List.of(Cards.id(List.of(a, a), 0), Cards.id(List.of(a, a), 1)));
    }

    @Test void figuresAreWrittenShortInAListAndWithTheirUnitInASentence() {
        assertEquals("", Unit.PERCENT.cell(0.04), "nothing is left blank, not written as zero");
        assertEquals("", Unit.MEMORY.cell(4 << 20));
        assertEquals("3.00", Unit.MEMORY.cell(3.0 * GB));
        assertEquals("35.0%", Unit.PERCENT.amount(Unit.PERCENT.count(35)));
        assertEquals("4 MB", Unit.MEMORY.amount(4 << 20));
        assertEquals("188 GB", Unit.SPACE.amount(188 * GB));
        assertEquals("90 KB/s", Unit.RATE.amount(90 * 1024));
    }
}
