package littlejlib.rammon.run;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.*;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class CoolerTest {

    static final int[] KNOWN = {60, 70};

    @Test void pausesAtTheLimitAndGoesOnBelowTheBand() {
        var c = new Cooler(80, 90, 5, KNOWN);
        assertFalse(c.pause(79, 70, 0));
        assertTrue(c.pause(80, 70, 1000));
        assertTrue(c.pause(76, 70, 6000), "still inside the band");
        assertFalse(c.pause(75, 70, 7000));
        assertEquals("highest graphics 80 C, processor 70 C, paused 1 time for 6 s in total", c.summary(8000));
    }

    @Test void aPauseLastsAtLeastAMoment() {
        var c = new Cooler(80, 90, 5, KNOWN);
        assertTrue(c.pause(81, 70, 0));
        assertTrue(c.pause(70, 70, 1000));
        assertFalse(c.pause(70, 70, 3000));
    }

    @Test void theProcessorPausesItToo() {
        var c = new Cooler(80, 90, 5, KNOWN);
        assertTrue(c.pause(60, 91, 0));
        assertEquals("processor at 91 C", c.why());
        assertTrue(c.pause(60, 86, 5000));
        assertFalse(c.pause(60, 85, 6000));
    }

    @Test void losingASensorPausesButOneThatNeverWorkedDoesNot() {
        var c = new Cooler(80, 90, 5, KNOWN);
        for (var i = 0; i < 4; i++) assertFalse(c.pause(-1, 70, i * 1000));
        assertTrue(c.pause(-1, 70, 4000));
        assertTrue(c.pause(-1, 70, 9000));
        assertFalse(c.pause(60, 70, 10_000));
        var noCard = new Cooler(80, 90, 5, new int[] {-1, 70});
        for (var i = 0; i < 20; i++) assertFalse(noCard.pause(-1, 70, i * 1000));
    }

    @Test void refusesWhatItCannotGuard() {
        assertFalse(RunCmd.outside(List.of("wsl.exe", "python", "x.py")).isEmpty());
        assertFalse(RunCmd.outside(List.of("ollama", "run", "some-model")).isEmpty());
        assertEquals("", RunCmd.outside(List.of("ollama", "serve")));
        assertEquals("", RunCmd.outside(List.of("java", "-version")));
    }

    @Test void findsScriptsOnThePathLikeAShellDoes(@TempDir Path dir) throws Exception {
        Files.writeString(dir.resolve("tool.cmd"), "");
        assertEquals(dir.resolve("tool.cmd").toAbsolutePath(), RunCmd.find("tool", dir.toString(), Path.of("")).orElseThrow());
        assertTrue(RunCmd.find("nothing", dir.toString(), Path.of("")).isEmpty());
    }

    @Test void badOptionsStartNothing() throws Exception {
        assertEquals(2, RunCmd.run(List.of("java", "-version"), 80, 90, () -> KNOWN, () -> fail("no work may start")));
        assertEquals(2, RunCmd.run(List.of("--gpu-max", "120", "--", "java"), 80, 90, () -> KNOWN, () -> fail("no work may start")));
        assertEquals(2, RunCmd.run(List.of("--", "java"), 80, 90, () -> new int[] {-1, -1}, () -> fail("no work may start")));
    }
}
