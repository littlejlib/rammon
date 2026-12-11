package littlejlib.rammon.jvm;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class JvmTest {

    @Test void readsItsOwnCounters() {
        var me = Jvms.read(ProcessHandle.current().pid()).orElseThrow();
        assertFalse(me.gc().isEmpty());
        assertTrue(me.used() > 0 && me.committed() >= me.used() && me.max() >= me.committed());
        assertTrue(me.threads() > 0);
        assertTrue(Jvms.list().stream().anyMatch(j -> j.pid() == me.pid()));
    }

    @Test void notAHsperfdataFileGivesNothing() {
        assertTrue(PerfData.parse(new byte[100]).isEmpty());
        assertTrue(Jvms.read(Long.MAX_VALUE).isEmpty());
    }

    @Test void everyCollectorHasAdvice() {
        for (var gc : new String[]{"G1", "Serial", "Parallel", "ZGC", "Shenandoah"})
            assertFalse(new Jvm(1, "", "", "", gc, 0, 0, 0, 0, 0, 0, 0).advice().isEmpty());
        assertEquals("G1", Jvm.name("GarbageFirst"));
    }
}
