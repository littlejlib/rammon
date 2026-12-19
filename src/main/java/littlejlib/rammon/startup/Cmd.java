package littlejlib.rammon.startup;

import java.io.IOException;
import java.nio.charset.*;

/// Runs a program and returns its output text and exit code.
public final class Cmd {

    public record Out(int exit, String text) {}

    public static Out run(String... args) {
        try {
            var p = new ProcessBuilder(args).redirectErrorStream(true).start();
            var text = new String(p.getInputStream().readAllBytes(), charset(System.getProperty("native.encoding", "UTF-8")));
            return new Out(p.waitFor(), text);
        } catch (IOException | InterruptedException e) { return new Out(-1, e.toString()); }
    }

    /// The system's own encoding, or Latin-1 where this build does not carry it: a native library holds only a few, and an odd letter in a name is better than no answer.
    static Charset charset(String name) { return Charset.isSupported(name) ? Charset.forName(name) : StandardCharsets.ISO_8859_1; }
}
