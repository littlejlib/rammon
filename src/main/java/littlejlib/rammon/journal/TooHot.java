package littlejlib.rammon.journal;

import java.time.Duration;
import java.util.*;

import static littlejlib.rammon.journal.Cause.HEAT;

/// The temperature levels rammon guards, and the alert for each one that is passed. They sit well below the point where the
/// hardware protects itself, because that point is about surviving today, not about solder joints and fans lasting years.
public final class TooHot {

    public static final int CPU = 90, GPU = 80, DISK = 75;

    static final Duration FOR = Duration.ofMinutes(3);
    static final String HELD = "heldback";
    static final Set<String> KEYS = Set.of("cputemp", "gputemp", "disktemp", "throttle", "gpuslow");

    static List<Alert> check(Sensors s) {
        var t = s.thermal();
        var out = new ArrayList<Alert>();
        if (s.gpuTempC() >= GPU) out.add(at("gputemp", "The graphics card", s.gpuTempC(), GPU, "Run rammon gpu to see which app is using it. For long AI jobs use: rammon run -- <command>, which pauses the job while it cools."));
        if (t.processorC() >= CPU) out.add(at("cputemp", "The processor", t.processorC(), CPU, "Run rammon cpu to see which app is busy, and keep the vents clear."));
        if (t.diskC() >= DISK) out.add(at("disktemp", "A disk", t.diskC(), DISK, "Run rammon sensors to see which disk, pause heavy copying, and keep the vents clear."));
        if (t.throttled()) out.add(new Alert("throttle", HEAT, "Windows is slowing the processor to cool it",
            "It allows " + t.passiveLimit() + "% of full speed, and has for " + FOR.toMinutes() + " minutes.", "Close what is busy (rammon cpu), and keep the vents clear."));
        if (t.gpuSlowedByHeat()) out.add(new Alert("gpuslow", HEAT, "The graphics card is slowing itself because of heat",
            "Its driver has reported this for " + FOR.toMinutes() + " minutes.", "Stop or pause what is using it (rammon gpu)."));
        if (s.heldBack()) out.add(new Alert(HELD, HEAT, "The processor is held below its speed", held(s)
            + " It has been busy like this for " + FOR.toMinutes() + " minutes.", "Usual causes: heat (dust, dried thermal paste, blocked vents), a weak charger, or a power mode."));
        return out;
    }

    public static String held(Sensors s) {
        return String.format(Locale.ROOT, "Its fastest core runs at %.1f of %.1f GHz although there is work%s.", s.thermal().fastestMhz() / 1000.0, s.maxMhz() / 1000.0,
            s.thermal().processorC() >= 0 ? ", at " + s.thermal().processorC() + " C" : "");
    }

    static Alert at(String key, String what, int now, int level, String advice) {
        return new Alert(key, HEAT, what + " is at " + now + " C", "It has been at " + level + " C or more for " + FOR.toMinutes() + " minutes.", advice);
    }
}
