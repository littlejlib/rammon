package littlejlib.rammon.mac;

import littlejlib.rammon.MemoryStats;

import java.util.regex.Pattern;

/// One reading of macOS memory, in bytes. "Used" is counted the way Activity Monitor does: app memory, wired and compressed.
public record Vm(long total, long free, long wired, long compressed, long anonymous, long purgeable, long fileBacked,
                 long swapUsed, long swapTotal, int level) {

    static final Pattern PAGE = Pattern.compile("page size of (\\d+) bytes");
    static final Pattern SWAP = Pattern.compile("total = ([\\d.]+)M\\s+used = ([\\d.]+)M");

    public static Vm read() {
        return parse(Sh.out("vm_stat"), Long.parseLong(sysctl("hw.memsize")), sysctl("vm.swapusage"),
            Integer.parseInt(sysctl("kern.memorystatus_vm_pressure_level")));
    }

    static String sysctl(String name) { return Sh.out("sysctl", "-n", name).strip(); }

    static Vm parse(String vmStat, long total, String swapUsage, int level) {
        var page = PAGE.matcher(vmStat);
        if (!page.find()) throw new IllegalStateException("vm_stat gave no page size");
        var size = Long.parseLong(page.group(1));
        var swap = SWAP.matcher(swapUsage);
        var found = swap.find();
        return new Vm(total, size * count(vmStat, "Pages free"), size * count(vmStat, "Pages wired down"),
            size * count(vmStat, "Pages occupied by compressor"), size * count(vmStat, "Anonymous pages"),
            size * count(vmStat, "Pages purgeable"), size * count(vmStat, "File-backed pages"),
            found ? megabytes(swap.group(2)) : 0, found ? megabytes(swap.group(1)) : 0, level);
    }

    static long megabytes(String m) { return (long) (Double.parseDouble(m) * (1 << 20)); }

    static long count(String vmStat, String label) {
        var m = Pattern.compile("^\"?" + label + "\"?:\\s+(\\d+)", Pattern.MULTILINE).matcher(vmStat);
        if (!m.find()) throw new IllegalStateException("vm_stat has no line '" + label + "'");
        return Long.parseLong(m.group(1));
    }

    public long appMemory() { return Math.max(0, anonymous - purgeable); }

    public long used() { return Math.min(total, appMemory() + wired + compressed); }

    public MemoryStats stats() {
        return new MemoryStats(total, total - used(), used() + swapUsed, total + swapTotal, 0, 0);
    }

    public String pressure() { return level >= 4 ? "critical" : level >= 2 ? "high" : "normal"; }
}
