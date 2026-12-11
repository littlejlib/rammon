package littlejlib.rammon.cli;

import littlejlib.rammon.jvm.*;

import java.io.IOException;
import java.nio.file.*;
import java.util.concurrent.TimeUnit;
import java.util.function.LongUnaryOperator;

import static littlejlib.rammon.cli.Json.*;

/// Asks one JVM of the user to run a full GC with the target's own jcmd, and reports what the heap and Windows saw.
public final class JvmGc {

    public static final long RETURNED_MB = 8;

    public static String run(long pid, LongUnaryOperator workingSet, int settleSeconds, boolean json) throws IOException, InterruptedException {
        var before = Jvms.read(pid).orElseThrow(() -> new IllegalArgumentException("Process " + pid + " is not a JVM of yours that publishes its counters. See: rammon jvm"));
        var jcmd = Path.of(before.javaHome(), "bin", "jcmd.exe");
        if (!Files.exists(jcmd)) throw new IllegalArgumentException("No jcmd in " + before.javaHome() + " (a JRE?). Nothing was done.");
        var wsBefore = workingSet.applyAsLong(pid);
        var started = System.nanoTime();
        var p = new ProcessBuilder(jcmd.toString(), Long.toString(pid), "GC.run").redirectErrorStream(true).start();
        var out = new String(p.getInputStream().readAllBytes());
        if (!p.waitFor(60, TimeUnit.SECONDS) || p.exitValue() != 0) throw new IOException("jcmd failed: " + out.strip());
        var roundTrip = (System.nanoTime() - started) / 1e9;
        Thread.sleep(settleSeconds * 1000L);
        var after = Jvms.read(pid).orElseThrow(() -> new IOException("The JVM ended during the GC"));
        var wsAfter = workingSet.applyAsLong(pid);
        var pause = after.pauseSeconds() - before.pauseSeconds();
        var returned = mb(wsBefore - wsAfter) >= RETURNED_MB;
        var verdict = returned ? "RAM came back to Windows" : "the JVM kept the memory";
        if (json) return Json.of(map("pid", pid, "command", before.command(), "gc", before.gc(), "verdict", verdict,
            "heapUsedMB", list(mb(before.used()), mb(after.used())), "heapCommittedMB", list(mb(before.committed()), mb(after.committed())),
            "ramMB", list(mb(wsBefore), mb(wsAfter)), "pauseMs", Math.round(pause * 1000), "roundTripMs", Math.round(roundTrip * 1000),
            "advice", returned ? "" : before.advice()));
        return String.format("%d  %s  (%s)%nHeap in use      %6d MB -> %6d MB%nHeap committed   %6d MB -> %6d MB%nRAM held (Windows) %4d MB -> %6d MB%nGC pause %d ms (jcmd round trip %d ms), measured %d s after%nResult: %s%s",
            pid, before.command(), before.gc(), mb(before.used()), mb(after.used()), mb(before.committed()), mb(after.committed()),
            mb(wsBefore), mb(wsAfter), Math.round(pause * 1000), Math.round(roundTrip * 1000), settleSeconds, verdict,
            returned ? "" : "\nAdvice (nothing was changed in the program): " + before.advice());
    }

    static java.util.List<Long> list(long a, long b) { return java.util.List.of(a, b); }
}
