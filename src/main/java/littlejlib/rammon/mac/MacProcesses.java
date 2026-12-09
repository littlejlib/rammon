package littlejlib.rammon.mac;

import littlejlib.rammon.journal.ProcessInfo;
import littlejlib.rammon.journal.ProcessProbe;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.Pattern;

/// Every process from `ps`, named after the .app it belongs to, so an app and its helpers add up.
public final class MacProcesses implements ProcessProbe {

    static final Pattern LINE = Pattern.compile("\\s*(\\d+)\\s+(\\d+)\\s+(\\d+)\\s+(\\w{3}\\s+\\w{3}\\s+\\d+\\s+[\\d:]{8}\\s+\\d{4})\\s+(.*)");
    static final DateTimeFormatter STARTED = DateTimeFormatter.ofPattern("EEE MMM d HH:mm:ss yyyy", Locale.US);

    record Row(long pid, long parent, long rss, Instant started, String path) {}

    final Map<Long, String> paths = new HashMap<>();

    @Override public List<ProcessInfo> snapshot() {
        var rows = parse(Sh.out("ps", "-axww", "-o", "pid=,ppid=,rss=,lstart=,comm="), ZoneId.systemDefault());
        paths.clear();
        return rows.stream().map(r -> {
            paths.put(r.pid(), r.path());
            var footprint = Footprint.of(r.pid());
            var own = footprint < 0 ? r.rss() : footprint;
            return new ProcessInfo(r.pid(), r.parent(), name(r.path()), own, r.rss(), Math.min(own, r.rss()), 0, r.started());
        }).toList();
    }

    static List<Row> parse(String ps, ZoneId zone) {
        return ps.lines().map(LINE::matcher).filter(m -> m.matches()).map(m -> new Row(Long.parseLong(m.group(1)),
            Long.parseLong(m.group(2)), Long.parseLong(m.group(3)) * 1024,
            LocalDateTime.parse(m.group(4).replaceAll("\\s+", " "), STARTED).atZone(zone).toInstant(), m.group(5).strip())).toList();
    }

    /// The outermost .app folder's name, otherwise the program's own file name.
    static String name(String path) {
        var app = path.indexOf(".app/");
        var head = app < 0 ? path : path.substring(0, app);
        return head.substring(head.lastIndexOf('/') + 1);
    }

    /// The .app bundle a process runs from, or null.
    static String bundle(String path) {
        var app = path.indexOf(".app/");
        return app < 0 ? null : path.substring(0, app + 4);
    }

    /// What a process is inside its app, for the map.
    public String role(ProcessInfo p) {
        var path = paths.getOrDefault(p.pid(), "");
        var file = path.substring(path.lastIndexOf('/') + 1);
        if (file.contains("(Renderer)")) return "pages";
        if (file.contains("(GPU)")) return "graphics";
        if (file.contains("(Plugin)")) return "plugins";
        return file.equals(p.name()) ? "main" : file.contains("Helper") ? "helpers" : file;
    }
}
