package littlejlib.rammon.picture.win;

import jarrunner.jr.apputils.JrApp;
import littlejlib.rammon.ErrorLog;
import littlejlib.rammon.journal.Journal;
import littlejlib.rammon.journal.ProcessInfo;
import littlejlib.rammon.journal.win.WinPageFile;
import littlejlib.rammon.journal.win.WinProcessProbe;
import littlejlib.rammon.picture.Kind;
import littlejlib.rammon.win.WinMemoryProbe;
import littlejlib.rammon.win.WinProcessActions;
import littlejlib.rammon.picture.Breakdown;
import littlejlib.rammon.picture.Node;
import littlejlib.rammon.picture.SvgPicture;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/** Takes one snapshot and writes its picture into dir. */
public final class WinRamPicture {

    /** For the live page only: it carries session names, which must not be saved anywhere. */
    public static Node snapshot() {
        var root = tree(ClaudeSessions.read(), BrowserPages.labels);
        var swap = WinPageFile.read();
        var available = new WinMemoryProbe().read().available();
        var free = root.children().stream().filter(n -> n.kind() == Kind.FREE).mapToLong(Node::bytes).sum();
        return new Node(root.label(), root.bytes(), root.kind(), "Free " + gb(free) + " (available " + gb(available) + ") · Page file "
            + gb(swap.used()) + " of " + gb(swap.total()), root.children());
    }

    static String gb(long bytes) { return String.format(Locale.ROOT, "%.1f GB", bytes / (double) (1L << 30)); }

    static Node tree(Map<Long, String> sessions, Map<Long, String> pages) {
        return Breakdown.of(WinPhysicalMemory.read(), new WinProcessProbe().snapshot(), p -> pages.containsKey(p.pid()) ? pages.get(p.pid()) : WinProcessRole.of(p), sessions);
    }

    /** The map for a snapshot the caller already has, so the list and the map agree. */
    public static Node tree(List<ProcessInfo> processes) {
        return Breakdown.of(WinPhysicalMemory.read(), processes, WinRamPicture::role, ClaudeSessions.read());
    }

    public static Map<Long, String> roles(List<ProcessInfo> processes) {
        return processes.stream().collect(Collectors.toMap(ProcessInfo::pid, WinRamPicture::role, (a, b) -> a));
    }

    static String role(ProcessInfo p) {
        var page = BrowserPages.labels.get(p.pid());
        return page != null ? page : WinProcessRole.of(p);
    }

    public static String commandLine(long pid) { return WinProcessRole.commandLine(pid); }

    /** Writes a picture of all RAM and, if asked, shows it; Edge when nothing is registered for SVG. */
    public static Path save(boolean show) {
        var file = write(Journal.defaultDir().resolve("pictures"));
        if (show && !WinProcessActions.open(file.toString())) WinProcessActions.open("msedge.exe", "\"" + file + "\"");
        return file;
    }

    /** The browser map is its own process, so the tray does not hold a web server. */
    public static void serve() {
        var exe = JrApp.exe();
        if (exe.isEmpty()) return;
        try {
            new ProcessBuilder(exe.get().toString(), "web").redirectOutput(ProcessBuilder.Redirect.DISCARD)
                .redirectError(ProcessBuilder.Redirect.appendTo(ErrorLog.file())).start();
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }

    public static Path write(Path dir) {
        var now = LocalDateTime.now();
        var tree = tree(Map.of(), Map.of());
        try {
            var file = Files.createDirectories(dir).resolve("ram-" + now.format(DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmmss")) + ".svg");
            return Files.writeString(file, SvgPicture.draw(tree, now.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))));
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }
}
