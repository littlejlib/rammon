package littlejlib.rammon.journal;

import java.time.Duration;
import java.time.Instant;
import java.util.*;

import static littlejlib.rammon.journal.Cause.*;
import static littlejlib.rammon.journal.Size.*;

/// Level alerts for CPU, GPU and disk: a condition must hold for its whole duration before it is raised, and ends the moment it stops.
/// Call observe() about once a minute.
public final class Heat {

    static final int APP_CPU = 250, APP_GPU = 400, GPU_TEMP = 85;
    static final Duration APP_FOR = Duration.ofMinutes(5), TEMP_FOR = Duration.ofMinutes(3);
    static final long FLOOR = 10 * GB;

    final Map<String, Instant> since = new HashMap<>();

    public List<Alert> observe(Sensors s, Instant now) { return observe(s, now, List.of()); }

    public List<Alert> observe(Sensors s, Instant now, List<Watch> watches) {
        var holding = new LinkedHashMap<String, Duration>();
        var alerts = new HashMap<String, Alert>();
        for (var a : s.busy()) {
            if (a.name().equals("System") || a.name().equals("Idle")) continue;
            if (a.cpu() >= APP_CPU) add(holding, alerts, "cpu:" + a.name(), APP_FOR, cpu(a, s));
            if (a.gpu() >= APP_GPU) add(holding, alerts, "gpu:" + a.name(), APP_FOR, gpu(a));
        }
        if (s.gpuTempC() >= GPU_TEMP) add(holding, alerts, "gputemp", TEMP_FOR, new Alert("gputemp", HEAT, "The graphics card is at " + s.gpuTempC() + " C",
            "It has been at " + GPU_TEMP + " C or more for " + TEMP_FOR.toMinutes() + " minutes.", "Run rammon gpu to see which app is using it, and keep the laptop's vents clear."));
        for (var v : s.volumes()) if (v.free() < Math.max(FLOOR, v.total() / 20))
            add(holding, alerts, "free:" + v.root(), Duration.ZERO, new Alert("free:" + v.root(), DISK_LOW, v.root() + " has only " + of(v.free()) + " free",
                of(v.free()) + " of " + of(v.total()) + " is free.", "Clear caches and temp files, or move large folders to another drive. Run rammon disk map " + v.root() + " to see what fills it."));
        for (var w : watches) watch(w, s, holding, alerts);
        since.keySet().retainAll(holding.keySet());
        var out = new ArrayList<Alert>();
        holding.forEach((key, needed) -> {
            var from = since.computeIfAbsent(key, k -> now);
            if (Duration.between(from, now).compareTo(needed) >= 0) out.add(alerts.get(key));
        });
        return out;
    }

    static void watch(Watch w, Sensors s, Map<String, Duration> holding, Map<String, Alert> alerts) {
        var key = "watch:" + w.kind() + ":" + w.target();
        var needed = Duration.ofMinutes(w.minutes());
        switch (w.kind()) {
            case "free" -> s.volumes().stream().filter(v -> v.root().equalsIgnoreCase(w.target()) && v.free() < (long) w.limit() * GB).findFirst().ifPresent(v ->
                add(holding, alerts, key, Duration.ZERO, new Alert(key, DISK_LOW, "Watch: " + v.root() + " has " + of(v.free()) + " free", of(v.free()) + " is below your " + w.limit() + " GB watch.", "Run rammon disk map " + v.root())));
            case "cpu" -> s.busy().stream().filter(a -> a.name().equalsIgnoreCase(w.target()) && a.cpu() >= w.limit()).findFirst().ifPresent(a ->
                add(holding, alerts, key, needed, new Alert(key, HEAT, "Watch: " + a.name() + " is above " + Sensors.percent(w.limit()) + " CPU", a.name() + " is using " + Sensors.percent(a.cpu()) + " of the whole CPU, above your watch for " + w.minutes() + " minutes.", "See the apps with: rammon cpu")));
            case "gpu" -> s.busy().stream().filter(a -> a.name().equalsIgnoreCase(w.target()) && a.gpu() >= w.limit()).findFirst().ifPresent(a ->
                add(holding, alerts, key, needed, new Alert(key, HEAT, "Watch: " + a.name() + " is above " + Sensors.percent(w.limit()) + " GPU", a.name() + " is using " + Sensors.percent(a.gpu()) + " of the graphics card, above your watch for " + w.minutes() + " minutes.", "See the apps with: rammon gpu")));
            default -> { }
        }
    }

    static void add(Map<String, Duration> holding, Map<String, Alert> alerts, String key, Duration needed, Alert alert) {
        holding.put(key, needed);
        alerts.put(key, alert);
    }

    static Alert cpu(AppLoad a, Sensors s) {
        var clock = s.maxMhz() > 0 ? String.format(Locale.ROOT, ", clock %.1f of %.1f GHz", s.mhz() / 1000.0, s.maxMhz() / 1000.0) : "";
        return new Alert("cpu:" + a.name(), HEAT, a.name() + " keeps the CPU busy", a.name() + " has used " + Sensors.percent(a.cpu())
            + " of the whole CPU for " + APP_FOR.toMinutes() + " minutes" + clock + ". This is what makes a laptop fan loud.",
            "If you are not using it, close or restart it. See the apps with: rammon cpu");
    }

    static Alert gpu(AppLoad a) {
        return new Alert("gpu:" + a.name(), HEAT, a.name() + " keeps the graphics card busy", a.name() + " has used " + Sensors.percent(a.gpu())
            + " of the graphics card for " + APP_FOR.toMinutes() + " minutes.", "If you are not using it, close or restart it. See the apps with: rammon gpu");
    }
}
