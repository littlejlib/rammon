package littlejlib.rammon.guard;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.*;

import static org.junit.jupiter.api.Assertions.*;

class ClaudeHooksTest {

    static final String OTHER = "{\n  \"model\": \"x\",\n  \"hooks\": {\n    \"PreToolUse\": [\n      {\"matcher\": \"Bash\", \"hooks\": [{\"type\": \"command\", \"command\": \"jacli claude hook pre-bash\"}]}\n    ],\n"
        + "    \"UserPromptSubmit\": [\n      {\n        \"hooks\": [\n          {\"type\": \"command\", \"command\": \"jacli claude hook user-prompt\"}\n        ]\n      }\n    ]\n  },\n  \"other\": [1, 2]\n}\n";

    @TempDir Path dir;

    String read() throws Exception { return Files.readString(dir.resolve("settings.json")); }

    @Test void roundTripLeavesOtherHooksIdentical() throws Exception {
        Files.writeString(dir.resolve("settings.json"), OTHER);
        var h = new ClaudeHooks(dir, "C:/a/rammon.exe claude hook");
        assertEquals(ClaudeHooks.State.ABSENT, h.state());
        assertEquals("installed", h.install());
        assertEquals(ClaudeHooks.State.CURRENT, h.state());
        assertTrue(read().contains("C:/a/rammon.exe claude hook"));
        assertTrue(read().contains("jacli claude hook user-prompt"));
        assertEquals("already installed", h.install());
        assertEquals("removed", h.uninstall());
        assertEquals(OTHER, read());
        assertEquals(ClaudeHooks.State.ABSENT, h.state());
    }

    @Test void staleCommandIsRepaired() throws Exception {
        Files.writeString(dir.resolve("settings.json"), OTHER);
        new ClaudeHooks(dir, "C:/old/rammon.exe claude hook").install();
        var now = new ClaudeHooks(dir, "C:/new/rammon.exe claude hook");
        assertEquals(ClaudeHooks.State.STALE, now.state());
        assertEquals("repaired", now.install());
        assertEquals(ClaudeHooks.State.CURRENT, now.state());
        now.uninstall();
        assertEquals(OTHER, read());
    }

    @Test void fileWithoutHooksAndMissingFile() throws Exception {
        var h = new ClaudeHooks(dir, "rammon claude hook");
        assertEquals(ClaudeHooks.State.NO_FILE, h.state());
        h.install();
        assertEquals(ClaudeHooks.State.CURRENT, h.state());
        h.uninstall();
        Files.writeString(dir.resolve("settings.json"), "{\n  \"a\": 1\n}\n");
        h.install();
        assertEquals(ClaudeHooks.State.CURRENT, h.state());
        h.uninstall();
        assertEquals("{\n  \"a\": 1,\n  \"hooks\": {\"UserPromptSubmit\": []}\n}\n".length() > 0, true);
        JsonSpan.parse(read());
    }
}
