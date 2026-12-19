package littlejlib.rammon.journal;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static littlejlib.rammon.journal.Size.of;

/// The report's CPU, GPU and disk section: one line per sensor, from the samples that carry sensors.
final class SensorLines {

    static List<String> lines(List<Sample> day) {
        var taken = day.stream().filter(s -> s.sensors().known()).toList();
        if (taken.isEmpty()) return List.of();
        var now = taken.getLast().sensors();
        var out = new ArrayList<>(List.of("", "## CPU, GPU and disk (" + taken.size() + " samples)", ""));
        out.add("- CPU: now " + Sensors.percent(now.cpu()) + ", " + range(taken, Sensors::cpu) + (now.maxMhz() > 0
            ? String.format(java.util.Locale.ROOT, ", clock %.1f of %.1f GHz", now.mhz() / 1000.0, now.maxMhz() / 1000.0) : ""));
        if (now.gpu() >= 0) out.add("- Graphics card: now " + Sensors.percent(now.gpu()) + ", " + range(taken, Sensors::gpu)
            + (now.gpuTempC() >= 0 ? ", " + now.gpuTempC() + " C now, highest " + taken.stream().mapToInt(s -> s.sensors().gpuTempC()).max().getAsInt() + " C" : ""));
        if (now.thermal().processorC() >= 0) out.add("- Processor temperature: now " + now.thermal().processorC() + " C, highest " + taken.stream().mapToInt(s -> s.sensors().thermal().processorC()).max().getAsInt() + " C"
            + (taken.stream().anyMatch(s -> s.sensors().thermal().throttled()) ? ", Windows slowed it to cool it at least once" : ""));
        var held = taken.stream().filter(s -> s.sensors().heldBack()).count();
        if (held > 0) out.add("- The processor was held below its speed in " + held + " of " + taken.size() + " samples (heat, charger or power mode)");
        if (now.thermal().diskC() >= 0) out.add("- Hottest disk: now " + now.thermal().diskC() + " C, highest " + taken.stream().mapToInt(s -> s.sensors().thermal().diskC()).max().getAsInt() + " C");
        var busy = now.busy().stream().limit(5).map(a -> a.name() + " " + Sensors.percent(a.cpu()) + (a.gpu() >= 50 ? " (graphics " + Sensors.percent(a.gpu()) + ")" : "")).collect(Collectors.joining(", "));
        if (!busy.isEmpty()) out.add("- Busiest apps at the last sample: " + busy);
        for (var v : now.volumes()) out.add("- " + v.root() + ": " + of(v.free()) + " free of " + of(v.total()) + ", lowest " + of(lowest(taken, v.root())));
        return out;
    }

    static String range(List<Sample> taken, java.util.function.ToIntFunction<Sensors> f) {
        var stats = IntStream.range(0, taken.size()).map(i -> f.applyAsInt(taken.get(i).sensors())).summaryStatistics();
        return "average " + Sensors.percent((int) stats.getAverage()) + ", highest " + Sensors.percent(stats.getMax());
    }

    static long lowest(List<Sample> taken, String root) {
        return taken.stream().flatMap(s -> s.sensors().volumes().stream()).filter(v -> v.root().equals(root)).mapToLong(Volume::free).min().orElse(0);
    }
}
