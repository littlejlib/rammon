package littlejlib.rammon.cli;

import littlejlib.rammon.cleanup.*;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;

import static littlejlib.rammon.cli.Json.*;

/// `rammon temp [--do class...]`: what can be freed by safe class. A dry run unless --do names the classes.
public final class TempCmd {

    static String size(long b) { return b >= 1L << 30 ? String.format("%.1f GB", b / 1073741824.0) : String.format("%d MB", mb(b)); }

    /// Empties the Recycle Bin items we may read: the per-user folders under $Recycle.Bin that open without admin.
    static TempClass bin(TempClass c) {
        var mine = new ArrayList<Path>();
        for (var root : c.roots()) try (var s = Files.newDirectoryStream(root)) {
            for (var d : s) if (Files.isDirectory(d) && Files.isReadable(d)) try (var t = Files.newDirectoryStream(d)) { mine.add(d); } catch (IOException ignored) { }
        } catch (IOException ignored) { }
        return new TempClass(c.name(), c.what(), mine, c.age(), c.match(), false, true);
    }

    public static int run(List<String> args, boolean json) {
        var doIt = args.remove("--do");
        var catalogue = TempClass.all();
        var names = catalogue.stream().map(TempClass::name).toList();
        if (doIt && args.isEmpty()) { System.err.println("--do needs the classes to delete: rammon temp --do " + String.join(" ", names)); return 2; }
        if (!names.containsAll(args)) { System.err.println("Unknown class. Classes: " + String.join(", ", names)); return 2; }
        var keep = Sweep.protectedPaths();
        var rows = new ArrayList<Map<String, Object>>();
        var lines = new ArrayList<String>();
        var freed = 0L;
        for (var c0 : catalogue) {
            var c = c0.recycleBin() ? bin(c0) : c0;
            var chosen = doIt && args.contains(c.name());
            var command = "rammon temp --do " + c.name();
            if (c.admin()) {
                var r = Sweep.run(c, false, keep);
                rows.add(map("class", c.name(), "what", c.what(), "bytes", r.bytes(), "files", r.files(), "needsAdmin", true, "command", "elevated terminal: " + command));
                lines.add(String.format("%-12s %9s  %s  [needs admin: run in an elevated terminal: %s]", c.name(), size(r.bytes()), c.what(), command));
                continue;
            }
            var r = Sweep.run(c, chosen, keep);
            if (chosen) freed += r.bytes();
            rows.add(map("class", c.name(), "what", c.what(), "bytes", r.bytes(), "files", r.files(), "skippedNewer", r.tooNew(), "heldOpen", r.held(), "deleted", chosen, "command", command));
            lines.add(String.format("%-12s %9s  %s%s%s", c.name(), size(r.bytes()), c.what(),
                r.held() > 0 ? "  (" + r.held() + " held open, left alone)" : "", chosen ? "  [deleted]" : ""));
        }
        var total = rows.stream().filter(m -> !m.containsKey("needsAdmin")).mapToLong(m -> (Long) m.get("bytes")).sum();
        ActionLog.add(doIt ? "temp --do " + String.join(" ", args) + " freed " + size(freed) : "temp dry-run found " + size(total));
        if (json) System.out.println(Json.of(map("dryRun", !doIt, "freedBytes", freed, "freeableBytes", total, "classes", rows)));
        else {
            lines.forEach(System.out::println);
            System.out.println(doIt ? "Freed " + size(freed) + "." : "Dry run: " + size(total) + " could be freed. Delete chosen classes with: rammon temp --do <class>...");
        }
        return 0;
    }
}
