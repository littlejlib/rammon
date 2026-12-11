package littlejlib.rammon.jvm;

import java.util.*;

/// One running JVM as its own counters describe it. Heap figures are the generations summed; G1 reports the whole heap in each, so its maximum is not summed.
public record Jvm(long pid, String command, String javaHome, String version, String gc,
                  long used, long committed, long max, long metaUsed, long metaCommitted, int threads, double pauseSeconds) {

    public static Jvm of(long pid, Map<String, Object> c) {
        var policy = text(c, "sun.gc.policy.name");
        var used = 0L; var committed = 0L; var max = 0L;
        for (var g = 0; g < 2; g++) {
            committed += number(c, "sun.gc.generation." + g + ".capacity");
            for (var s = 0; s < 3; s++) used += number(c, "sun.gc.generation." + g + ".space." + s + ".used");
            var m = number(c, "sun.gc.generation." + g + ".maxCapacity");
            max = policy.equals("GarbageFirst") ? Math.max(max, m) : max + m;
        }
        var ticks = 0L;
        for (var i = 0; c.containsKey("sun.gc.collector." + i + ".time"); i++) ticks += number(c, "sun.gc.collector." + i + ".time");
        var frequency = Math.max(1, number(c, "sun.os.hrt.frequency"));
        return new Jvm(pid, text(c, "sun.rt.javaCommand"), text(c, "java.property.java.home"), text(c, "java.property.java.version"),
            name(policy), used, committed, max, number(c, "sun.gc.metaspace.used"), number(c, "sun.gc.metaspace.capacity"),
            (int) number(c, "java.threads.live"), (double) ticks / frequency);
    }

    static String name(String policy) {
        return switch (policy) {
            case "GarbageFirst" -> "G1";
            case "Copy", "MSC", "Copy:MSC" -> "Serial";
            case "ParNew", "PSYoungGen", "ParScav:MSC", "PSParallelCompact:PSYoungGen" -> "Parallel";
            case "" -> "unknown";
            default -> policy;
        };
    }

    static long number(Map<String, Object> c, String key) { return c.get(key) instanceof Long l ? l : 0; }

    static String text(Map<String, Object> c, String key) { return c.get(key) instanceof String s ? s : ""; }

    /// Advice only, never applied: the setting that makes this collector give memory back to Windows.
    public String advice() {
        return switch (gc) {
            case "G1" -> "G1 gives memory back after a full GC only as far as MaxHeapFreeRatio allows, and otherwise only when asked. Start the program with -XX:G1PeriodicGCInterval=60000 -XX:MaxHeapFreeRatio=30 to shrink an idle heap by itself.";
            case "Serial", "Parallel" -> gc + " shrinks only at a full GC and only down to MaxHeapFreeRatio. Start the program with -XX:MaxHeapFreeRatio=30, or switch to G1 or ZGC with uncommit.";
            case "ZGC" -> "ZGC uncommits by itself. Shorten -XX:ZUncommitDelay=<seconds> (default 300) to give memory back sooner.";
            default -> "Look for this collector's uncommit setting, for example -XX:ShenandoahUncommitDelay=<ms> for Shenandoah.";
        };
    }
}
