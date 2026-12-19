package littlejlib.rammon.cli;

import littlejlib.rammon.journal.*;

import java.util.*;

import static littlejlib.rammon.cli.Json.map;

/// `rammon sensors`: every temperature readable without elevation. An unknown one is left out of the text and is -1 in JSON, never guessed.
public final class SensorsCmd {

    static final String NOT_READ = "fan speeds (they need administrator rights)";

    public static String run(Vitals v, Map<Integer, Integer> disks, boolean json) {
        var s = v.sensors();
        var t = s.thermal();
        if (json) return Json.of(map("cpuDieC", t.cpuC(), "thermalZoneC", t.zoneC(), "cpuMilliWatts", t.cpuMilliWatts(), "fastestCoreMhz", t.fastestMhz(),
            "ratedMhz", s.maxMhz(), "processorLimitFlag", t.limited(), "heldBack", s.heldBack(), "passiveLimitPercent", t.passiveLimit(), "throttled", t.throttled(),
            "gpus", v.graphics().adapters().stream().map(a -> Now.gpu(a, v)).toList(),
            "disks", disks.entrySet().stream().map(d -> map("disk", d.getKey(), "tempC", d.getValue())).toList(), "notRead", NOT_READ));
        var out = new ArrayList<String>();
        if (t.cpuC() >= 0) out.add("Processor die: " + t.cpuC() + " C");
        if (t.zoneC() >= 0) out.add("Thermal zone: " + t.zoneC() + " C");
        if (t.cpuMilliWatts() >= 0) out.add(String.format(Locale.ROOT, "Processor power: %.1f W", t.cpuMilliWatts() / 1000.0));
        out.add("Processor speed: " + (t.throttled() ? "Windows allows " + t.passiveLimit() + "% to cool it" : s.heldBack() ? "held back. " + TooHot.held(s)
            : t.limited() ? "the processor reports a limit, but there is too little work to tell whether it matters" : "not limited"));
        for (var a : v.graphics().adapters()) if (a.tempC() >= 0) out.add("Graphics " + a.name() + ": " + a.tempC() + " C"
            + (a.sensors().slowdownC() > 0 ? ", slows itself at " + a.sensors().slowdownC() + " C" : "") + (a.sensors().slowedBy().isEmpty() ? "" : ", NOW SLOWED by " + a.sensors().slowedBy()));
        disks.forEach((disk, c) -> out.add("Disk " + disk + ": " + c + " C"));
        out.add("Not read: " + NOT_READ);
        return String.join("\n", out);
    }
}
