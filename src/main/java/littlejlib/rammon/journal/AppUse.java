package littlejlib.rammon.journal;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/** All processes of one name added together; started is the oldest of them. */
public record AppUse(String name, int count, long privateBytes, long workingSet, long handles, Instant started) {

    static List<AppUse> top(List<ProcessInfo> processes, int limit) {
        return processes.stream().filter(p -> p.pid() != 0 && !p.name().isEmpty())
            .collect(Collectors.toMap(ProcessInfo::name,
                p -> new AppUse(p.name(), 1, p.privateBytes(), p.workingSet(), p.handles(), p.started()), AppUse::plus))
            .values().stream().sorted(Comparator.comparingLong(AppUse::privateBytes).reversed()).limit(limit).toList();
    }

    AppUse plus(AppUse o) {
        return new AppUse(name, count + o.count, privateBytes + o.privateBytes, workingSet + o.workingSet, handles + o.handles,
            started.isBefore(o.started) ? started : o.started);
    }
}
