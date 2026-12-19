package littlejlib.rammon.journal;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GpuUseTest {

    static ProcessInfo proc(long pid, String name) { return new ProcessInfo(pid, 0, name, 0, 0, 0, 0, Instant.EPOCH); }

    @Test void anAppSumsItsProcessesAndNamesItsBusiestEngine() {
        var nv = new GpuAdapter("0x0_0x1", "NV", GpuAdapter.NVIDIA, 0, GpuSensors.temperature(60));
        var engines = List.of(new GpuEngine(10, "0x0_0x1", "3D", 20), new GpuEngine(11, "0x0_0x1", "3D", 15),
            new GpuEngine(11, "0x0_0x1", "Copy", 5), new GpuEngine(12, "0x0_0x1", "VideoDecode", 2));
        var use = GpuUse.of(List.of(nv), engines, List.of(proc(10, "a.exe"), proc(11, "a.exe"), proc(12, "b.exe")));
        assertEquals("a", use.apps().getFirst().name());
        assertEquals(35, use.apps().getFirst().percent(), 1e-9);
        assertEquals("3D", use.apps().getFirst().engine());
        assertEquals("NV", use.apps().getFirst().adapter());
        assertEquals(35, use.adapterPercent().get("0x0_0x1"), 1e-9);
    }
}
