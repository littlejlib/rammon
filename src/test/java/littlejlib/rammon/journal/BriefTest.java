package littlejlib.rammon.journal;

import littlejlib.rammon.MemoryStats;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.*;
import java.time.Instant;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class BriefTest {

    static final long GB = 1L << 30;

    static Vitals vitals(int cpuC, int gpuC) {
        var heat = new Thermal(cpuC, -1, 100, 47, -1, 2900, false, false);
        var card = new GpuAdapter("N", "NVIDIA Card", GpuAdapter.NVIDIA, 6 * GB, new GpuSensors(gpuC, -1, -1, -1, -1, 0, 6 * GB, 2 * GB));
        return new Vitals(new Sensors(620, 640, gpuC, 2900, 3200, List.of(new AppLoad("java-build", 528, 0)), List.of(new Volume("C:", 57 * GB, 476 * GB)), heat),
            new GpuUse(List.of(card), Map.of("N", 64.0), List.of()));
    }

    static final List<ProcessInfo> APPS = List.of(new ProcessInfo(1, 0, "browser.exe", 0, 0, 3 * GB, 0, Instant.EPOCH), new ProcessInfo(2, 0, "editor.exe", 0, 0, GB, 0, Instant.EPOCH));

    @Test void shortWhenThereIsRoom() {
        assertEquals("This PC: room for heavy work. CPU 62% at 60 C, RAM 8.0 of 16.0 GB free, NVIDIA 64% at 50 C with 2.0 of 6.0 GB free, C: 57 GB free.",
            Brief.of(new MemoryStats(16 * GB, 8 * GB, 0, 0, 0, 0), vitals(60, 50), APPS));
    }

    @Test void saysWhyNotAndWhoWhenThereIsNone() {
        var line = Brief.of(new MemoryStats(16 * GB, GB, 0, 0, 0, 0), vitals(91, 50), APPS);
        assertTrue(line.startsWith("This PC: heavy work: processor no, graphics no (RAM is 94% full; the processor is at 91 C). CPU 62% at 91 C"), line);
        assertTrue(line.contains("Most RAM: browser 3.0 GB; most CPU: java-build 53%. Wait with heavy builds"), line);
    }

    @Test void anOldOneIsNotRead(@TempDir Path dir) {
        Brief.write(dir, new MemoryStats(16 * GB, 8 * GB, 0, 0, 0, 0), vitals(60, 50), APPS, 1000);
        assertTrue(Brief.read(dir, 2000, 5000).startsWith("This PC: room"));
        assertEquals("", Brief.read(dir, 9000, 5000));
        Brief.write(dir.resolve("none"), new MemoryStats(16 * GB, 8 * GB, 0, 0, 0, 0), new Vitals(Sensors.NONE, new GpuUse(List.of(), Map.of(), List.of())), APPS, 1000);
        assertFalse(Files.exists(dir.resolve("none")), "nothing is written when the sensors cannot be read");
    }
}
