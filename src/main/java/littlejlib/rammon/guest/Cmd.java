package littlejlib.rammon.guest;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

/// Runs one program with a time limit and returns its exit code and text. Nothing is run through a shell on the host.
public final class Cmd {

    public record Done(int exit, String out) {
        public boolean ok() { return exit == 0; }
    }

    public interface Run { Done run(int seconds, Charset charset, String... command); }

    public static final Run SYSTEM = Cmd::run;
    public static final Charset UTF8 = StandardCharsets.UTF_8;
    public static final Charset UTF16 = StandardCharsets.UTF_16LE;

    public static Done run(int seconds, Charset charset, String... command) {
        try {
            var p = new ProcessBuilder(command).redirectErrorStream(true)
                .redirectInput(new File(System.getProperty("os.name").startsWith("Windows") ? "NUL" : "/dev/null")).start();
            var bytes = new ByteArrayOutputStream();
            var copy = Thread.ofVirtual().start(() -> {
                try { p.getInputStream().transferTo(bytes); } catch (IOException e) { /* the process ended */ }
            });
            var finished = p.waitFor(seconds, TimeUnit.SECONDS);
            if (!finished) p.destroyForcibly();
            copy.join(finished ? 2000 : 500);
            return new Done(finished ? p.exitValue() : -1, new String(bytes.toByteArray(), charset));
        } catch (IOException e) {
            return new Done(-1, e.getMessage() == null ? e.toString() : e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new Done(-1, "");
        }
    }

    private Cmd() {}
}
