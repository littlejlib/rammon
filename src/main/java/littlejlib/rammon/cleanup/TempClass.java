package littlejlib.rammon.cleanup;

import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import java.util.function.Predicate;

/// One safe class of things to free: where it lives, how old a file must be, which files count, and whether it needs admin.
public record TempClass(String name, String what, List<Path> roots, Duration age, Predicate<Path> match, boolean admin, boolean recycleBin) {

    static Path local(String sub) { return Path.of(System.getenv("LOCALAPPDATA"), sub); }
    static Path home(String sub) { return Path.of(System.getProperty("user.home"), sub); }
    static boolean ext(Path p, String... e) { var n = p.getFileName().toString().toLowerCase(); return Arrays.stream(e).anyMatch(n::endsWith); }

    static TempClass of(String name, String what, int days, Predicate<Path> match, Path... roots) {
        return new TempClass(name, what, List.of(roots), Duration.ofDays(days), match, false, false);
    }

    public static List<TempClass> all() {
        var temp = Path.of(System.getProperty("java.io.tmpdir"));
        var recycle = new ArrayList<Path>();
        for (var v : FileSystems.getDefault().getRootDirectories()) recycle.add(v.resolve("$Recycle.Bin"));
        return List.of(
            of("temp", "Temp files and old session scratch folders older than a day", 1, p -> true, temp),
            of("caches", "caches that rebuild (pip, npm, yarn, INetCache, shader and thumbnail caches)", 7, p -> true,
                local("pip\\Cache"), local("npm-cache"), local("Yarn\\Cache"), local("Microsoft\\Windows\\INetCache"),
                local("D3DSCache"), local("NVIDIA\\DXCache"), local("NVIDIA\\GLCache"), local("Microsoft\\Windows\\Explorer")),
            new TempClass("recycle", "the Recycle Bin (your own items on every drive)", recycle, Duration.ZERO, p -> true, false, true),
            of("crashdumps", "old crash dumps and error reports", 14, p -> true, local("CrashDumps"), local("Microsoft\\Windows\\WER\\ReportArchive")),
            of("installers", "installer downloads in Downloads older than 30 days (.exe .msi .msix .iso .zip)", 30,
                p -> ext(p, ".exe", ".msi", ".msix", ".msixbundle", ".iso", ".zip"), home("Downloads")),
            new TempClass("windows-temp", "C:\\Windows\\Temp", List.of(Path.of(System.getenv().getOrDefault("SystemRoot", "C:\\Windows"), "Temp")),
                Duration.ofDays(1), p -> true, true, false));
    }
}
