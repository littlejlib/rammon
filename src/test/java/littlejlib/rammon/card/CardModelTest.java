package littlejlib.rammon.card;

import littlejlib.rammon.MemoryStats;
import littlejlib.rammon.journal.*;
import org.junit.jupiter.api.Test;

import java.util.*;

import static littlejlib.rammon.card.Level.*;
import static org.junit.jupiter.api.Assertions.*;

class CardModelTest {

    static final long GB = 1L << 30;
    static final String C = System.getenv().getOrDefault("SystemDrive", "C:");
    static final GpuAdapter BUILT_IN = new GpuAdapter("a", "Built-in", GpuAdapter.AMD, 0, new GpuSensors(74, -1, -1, -1, -1, 0, GB / 2, GB / 8)),
        CARD = new GpuAdapter("n", "Card", GpuAdapter.NVIDIA, 0, new GpuSensors(71, 9000, 200, 2100, 102, 1, 6 * GB, 57 * GB / 10));

    static MemoryStats ram(int used) { return new MemoryStats(100 * GB, (100 - used) * GB, GB, GB, GB, GB); }

    static Vitals vitals(Thermal t, int cpuTenths, long diskFree, GpuAdapter... cards) {
        var percent = new LinkedHashMap<String, Double>();
        for (var c : cards) percent.put(c.luid(), 13.4);
        var volumes = diskFree < 0 ? List.<Volume>of() : List.of(new Volume(C, diskFree * GB, 100 * GB), new Volume("Z:", GB, 100 * GB));
        return new Vitals(new Sensors(cpuTenths, 100, -1, 2000, 3200, List.of(), volumes, t), new GpuUse(List.of(cards), percent, List.of()), 4);
    }

    static Thermal at(int cpu, int disk) { return new Thermal(cpu, 55, 100, disk, 9000, 3900, false, false); }

    @Test void oneRowPerPairWithLoadFreeAndHeat() {
        var rows = CardModel.of(ram(77), vitals(at(75, 71), 810, 18, BUILT_IN, CARD)).rows();
        assertEquals(List.of("PC", "AMD", "NVD", "DSK"), rows.stream().map(Row::name).toList());
        assertEquals(List.of(81, 13, 13, 4), rows.stream().map(Row::load).toList());
        assertEquals(List.of(77, 75, 5, 82), rows.stream().map(Row::usedPercent).toList(), "used in percent");
        assertEquals(List.of("23.00", "0.13", "5.70", "18"), rows.stream().map(Row::free).toList(), "free in GB");
        assertEquals(List.of(75, 74, 71, 71), rows.stream().map(Row::celsius).toList());
    }

    @Test void whatIsNotThereIsNotShown() {
        var bare = CardModel.of(ram(40), vitals(Thermal.NONE, 100, -1));
        assertEquals(List.of("PC"), bare.rows().stream().map(Row::name).toList());
        assertEquals(-1, bare.rows().getFirst().celsius());
        assertTrue(bare.height() < CardModel.of(ram(40), vitals(at(61, 52), 100, 50, CARD)).height());
        assertEquals("GPU", CardModel.of(ram(40), vitals(at(61, -1), 100, 50, CARD)).rows().get(1).name(), "a single card needs no brand");
    }

    @Test void everyFigureHasItsOwnLevelSoSeveralStandOutAtOnce() {
        var tight = new GpuAdapter("n", "Card", GpuAdapter.NVIDIA, 0, new GpuSensors(84, 9000, 200, 2100, 102, 1, 100 * GB, 2 * GB));
        var rows = CardModel.of(ram(93), vitals(at(91, 81), 999, 4, BUILT_IN, tight)).rows();
        assertEquals(List.of(TOO_MUCH, FINE, TOO_MUCH, TOO_MUCH), rows.stream().map(Row::heat).toList(), "each part by its own temperature");
        assertEquals(List.of(TOO_MUCH, PLAIN, TOO_MUCH, TOO_MUCH), rows.stream().map(Row::memory).toList(), "built-in graphics borrow RAM, so theirs never warns");
        var calm = CardModel.of(ram(58), vitals(at(61, 48), 220, 36, BUILT_IN, CARD)).rows();
        assertEquals(List.of(FINE, PLAIN, FINE, FINE), calm.stream().map(Row::memory).toList());
    }

    @Test void memoryKeepsTwoDecimalsADiskWholeGigabytes() {
        assertEquals("0.07", CardModel.gb(GB * 7 / 100));
        assertEquals("15.40", CardModel.gb(GB * 154 / 10));
        assertEquals("55", CardModel.wholeGb(GB * 5492 / 100));
        assertEquals("1863", CardModel.wholeGb(1863 * GB));
    }
}
