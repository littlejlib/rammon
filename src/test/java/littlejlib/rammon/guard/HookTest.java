package littlejlib.rammon.guard;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.*;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class HookTest {

    @TempDir Path dir;

    GuardStatus status(long time, int pct) { return new GuardStatus(time, pct, GuardSettings.DEFAULT, "none", List.of(new long[]{1, 200})); }

    @Test void silentBelowSoftWarnsAboveAndSilentWhenOldOrMissing() throws Exception {
        var f = dir.resolve("s.json");
        assertEquals("", Hook.line(f, 1000));
        status(1000, 60).write(f);
        assertEquals("", Hook.line(f, 2000));
        status(1000, 76).write(f);
        assertEquals("RAM at 76%: trim in progress; avoid starting heavy builds or extra sessions; close sessions you do not need.", Hook.line(f, 2000));
        assertEquals("", Hook.line(f, 1000 + Hook.MAX_AGE_MS + 1));
    }

    @Test void heatIsALineOfItsOwn() throws Exception {
        Files.writeString(dir.resolve("heat-advice.txt"), "1000\nThe graphics card is at 84 C. Wait.");
        assertEquals("The graphics card is at 84 C. Wait.", Hook.line(dir.resolve("s.json"), 2000));
        status(1000, 76).write(dir.resolve("s.json"));
        assertEquals(2, Hook.line(dir.resolve("s.json"), 2000).lines().count());
    }

    @Test void theWholePcFirstAndTheHeatOnlyWithoutIt() throws Exception {
        Files.writeString(dir.resolve("heat-advice.txt"), "1000\nThe graphics card is at 84 C. Wait.");
        Files.writeString(dir.resolve("pc-brief.txt"), "1000\nThis PC: room for heavy work. CPU 12%.");
        assertEquals("This PC: room for heavy work. CPU 12%.", Hook.line(dir.resolve("s.json"), 2000));
        status(1000, 76).write(dir.resolve("s.json"));
        assertEquals("This PC: room for heavy work. CPU 12%.\nRAM at 76%: trim in progress; avoid extra sessions; close sessions you do not need.", Hook.line(dir.resolve("s.json"), 2000));
        assertEquals("", Hook.line(dir.resolve("s.json"), 1001 + Hook.MAX_AGE_MS));
    }

    @Test void settingsFile() throws Exception {
        var f = dir.resolve("g.txt");
        assertEquals(GuardSettings.DEFAULT, GuardSettings.load(f));
        Files.writeString(f, "soft=70\nhard=75\n");
        assertEquals(new GuardSettings(70, 75), GuardSettings.load(f));
        Files.writeString(f, "soft=90\nhard=75\n");
        assertEquals(GuardSettings.DEFAULT, GuardSettings.load(f));
    }
}
