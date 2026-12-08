package littlejlib.rammon.journal;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static littlejlib.rammon.journal.Cause.*;
import static littlejlib.rammon.journal.Size.*;

/** What is wrong right now. history is oldest first and ends with the latest sample. */
final class Rules {

    static final long MANY_TOKENS = 200_000;
    static final String KERNEL_ADVICE = "No app list will show this memory. Restart (Restart, not Shut down) to get it back, "
        + "and install pending Windows updates. If it climbs again, give the saved alert file to someone technical or an AI assistant: its last section shows what is holding the memory.";
    static final String TOKEN_ADVICE = "Install the latest Windows updates, then Restart. One known cause on some Windows 11 builds is "
        + "every program started from Git Bash leaving a token behind (git-for-windows issue 6471).";

    static List<Alert> check(List<Sample> history) {
        if (history.isEmpty()) return List.of();
        var now = history.getLast();
        var out = new ArrayList<Alert>();
        kernel(history, now).ifPresent(out::add);
        if (now.tokens() >= MANY_TOKENS) out.add(new Alert("tokens", KERNEL_LEAK, "Windows is leaking security tokens",
            now.tokens() + " tokens are alive; a few thousand is usual.", TOKEN_ADVICE));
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
        return Optional.empty();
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
