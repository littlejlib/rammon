package littlejlib.rammon.fx;

import littlejlib.rammon.card.Level;
import littlejlib.rammon.cli.PcCmd;
import littlejlib.rammon.pc.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

import java.io.*;
import java.nio.file.Path;
import java.util.*;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.*;

/// The whole PC put together, and what the command line says about it.
class SketchPcTest {

    @TempDir Path dir;

    Pc pc(String set) throws IOException { try (var s = new SketchPc(set, dir)) { return s.read(); } }

    String run(Pc pc, int expected, String verb, boolean json, String... rest) {
        var out = new ByteArrayOutputStream();
        var was = System.out;
        System.setOut(new PrintStream(out, true, UTF_8));
        try { assertEquals(expected, PcCmd.run(verb, new ArrayList<>(List.of(rest)), -1, json, () -> pc)); } finally { System.setOut(was); }
        return out.toString(UTF_8);
    }

    @Test void thePairsWithTheirLevels() throws IOException {
        var pc = pc("trouble");
        assertEquals(List.of("PC", "AMD", "NVIDIA", "Disk C:"), pc.pairs().stream().map(Pair::name).toList());
        assertEquals(Level.TOO_MUCH, pc.meter("ram").level());
        assertEquals(Level.PLAIN, pc.meter("amd.memory").level(), "a built-in card borrows RAM, so a full one is no alarm");
        assertEquals("Windows interrupts", pc.meter("cpu").parts().stream().filter(n -> n.kind() == littlejlib.rammon.picture.Kind.WINDOWS).findFirst().orElseThrow().label());
        assertEquals(0.78, pc("normal").meter("nvidia.memory").filled(), 0.001);
        assertEquals(1 - .86 / 15.4, pc("normal").meter("ram").filled(), 0.001, "cached files fill RAM too");
    }

    @Test void namesPeopleAndAgentsUse() throws IOException {
        var pc = pc("normal");
        for (var e : Map.of("memory", "ram", "gpu", "nvidia.memory", "gpu load", "nvidia.load", "AMD", "amd.memory", "disk", "disk.space", "io", "disk.load", "processor", "cpu").entrySet())
            assertEquals(e.getValue(), Names.meter(pc, e.getKey()).orElseThrow().id(), e.getKey());
        assertTrue(Names.meter(pc, "fan").isEmpty());
    }

    @Test void allFocusAndAppAsText() throws IOException {
        var pc = pc("trouble");
        var all = run(pc, 0, "all", false);
        assertTrue(all.startsWith("Heavy work: processor no, graphics no (RAM is 93% full; the processor is at 91 C)"), all);
        assertTrue(all.contains("RAM 93%, 1.08 GB free, TOO MUCH: browser 4.48 GB, Windows 3.10 GB"), all);
        assertTrue(run(pc, 0, "focus", false, "gpu").contains("4.02 GB  model-server"));
        assertTrue(run(pc, 0, "app", false, "java").startsWith("java-build, 6 processes"), "a part of a name is enough when only one app has it");
        run(pc, 2, "focus", false, "fan");
        run(pc, 3, "app", false, "nothing-like-it");
        run(pc, 3, "app", false, "er");
    }

    @Test void jsonNamesItsUnits() throws IOException {
        var pc = pc("normal");
        var all = run(pc, 0, "all", true);
        assertTrue(all.contains("\"heavyWork\":{\"processor\":\"careful\""), all);
        assertTrue(all.contains("\"nvidiaMemoryBytes\":4316") && all.contains("\"cpuPercent\":20.9") && all.contains("\"diskLoadBytesPerSecond\":"), all);
        assertTrue(run(pc, 0, "app", true, "browser").contains("\"processList\":[{\"pid\":2140"));
        assertTrue(run(pc, 0, "focus", true, "space").contains("\"scannedAt\":\"20"));
    }
}
