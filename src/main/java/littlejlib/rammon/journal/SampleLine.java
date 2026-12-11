package littlejlib.rammon.journal;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** The one-line JSON form of a Sample. */
final class SampleLine {

    static String write(Sample s) {
        return "{\"time\":" + Json.quote(s.time().toString()) + ",\"total\":" + s.total() + ",\"available\":" + s.available()
            + ",\"committed\":" + s.committed() + ",\"commitLimit\":" + s.commitLimit() + ",\"pagedPool\":" + s.pagedPool()
            + ",\"nonPagedPool\":" + s.nonPagedPool() + ",\"tokens\":" + s.tokens() + ",\"boot\":" + Json.quote(s.boot().toString())
            + ",\"compressed\":" + s.compressed() + ",\"apps\":"
            + s.apps().stream().map(SampleLine::app).collect(Collectors.joining(",", "[", "]")) + "}";
    }

    static String app(AppUse a) {
        return "{\"name\":" + Json.quote(a.name()) + ",\"count\":" + a.count() + ",\"privateBytes\":" + a.privateBytes()
            + ",\"workingSet\":" + a.workingSet() + ",\"handles\":" + a.handles() + ",\"started\":" + Json.quote(a.started().toString()) + "}";
    }

    static Sample read(String line) {
        var m = (Map<?, ?>) Json.parse(line);
        var apps = ((List<?>) m.get("apps")).stream().map(o -> (Map<?, ?>) o).map(a -> new AppUse((String) a.get("name"),
            (int) number(a, "count"), number(a, "privateBytes"), number(a, "workingSet"), number(a, "handles"), time(a, "started"))).toList();
        return new Sample(time(m, "time"), number(m, "total"), number(m, "available"), number(m, "committed"),
            number(m, "commitLimit"), number(m, "pagedPool"), number(m, "nonPagedPool"), number(m, "tokens"),
            m.containsKey("boot") ? time(m, "boot") : Instant.EPOCH, m.containsKey("compressed") ? number(m, "compressed") : -1, apps);
    }

    static long number(Map<?, ?> m, String key) { return (Long) m.get(key); }

    static Instant time(Map<?, ?> m, String key) { return Instant.parse((String) m.get(key)); }
}
