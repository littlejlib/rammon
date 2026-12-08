package littlejlib.rammon.journal;

import java.time.Duration;
import java.util.List;
import java.util.Objects;

import static littlejlib.rammon.journal.Size.*;

/** An app that gained 1.5 GB over some five hours, with no extra processes and hardly ever falling: likely a leak, not use. */
final class Growth {

    static final int MIN_SAMPLES = 10;
    static final long MIN_MINUTES = 300, GAIN = 3 * GB / 2;

    static List<Alert> check(List<Sample> history) {
        var now = history.getLast();
        var recent = history.stream().filter(s -> Duration.between(s.time(), now.time()).toHours() < 6).toList();
        if (recent.size() < MIN_SAMPLES || Duration.between(recent.getFirst().time(), now.time()).toMinutes() < MIN_MINUTES) return List.of();
        return now.apps().stream().filter(a -> steady(recent, a)).map(a -> alert(recent, a)).toList();
    }

    static Alert alert(List<Sample> recent, AppUse a) {
        var gained = a.privateBytes() - find(recent.getFirst(), a.name()).privateBytes();
        var hours = Duration.between(recent.getFirst().time(), recent.getLast().time()).toHours();
        return new Alert("growing:" + a.name(), Cause.APP_GROWING, a.name() + " keeps growing",
            "It gained " + of(gained) + " in " + hours + " hours and is at " + of(a.privateBytes()) + ".",
            "Restart " + a.name() + " when convenient. If it grows again, report it to its maker.");
    }

    static boolean steady(List<Sample> recent, AppUse now) {
        var series = recent.stream().map(s -> find(s, now.name())).toList();
        if (series.stream().anyMatch(Objects::isNull)) return false;
        if (now.privateBytes() - series.getFirst().privateBytes() < GAIN) return false;
        if (series.stream().anyMatch(a -> a.count() > series.getFirst().count() || !a.started().equals(series.getFirst().started()))) return false;
        var peak = 0L;
        for (var a : series) {
            if (a.privateBytes() < peak - peak / 20) return false;
            peak = Math.max(peak, a.privateBytes());
        }
        return true;
    }

    static AppUse find(Sample s, String name) {
        return s.apps().stream().filter(a -> a.name().equals(name)).findFirst().orElse(null);
    }
}
