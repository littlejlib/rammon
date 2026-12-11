package littlejlib.rammon.journal;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.function.ToLongFunction;

import static littlejlib.rammon.journal.Size.*;

/** The mechanical written report: self-contained markdown for a person or an AI. */
final class Report {

    static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault());

    /** An app with this many processes is listed as running in many copies. */
    static final int MANY_COPIES = 15;

    static final boolean MAC = System.getProperty("os.name").startsWith("Mac");

    static String write(List<Sample> day, List<Alert> alerts) {
        if (day.isEmpty()) return "# RAM report\n\nNo samples in the last 24 hours.\n";
        var now = day.getLast();
        var out = new ArrayList<String>();
        out.addAll(List.of("# RAM report, " + WHEN.format(now.time()), "", verdict(alerts)));
        for (var a : alerts) out.addAll(List.of("", "## " + a.title(), "", a.detail(), "", "What to try: " + a.advice()));
        out.addAll(List.of("", "## Last 24 hours (" + day.size() + (day.size() == 1 ? " sample, taken " : " samples since ") + WHEN.format(day.getFirst().time()) + ")", "",
            line("Free for programs (available RAM)", day, Sample::available), line(MAC ? "In use, including swap on disk" : "Promised to programs (committed)", day, Sample::committed)));
        if (!MAC) out.addAll(List.of(line("Held by Windows and drivers, can move to disk", day, Sample::pagedPool), line("Held by Windows and drivers, stays in RAM", day, Sample::nonPagedPool)));
        if (!MAC && now.compressed() >= 0) out.add("- Memory compression (idle memory squeezed to save RAM, counted in no app): now " + of(now.compressed()));
        if (now.tokens() >= 0) out.add("- Security tokens (Windows' internal sign-in records; about 4,500 after a restart, " + Rules.MANY_TOKENS + " or more is high): " + now.tokens());
        if (now.bootKnown()) {
            out.add("- Up since " + WHEN.format(now.boot()) + " (" + Rules.uptime(now) + ").");
            Rules.sinceBoot(day, now).ifPresent(atBoot -> out.add("- Windows kernel memory: " + of(now.kernel()) + " now, " + of(atBoot)
                + " at the first sample after that restart (" + signed(now.kernel() - atBoot) + ")."));
        }
        out.addAll(SensorLines.lines(day));
        var copies = now.apps().stream().filter(a -> a.count() >= MANY_COPIES).map(a -> a.name() + " (" + a.count() + ")").toList();
        if (!copies.isEmpty()) out.add("- Apps running in many copies at once (each copy has its own overhead): " + String.join(", ", copies) + ".");
        if (alerts.stream().anyMatch(a -> a.cause() == Cause.KERNEL_LEAK)) out.add("- **Restart suggested** when it suits you: Windows' own memory has grown and only a restart gives it back.");
        out.addAll(List.of("", "## Largest apps now (memory of its own, and the change over the period above)", ""));
        for (var a : now.apps().stream().limit(12).toList()) out.add(app(a, Growth.find(day.getFirst(), a.name())));
        out.addAll(meanings(now));
        return String.join("\n", out) + "\n";
    }

    static List<String> meanings(Sample now) {
        if (MAC) return List.of("", "## What the figures mean", "",
            "- Installed RAM: " + of(now.total()) + ". Free for programs counts cached files, which macOS gives up when needed.",
            "- macOS compresses idle memory first and writes to disk (swap) after that.",
            "- An app's own memory counts all its processes together, compressed memory included.");
        return List.of("", "## What the figures mean", "",
            "- Installed RAM: " + of(now.total()) + ". Free for programs is what they can still get without using the disk.",
            "- Promised to programs can be in RAM or on disk (the pagefile). The limit here is " + of(now.commitLimit()) + ".",
            "- Memory held by Windows and drivers appears in no app list, Task Manager's included.",
            "- An app's own memory counts all its processes together.");
    }

    static String verdict(List<Alert> alerts) {
        if (alerts.isEmpty()) return "No problem found by the checks.";
        return switch (alerts.getFirst().cause()) {
            case KERNEL_LEAK -> "**Likely a kernel leak:** Windows itself or a driver is holding memory.";
            case APP_GROWING -> "**Likely one app leaking:** its memory only goes up.";
            case TOO_MUCH_OPEN -> "**Likely too much open at once** for the installed RAM.";
            case HEAT -> "**Something is working hard:** an app is keeping the CPU or the graphics card busy, which is what makes the fan loud.";
            case DISK_LOW -> "**A drive is nearly full.**";
        };
    }

    static String line(String label, List<Sample> day, ToLongFunction<Sample> f) {
        var stats = day.stream().mapToLong(f).summaryStatistics();
        return "- " + label + ": now " + of(f.applyAsLong(day.getLast())) + ", average " + of((long) stats.getAverage())
            + ", lowest " + of(stats.getMin()) + ", highest " + of(stats.getMax());
    }

    static String change(long bytes) { return Math.abs(bytes) < MB ? ", no change" : ", " + signed(bytes); }

    static String app(AppUse a, AppUse before) {
        return "- " + a.name() + (a.count() > 1 ? " (" + a.count() + " processes)" : "") + ": " + of(a.privateBytes())
            + (before == null ? ", not in the first sample's list" : change(a.privateBytes() - before.privateBytes()))
            + (a.handles() > 0 ? ", " + a.handles() + " handles" : "");
    }
}
