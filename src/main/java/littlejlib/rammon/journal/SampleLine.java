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
            + s.apps().stream().map(SampleLine::app).collect(Collectors.joining(",", "[", "]")) + (s.sensors().known() ? ",\"sensors\":" + sensors(s.sensors()) : "") + "}";
    }

    static String app(AppUse a) {
        return "{\"name\":" + Json.quote(a.name()) + ",\"count\":" + a.count() + ",\"privateBytes\":" + a.privateBytes()
            + ",\"workingSet\":" + a.workingSet() + ",\"handles\":" + a.handles() + ",\"started\":" + Json.quote(a.started().toString()) + "}";
    }

    static String sensors(Sensors s) {
        return "{\"cpu\":" + s.cpu() + ",\"gpu\":" + s.gpu() + ",\"gpuTemp\":" + s.gpuTempC() + ",\"mhz\":" + s.mhz() + ",\"maxMhz\":" + s.maxMhz()
            + ",\"busy\":" + s.busy().stream().map(a -> "{\"name\":" + Json.quote(a.name()) + ",\"cpu\":" + a.cpu() + ",\"gpu\":" + a.gpu() + "}").collect(Collectors.joining(",", "[", "]"))
            + thermal(s.thermal()) + ",\"volumes\":" + s.volumes().stream().map(v -> "{\"root\":" + Json.quote(v.root()) + ",\"free\":" + v.free() + ",\"total\":" + v.total() + "}").collect(Collectors.joining(",", "[", "]")) + "}";
    }

    static Sensors sensors(Map<?, ?> m) {
        if (!m.containsKey("sensors")) return Sensors.NONE;
        var s = (Map<?, ?>) m.get("sensors");
        return new Sensors((int) number(s, "cpu"), (int) number(s, "gpu"), (int) number(s, "gpuTemp"), (int) number(s, "mhz"), (int) number(s, "maxMhz"),
            ((List<?>) s.get("busy")).stream().map(o -> (Map<?, ?>) o).map(a -> new AppLoad((String) a.get("name"), (int) number(a, "cpu"), (int) number(a, "gpu"))).toList(),
            ((List<?>) s.get("volumes")).stream().map(o -> (Map<?, ?>) o).map(v -> new Volume((String) v.get("root"), number(v, "free"), number(v, "total"))).toList(),
            thermal(s));
    }

    static String thermal(Thermal t) {
        return ",\"cpuTemp\":" + t.cpuC() + ",\"zoneTemp\":" + t.zoneC() + ",\"passiveLimit\":" + t.passiveLimit() + ",\"diskTemp\":" + t.diskC()
            + ",\"cpuMilliWatts\":" + t.cpuMilliWatts() + ",\"fastestMhz\":" + t.fastestMhz() + ",\"limited\":" + (t.limited() ? 1 : 0) + ",\"gpuHeatSlowed\":" + (t.gpuSlowedByHeat() ? 1 : 0);
    }

    static Thermal thermal(Map<?, ?> s) {
        if (!s.containsKey("cpuTemp")) return Thermal.NONE;
        return new Thermal((int) number(s, "cpuTemp"), (int) number(s, "zoneTemp"), (int) number(s, "passiveLimit"), (int) number(s, "diskTemp"),
            (int) number(s, "cpuMilliWatts"), (int) number(s, "fastestMhz"), number(s, "limited") == 1, number(s, "gpuHeatSlowed") == 1);
    }

    static Sample read(String line) {
        var m = (Map<?, ?>) Json.parse(line);
        var apps = ((List<?>) m.get("apps")).stream().map(o -> (Map<?, ?>) o).map(a -> new AppUse((String) a.get("name"),
            (int) number(a, "count"), number(a, "privateBytes"), number(a, "workingSet"), number(a, "handles"), time(a, "started"))).toList();
        return new Sample(time(m, "time"), number(m, "total"), number(m, "available"), number(m, "committed"),
            number(m, "commitLimit"), number(m, "pagedPool"), number(m, "nonPagedPool"), number(m, "tokens"),
            m.containsKey("boot") ? time(m, "boot") : Instant.EPOCH, m.containsKey("compressed") ? number(m, "compressed") : -1, apps, sensors(m));
    }

    static long number(Map<?, ?> m, String key) { return (Long) m.get(key); }

    static Instant time(Map<?, ?> m, String key) { return Instant.parse((String) m.get(key)); }
}
