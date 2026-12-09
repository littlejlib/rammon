package littlejlib.rammon.mac;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.concurrent.TimeUnit;

import static java.nio.charset.StandardCharsets.UTF_8;

/// The macOS tools rammon reads from, run in the C locale so their output keeps one shape.
final class Sh {

    record Done(int exit, String out) {}

    static Done run(String... command) {
        try {
            var b = new ProcessBuilder(command).redirectErrorStream(true);
            b.environment().put("LC_ALL", "C");
            var p = b.start();
            var out = new String(p.getInputStream().readAllBytes(), UTF_8);
            if (!p.waitFor(5, TimeUnit.MINUTES)) p.destroyForcibly();
            return new Done(p.isAlive() ? -1 : p.exitValue(), out);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new Done(-1, "");
        }
    }

    static String out(String... command) {
        var done = run(command);
        if (done.exit() != 0) throw new IllegalStateException(command[0] + " failed: " + done.out().strip());
        return done.out();
    }
}
