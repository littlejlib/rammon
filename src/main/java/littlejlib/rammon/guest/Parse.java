package littlejlib.rammon.guest;

import java.util.*;
import java.util.regex.Pattern;

/// Reads the output of the read-only commands rammon runs in a guest. Pure text in, numbers out: no guest is needed to test it.
public final class Parse {

    private static final Pattern NUM = Pattern.compile("[0-9][0-9.,]*");

    /// The text between `@@name` marker lines, by name.
    public static Map<String, String> sections(String out) {
        var map = new LinkedHashMap<String, String>();
        String key = null;
        var body = new StringBuilder();
        for (var line : out.split("\\R", -1)) {
            if (line.startsWith("@@")) {
                if (key != null) map.put(key, body.toString());
                key = line.substring(2).strip();
                body.setLength(0);
            } else if (key != null) body.append(line).append('\n');
        }
        if (key != null) map.put(key, body.toString());
        return map;
    }

    // ---- Linux (WSL2) ----

    /// `free -b`.
    public static Guest.Mem free(String out) {
        long[] mem = null, swap = null;
        for (var line : out.split("\\R")) {
            var f = line.strip().split("\\s+");
            if (f[0].equals("Mem:") && f.length >= 7) mem = new long[] {Long.parseLong(f[1]), Long.parseLong(f[3]), Long.parseLong(f[5]), Long.parseLong(f[6])};
            if (f[0].equals("Swap:") && f.length >= 3) swap = new long[] {Long.parseLong(f[1]), Long.parseLong(f[2])};
        }
        if (mem == null) return Guest.Mem.NONE;
        return new Guest.Mem(mem[0], mem[0] - mem[3], mem[1], mem[2], -1, swap == null ? -1 : swap[1], swap == null ? -1 : swap[0]);
    }

    /// `/proc/pressure/memory`: "some avg10=0.00 ..." and "full avg10=0.00 ...". Empty when the kernel has no PSI.
    public static String linuxPressure(String out) {
        String some = null, full = null;
        for (var line : out.split("\\R")) {
            var avg = field(line, "avg10=");
            if (line.startsWith("some ")) some = avg;
            if (line.startsWith("full ")) full = avg;
        }
        if (some == null) return "";
        var s = Double.parseDouble(some);
        var level = s >= 40 ? "critical" : s >= 10 ? "high" : s >= 1 ? "some" : "none";
        return level + " (stalled " + some + "% some, " + (full == null ? "?" : full) + "% full, 10 s average)";
    }

    private static String field(String line, String key) {
        var i = line.indexOf(key);
        if (i < 0) return null;
        var end = line.indexOf(' ', i);
        return line.substring(i + key.length(), end < 0 ? line.length() : end);
    }

    /// `/proc/loadavg` or the `{ a b c }` of macOS `sysctl vm.loadavg`: "1.50 2.00 3.00".
    public static String load(String out) {
        var f = out.replaceAll("[{}]", " ").strip().split("\\s+");
        return f.length >= 3 ? f[0] + " " + f[1] + " " + f[2] : "";
    }

    /// `top -b -n 1`: the first `limit` rows under the header, by its own %CPU column.
    public static List<Guest.Proc> linuxTop(String out, int limit) {
        var lines = out.split("\\R");
        for (var i = 0; i < lines.length; i++) {
            var head = lines[i].strip().split("\\s+");
            var cpu = List.of(head).indexOf("%CPU");
            var cmd = List.of(head).indexOf("COMMAND");
            if (head[0].equals("PID") && cpu > 0 && cmd > 0) {
                var res = List.of(head).indexOf("RES");
                var rows = new ArrayList<Guest.Proc>();
                for (var j = i + 1; j < lines.length && rows.size() < limit; j++) {
                    var f = lines[j].strip().split("\\s+", head.length);
                    if (f.length < head.length) continue;
                    rows.add(new Guest.Proc(f[cmd], Double.parseDouble(f[cpu].replace(',', '.')), res < 0 ? -1 : size(f[res])));
                }
                return rows;
            }
        }
        return List.of();
    }

    // ---- macOS (WSM) ----

    /// `vm_stat` with the machine's `hw.memsize` and `vm.swapusage`.
    public static Guest.Mem vmStat(String vmStat, long memsize, String swapUsage) {
        long page = 4096;
        var pages = new HashMap<String, Long>();
        for (var line : vmStat.split("\\R")) {
            if (line.startsWith("Mach Virtual Memory")) page = Long.parseLong(NUM.matcher(line.substring(line.indexOf("page size"))).results().findFirst().orElseThrow().group());
            var colon = line.indexOf(':');
            if (colon > 0) pages.put(line.substring(0, colon).replace("\"", "").strip(), digits(line.substring(colon + 1)));
        }
        if (pages.isEmpty() || memsize <= 0) return Guest.Mem.NONE;
        var free = (pages.getOrDefault("Pages free", 0L) + pages.getOrDefault("Pages speculative", 0L)) * page;
        var cache = (pages.containsKey("File-backed pages") ? pages.get("File-backed pages")
            : pages.getOrDefault("Pages inactive", 0L)) * page + pages.getOrDefault("Pages purgeable", 0L) * page;
        var compressed = pages.getOrDefault("Pages occupied by compressor", 0L) * page;
        long swapUsed = -1, swapTotal = -1;
        var m = Pattern.compile("total = ([0-9.]+)([MGK]).*?used = ([0-9.]+)([MGK])").matcher(swapUsage);
        if (m.find()) {
            swapTotal = bytes(m.group(1), m.group(2));
            swapUsed = bytes(m.group(3), m.group(4));
        }
        return new Guest.Mem(memsize, Math.max(0, memsize - free - cache), free, cache, compressed, swapUsed, swapTotal);
    }

    /// `sysctl -n kern.memorystatus_vm_pressure_level` (1 normal, 2 warning, 4 critical) and the free percentage that `memory_pressure` prints.
    public static String macPressure(String level, String memoryPressure) {
        var name = switch (level.strip()) {
            case "1" -> "normal";
            case "2" -> "warning";
            case "4" -> "critical";
            default -> "unknown";
        };
        var m = Pattern.compile("free percentage: *([0-9]+)%").matcher(memoryPressure);
        return m.find() ? name + " (" + m.group(1) + "% of memory free)" : name;
    }

    /// `top -l 2 -n 3 -o cpu -stats pid,command,cpu,mem`: the last sample's rows (the first sample only has averages since boot).
    public static List<Guest.Proc> macTop(String out, int limit) {
        var lines = out.split("\\R");
        var last = -1;
        for (var i = 0; i < lines.length; i++) if (lines[i].strip().startsWith("PID ")) last = i;
        var rows = new ArrayList<Guest.Proc>();
        for (var j = last + 1; last >= 0 && j < lines.length && rows.size() < limit; j++) {
            var f = lines[j].strip().split("\\s+");
            if (f.length < 4) continue;
            var name = String.join(" ", Arrays.copyOfRange(f, 1, f.length - 2));
            try { rows.add(new Guest.Proc(name, Double.parseDouble(f[f.length - 2].replace(',', '.')), size(f[f.length - 1]))); }
            catch (NumberFormatException e) { /* a line that is not a process row */ }
        }
        return rows;
    }

    // ---- Android (WSA) ----

    /// `dumpsys meminfo`: the "Total RAM", "Free RAM" and "Used RAM" lines (kilobytes, with thousands separators).
    public static Guest.Mem dumpsysMeminfo(String out) {
        long total = -1, free = -1, used = -1;
        for (var line : out.split("\\R")) {
            var l = line.strip();
            if (l.startsWith("Total RAM:")) total = digits(l) * 1024;
            else if (l.startsWith("Free RAM:")) free = digits(l) * 1024;
            else if (l.startsWith("Used RAM:")) used = digits(l) * 1024;
        }
        if (total <= 0) return Guest.Mem.NONE;
        var cached = -1L;
        var m = Pattern.compile("Free RAM: *([0-9,]+)K \\( *([0-9,]+)K cached").matcher(out);
        if (m.find()) cached = Long.parseLong(m.group(2).replace(",", "")) * 1024;
        return new Guest.Mem(total, used, free, cached, -1, -1, -1);
    }

    // ---- shared ----

    /// The digits of the first number in a text, thousands separators and a trailing dot dropped.
    static long digits(String s) {
        var m = NUM.matcher(s);
        if (!m.find()) return 0;
        return Long.parseLong(m.group().replace(",", "").replace(".", ""));
    }

    /// "1234" (KiB, as Linux top) or "6048K" / "512M+" / "1.5g".
    static long size(String s) {
        var t = s.strip().replaceAll("[+-]$", "");
        if (t.isEmpty()) return -1;
        var unit = Character.toLowerCase(t.charAt(t.length() - 1));
        if (Character.isDigit(unit)) return Long.parseLong(t.replace(",", "")) * 1024;
        return bytes(t.substring(0, t.length() - 1).replace(',', '.'), String.valueOf(unit).toUpperCase());
    }

    static long bytes(String number, String unit) {
        var n = Double.parseDouble(number);
        return (long) (n * switch (unit) { case "K" -> 1024.0; case "M" -> 1048576.0; case "G" -> 1073741824.0; case "T" -> 1099511627776.0; default -> 1; });
    }

    private Parse() {}
}
