package littlejlib.rammon.startup;

import java.io.IOException;
import java.nio.charset.Charset;

/// Runs a program and returns its output text and exit code.
public final class Cmd {

    public record Out(int exit, String text) {}

    public static Out run(String... args) {
        try {
            var p = new ProcessBuilder(args).redirectErrorStream(true).start();
            var text = new String(p.getInputStream().readAllBytes(), Charset.forName(System.getProperty("native.encoding", "UTF-8")));
            return new Out(p.waitFor(), text);
        } catch (IOException | InterruptedException e) { return new Out(-1, e.toString()); }
    }
}
