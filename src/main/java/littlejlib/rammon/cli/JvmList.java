package littlejlib.rammon.cli;

import littlejlib.rammon.jvm.*;

import java.util.function.LongUnaryOperator;

import static littlejlib.rammon.cli.Json.*;

/// The running JVMs of the user with their heap, from the counters each one publishes. Read-only.
public final class JvmList {

    public static String run(LongUnaryOperator workingSet, boolean json) {
        var jvms = Jvms.list();
        if (json) return Json.of(jvms.stream().map(j -> map("pid", j.pid(), "command", j.command(), "gc", j.gc(), "version", j.version(),
            "heapUsedMB", mb(j.used()), "heapCommittedMB", mb(j.committed()), "heapMaxMB", mb(j.max()),
            "metaspaceMB", mb(j.metaUsed()), "threads", j.threads(), "ramMB", mb(workingSet.applyAsLong(j.pid())))).toList());
        if (jvms.isEmpty()) return "No JVMs of yours are publishing counters.";
        var sb = new StringBuilder(String.format("%7s %-9s %8s %10s %7s %8s %5s %7s  %s%n", "PID", "GC", "used MB", "commit MB", "max MB", "meta MB", "thr", "RAM MB", "program"));
        for (var j : jvms) sb.append(String.format("%7d %-9s %8d %10d %7d %8d %5d %7d  %s%n", j.pid(), j.gc(), mb(j.used()), mb(j.committed()), mb(j.max()),
            mb(j.metaUsed()), j.threads(), mb(workingSet.applyAsLong(j.pid())), shorten(j.command())));
        return sb.append("Native images (GraalVM) have no JVM to ask and are not listed. Force a GC: rammon jvm gc <pid>").toString();
    }

    static String shorten(String command) { return command.length() > 70 ? "..." + command.substring(command.length() - 67) : command; }
}
