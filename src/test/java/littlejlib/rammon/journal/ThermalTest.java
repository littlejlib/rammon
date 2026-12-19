package littlejlib.rammon.journal;

import littlejlib.rammon.MemoryStats;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static littlejlib.rammon.journal.Headroom.Verdict.*;
import static org.junit.jupiter.api.Assertions.*;

class ThermalTest {

    static final Instant T = Instant.parse("2030-01-10T12:00:00Z");
    static final long GB = 1L << 30;
    static final Thermal COOL = new Thermal(60, 55, 100, 40, 9000, 3900, false, false);

    static Sensors s(int cpuTenths, int gpuC, Thermal t) { return new Sensors(cpuTenths, 100, gpuC, 2000, 3200, List.of(), List.of(), t); }

    static MemoryStats ram(int percentUsed) { return new MemoryStats(100 * GB, (100 - percentUsed) * GB, GB, GB, GB, GB); }

    static List<String> keys(List<Alert> alerts) { return alerts.stream().map(Alert::key).sorted().toList(); }

    @Test void everyHotPartIsRaisedOnlyAfterItsDuration() {
        var heat = new Heat();
        var hot = s(500, 82, new Thermal(93, 70, 70, 80, 9000, 3900, false, true));
        assertTrue(heat.observe(hot, T).isEmpty());
        assertEquals(List.of("cputemp", "disktemp", "gpuslow", "gputemp", "throttle"), keys(heat.observe(hot, T.plusSeconds(180))));
    }

    @Test void heldBackNeedsWorkALimitFlagAndALowClock() {
        assertTrue(s(300, 60, new Thermal(77, 70, 100, 40, 9000, 1980, true, false)).heldBack());
        assertFalse(s(50, 60, new Thermal(77, 70, 100, 40, 9000, 1980, true, false)).heldBack(), "hardly any work");
        assertFalse(s(300, 60, new Thermal(77, 70, 100, 40, 9000, 1980, false, false)).heldBack(), "no limit reported");
        assertFalse(s(300, 60, new Thermal(77, 70, 100, 40, 9000, 3900, true, false)).heldBack(), "fast enough");
        assertFalse(s(300, 60, Thermal.NONE).heldBack());
    }

    @Test void theDieCountsBeforeTheZone() {
        assertEquals(60, COOL.processorC());
        assertEquals(55, new Thermal(-1, 55, 100, -1, -1, -1, false, false).processorC());
    }

    @Test void theThermalPartSurvivesTheJournalLine() {
        var sample = new Sample(T, 1, 1, 1, 1, 1, 1, 5, T, 1, List.of(), s(500, 82, new Thermal(93, 70, 70, 80, 9000, 1980, true, true)));
        assertEquals(sample, SampleLine.read(SampleLine.write(sample)));
    }

    @Test void headroomSaysGoCarefulOrNoWithReasons() {
        assertEquals(new Headroom(GO, GO, List.of()), Headroom.of(ram(50), s(100, 55, COOL)));
        var warmCard = Headroom.of(ram(50), s(100, 74, COOL));
        assertEquals(GO, warmCard.cpuWork());
        assertEquals(CAREFUL, warmCard.gpuWork());
        assertEquals(1, warmCard.reasons().size());
        var full = Headroom.of(ram(95), s(100, 55, COOL));
        assertEquals(NO, full.cpuWork());
        assertEquals(NO, full.gpuWork());
        var hotProcessor = Headroom.of(ram(50), s(100, 55, new Thermal(91, 70, 100, 40, 9000, 3900, false, false)));
        assertEquals(NO, hotProcessor.cpuWork());
        assertEquals(NO, hotProcessor.gpuWork(), "they share the cooling");
        assertEquals(CAREFUL, Headroom.of(ram(50), s(100, -1, Thermal.NONE)).gpuWork(), "blind is never a go");
    }

    @Test void aTemperatureIsAnnouncedAgainAfterAQuietHourOtherAlertsAfterThreeDays(@TempDir Path dir) {
        var alerts = List.of(new Alert("gputemp", Cause.HEAT, "hot", "", ""), new Alert("free:C:", Cause.DISK_LOW, "full", "", ""));
        var state = new AlertState(dir);
        assertEquals(2, state.fresh(alerts, T).size());
        assertEquals(0, state.fresh(alerts, T.plus(Duration.ofMinutes(30))).size());
        assertEquals(List.of("gputemp"), keys(state.fresh(alerts, T.plus(Duration.ofHours(3)))));
    }

    @Test void theAdviceFileCarriesOnlyTemperaturesAndGrowsOld(@TempDir Path dir) {
        HeatAdvice.write(dir, List.of(new Alert("cpu:wsm", Cause.HEAT, "wsm keeps the CPU busy", "", "")), 1000);
        assertEquals("", HeatAdvice.read(dir, 2000, 60_000));
        HeatAdvice.write(dir, List.of(new Alert("gputemp", Cause.HEAT, "The graphics card is at 84 C", "", "")), 1000);
        assertTrue(HeatAdvice.read(dir, 2000, 60_000).startsWith("The graphics card is at 84 C. Avoid heavy builds"));
        assertEquals("", HeatAdvice.read(dir, 70_000, 60_000));
    }

    @Test void driverReasonsInWords() {
        assertEquals("", new GpuSensors(60, 1, 1, 1, 102, 0x1, 1, 1).slowedBy(), "idle is not slowed");
        assertEquals("heat", new GpuSensors(60, 1, 1, 1, 102, 0x20 | 0x4, 1, 1).slowedBy());
        assertEquals("its power limit", new GpuSensors(60, 1, 1, 1, 102, 0x4, 1, 1).slowedBy());
    }
}
