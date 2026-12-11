package littlejlib.rammon.journal.win;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PdhGpuNameTest {

    @Test void readsPidAdapterAndEngineType() {
        var e = WinPdhGpu.parse("pid_1234_luid_0x00000000_0x0000d5a9_phys_0_eng_0_engtype_3D", 7.5).orElseThrow();
        assertEquals(1234, e.pid());
        assertEquals("0x00000000_0x0000D5A9", e.luid());
        assertEquals("3D", e.type());
        assertEquals(7.5, e.percent());
    }

    @Test void ignoresNamesItDoesNotKnow() { assertTrue(WinPdhGpu.parse("_Total", 1).isEmpty()); }
}
