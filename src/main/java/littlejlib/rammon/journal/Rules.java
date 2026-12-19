package littlejlib.rammon.journal;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static littlejlib.rammon.journal.Cause.*;
import static littlejlib.rammon.journal.Size.*;

/** What is wrong right now. history is oldest first and ends with the latest sample. */
final class Rules {

    /** A fresh boot has about 4,500; 50,500 was seen after 2.5 days (PRP 0009), so this is a level, not a rate. */
    static final long MANY_TOKENS = 15_000;
    /** Kernel pool above the first figure of this boot by this much is slow growth, even when no hour shows a jump. */
    static final long POOL_RISE = 3 * GB / 2;
    static final String KERNEL_ADVICE = "No app list will show this memory. Restart (Restart, not Shut down) to get it back, "
        + "and install pending Windows updates. If it climbs again, give the saved alert file to someone technical or an AI assistant: its last section shows what is holding the memory.";
    static final String TOKEN_ADVICE = "Install the latest Windows updates, then Restart. One known cause on some Windows 11 builds is "
        + "every program started from Git Bash leaving a token behind (git-for-windows issue 6471).";

    static List<Alert> check(List<Sample> history) {
        if (history.isEmpty()) return List.of();
        var now = history.getLast();
        var out = new ArrayList<Alert>();
        kernel(history, now).ifPresent(out::add);
        if (now.tokens() >= MANY_TOKENS) out.add(new Alert("tokens", KERNEL_LEAK, "Windows security tokens are piling up",
            now.tokens() + " tokens are alive" + up(now) + "; about 4,500 is usual after a restart.", TOKEN_ADVICE));
        low(history, now).ifPresent(out::add);
        out.addAll(Growth.check(history));
        return out;
    }

    static Optional<Alert> kernel(List<Sample> history, Sample now) {
        var limit = Math.max(3 * GB, now.total() / 5);
        var held = history.stream().filter(s -> Duration.between(s.time(), now.time()).toMinutes() <= 65).mapToLong(Sample::kernel).min().orElse(0);
        if (held >= limit) return Optional.of(kernelAlert(now, of(limit) + " or more is high for this PC."));
        var lowest = history.stream().filter(s -> Duration.between(s.time(), now.time()).toHours() >= 24)
            .mapToLong(Sample::kernel).min();
        if (lowest.isPresent() && held >= 5 * GB / 2 && held >= 2 * lowest.getAsLong())
            return Optional.of(kernelAlert(now, "It was " + of(lowest.getAsLong()) + " within the last week."));
        var atBoot = sinceBoot(history, now);
        if (atBoot.isPresent() && now.kernel() - atBoot.getAsLong() >= POOL_RISE)
            return Optional.of(kernelAlert(now, "It has grown by " + of(now.kernel() - atBoot.getAsLong()) + " since " + of(atBoot.getAsLong()) + " at the first sample after the last restart" + up(now) + "."));
        return Optional.empty();
    }

    /** The lowest kernel pool of the samples taken since the machine last started; empty when the boot time is not recorded. */
    static java.util.OptionalLong sinceBoot(List<Sample> history, Sample now) {
        if (!now.bootKnown()) return java.util.OptionalLong.empty();
        return history.stream().filter(s -> s.boot().equals(now.boot())).mapToLong(Sample::kernel).min();
    }

    /** " after 2 days 3 hours up", or "" when the boot time is not recorded. */
    static String up(Sample now) { return now.bootKnown() ? " after " + uptime(now) + " up" : ""; }

    static String uptime(Sample now) {
        var d = Duration.between(now.boot(), now.time());
        return d.toDays() > 0 ? d.toDays() + " d " + d.toHoursPart() + " h" : d.toHours() + " h " + d.toMinutesPart() + " min";
    }

    /** Tray menu lines: how long Windows has been up, and the figures that grow with it. */
    static List<String> glance(Sample s, Instant now) {
        var out = new ArrayList<String>();
        if (s.bootKnown()) out.add("Up " + uptime(new Sample(now, 0, 0, 0, 0, 0, 0, s.tokens(), s.boot(), s.compressed(), List.of())));
        if (s.tokens() >= 0) out.add("Security tokens " + String.format(java.util.Locale.ROOT, "%,d", s.tokens()) + (s.tokens() >= MANY_TOKENS ? " (high, restart)" : ""));
        if (s.compressed() >= 0) out.add("Compressed memory " + of(s.compressed()));
        return out;
    }

    /** Tray menu lines from the latest minute: the total CPU and graphics use, the card temperature, and what is hot right now. */
    static List<String> hot(Sensors s) {
        if (!s.known()) return List.of();
        var out = new ArrayList<String>();
        out.add("CPU " + Sensors.percent(s.cpu()) + (s.maxMhz() > 0 ? String.format(java.util.Locale.ROOT, ", clock %.1f of %.1f GHz", s.mhz() / 1000.0, s.maxMhz() / 1000.0) : "")
            + (s.gpu() >= 0 ? "   GPU " + Sensors.percent(s.gpu()) + (s.gpuTempC() >= 0 ? " " + s.gpuTempC() + " C" : "") : ""));
        if (s.thermal().processorC() >= 0) out.add("Processor " + s.thermal().processorC() + " C" + (s.thermal().throttled() || s.heldBack() ? String.format(java.util.Locale.ROOT, ", held back to %.1f GHz", s.thermal().fastestMhz() / 1000.0) : ""));
        if (s.thermal().diskC() >= 0) out.add("Disk " + s.thermal().diskC() + " C");
        s.busy().stream().filter(a -> a.cpu() >= 50 || a.gpu() >= 100).limit(3).forEach(a -> out.add("  hot: " + a.name() + " CPU " + Sensors.percent(a.cpu()) + (a.gpu() >= 100 ? ", GPU " + Sensors.percent(a.gpu()) : "")));
        s.volumes().stream().filter(v -> v.free() < Math.max(20 * GB, v.total() / 10)).forEach(v -> out.add(v.root() + " " + of(v.free()) + " free"));
        return out;
    }

    static Alert kernelAlert(Sample now, String why) {
        return new Alert("kernel", KERNEL_LEAK, "Windows kernel memory is " + of(now.kernel()), why, KERNEL_ADVICE);
    }

    static Optional<Alert> low(List<Sample> history, Sample now) {
        var recent = history.stream().filter(s -> Duration.between(s.time(), now.time()).toMinutes() <= 65).toList();
        if (recent.size() < 3 || Duration.between(recent.getFirst().time(), now.time()).toMinutes() < 50 || !recent.stream().allMatch(s -> s.available() < s.total() * 8 / 100)) return Optional.empty();
        var biggest = now.apps().stream().limit(3).map(a -> a.name() + " " + of(a.privateBytes())).toList();
        return Optional.of(new Alert("low", TOO_MUCH_OPEN, "RAM has been nearly full for a while",
            of(now.available()) + " of " + of(now.total()) + " is available.",
            "Close or restart what you are not using. Largest now: " + String.join(", ", biggest) + "."));
    }
}
