package littlejlib.rammon.journal;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class HeatTest {

    static final Instant T = Instant.parse("2030-01-10T12:00:00Z");

    static Sensors s(int gpuTemp, List<AppLoad> busy, List<Volume> volumes) { return new Sensors(500, 100, gpuTemp, 2000, 4000, busy, volumes); }

    @Test void anAppMustStayAboveTheLevelForItsWholeDuration() {
        var heat = new Heat();
        var hot = s(60, List.of(new AppLoad("wsm", 300, 0)), List.of());
        for (var minute = 0; minute < 5; minute++) assertTrue(heat.observe(hot, T.plusSeconds(60L * minute)).isEmpty(), "minute " + minute);
        assertEquals(List.of("cpu:wsm"), heat.observe(hot, T.plusSeconds(300)).stream().map(Alert::key).toList());
        assertTrue(heat.observe(s(60, List.of(), List.of()), T.plusSeconds(360)).isEmpty());
        assertTrue(heat.observe(hot, T.plusSeconds(420)).isEmpty(), "the clock restarts after a quiet minute");
    }

    @Test void gpuTemperatureAndAFullVolumeAreLevels() {
        var heat = new Heat();
        var low = new Volume("C:", 5L << 30, 400L << 30);
        var first = heat.observe(s(88, List.of(), List.of(low)), T);
        assertEquals(List.of("free:C:"), first.stream().map(Alert::key).toList());
        var later = heat.observe(s(88, List.of(), List.of(low)), T.plusSeconds(180));
        assertEquals(List.of("gputemp", "free:C:"), later.stream().map(Alert::key).toList());
        assertTrue(heat.observe(s(70, List.of(), List.of(new Volume("D:", 300L << 30, 900L << 30))), T.plusSeconds(240)).isEmpty());
    }

    @Test void sensorsRoundTripThroughTheJournalLineAndOldLinesStillRead() {
        var sensors = s(70, List.of(new AppLoad("a\"b", 310, 20)), List.of(new Volume("C:", 1, 2)));
        var sample = new Sample(T, 1, 1, 1, 1, 1, 1, 5, T, 1, List.of(), sensors);
        assertEquals(sample, SampleLine.read(SampleLine.write(sample)));
        assertEquals(Sensors.NONE, SampleLine.read(SampleLine.write(new Sample(T, 1, 1, 1, 1, 1, 1, 5, T, 1, List.of()))).sensors());
        assertTrue(SensorLines.lines(List.of(sample)).stream().anyMatch(l -> l.startsWith("- CPU: now 50%")), SensorLines.lines(List.of(sample)).toString());
    }
}
