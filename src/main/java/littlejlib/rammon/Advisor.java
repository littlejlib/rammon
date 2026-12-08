package littlejlib.rammon;

import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;

/// Asks another program whether an app is busy. Only a clear `"busy": true` makes us wait; a missing,
/// failing or slow advisor leaves the decision to our own rules.
record Advisor(String... command) {

    static final Pattern BUSY = Pattern.compile("\"busy\"\\s*:\\s*true");
    static final int TIMEOUT_SECONDS = 10;

    boolean busy() {
        try {
            var out = Files.createTempFile("rammon-advisor", ".json");
            try {
                var process = new ProcessBuilder(command).redirectOutput(out.toFile()).redirectError(ProcessBuilder.Redirect.DISCARD).start();
                if (!process.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                    process.destroyForcibly();
                    return false;
                }
                return says(Files.readString(out, StandardCharsets.UTF_8));
            } finally { Files.deleteIfExists(out); }
        } catch (Exception e) { return false; }
    }

    static boolean says(String output) { return BUSY.matcher(output).find(); }
}
