package littlejlib.rammon.journal;

import littlejlib.rammon.MemoryProbe;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/** tick() every 30 minutes records, checks and returns only newly raised alerts. */
public final class Journal {

    static final int APPS_KEPT = 25;
    static final Duration WEEK = Duration.ofDays(7), DAY = Duration.ofHours(24);

    final MemoryProbe memory;
    final ProcessProbe processes;
    final PoolProbe pool;
    final Path dir;
    final JournalFiles files;
    final Heat heat = new Heat();
    final Watches watches;
    volatile Sensors live = Sensors.NONE;
    SensorProbe sensors = () -> Sensors.NONE;
    volatile Sample latest;

    /** Adds the CPU, GPU and disk sensors to every sample and to heat(). */
    public Journal withSensors(SensorProbe probe) {
        sensors = probe;
        return this;
    }

    /** About once a minute: reads the sensors and returns the newly raised level alerts (CPU, GPU, disk). */
    public List<Alert> heat(Instant now) {
        var v = seen();
        var s = v.sensors();
        live = s;
        Brief.write(dir, memory.read(), v, processes.snapshot(), now.toEpochMilli());
        var active = heat.observe(s, now, watches.active(now));
        HeatAdvice.write(dir, active, now.toEpochMilli());
        return new AlertState(dir).fresh(active, now);
    }

    /** The lines the tray menu shows from the latest sample: uptime and the two figures that grow with it. Empty before the first sample. */
    public List<String> glance(Instant now) {
        var s = latest;
        var out = new java.util.ArrayList<>(s == null ? List.<String>of() : Rules.glance(s, now));
        out.addAll(Rules.hot(live));
        return out;
    }

    public Journal(MemoryProbe memory, ProcessProbe processes, PoolProbe pool, Path dir) {
        this.memory = memory;
        this.processes = processes;
        this.pool = pool;
        this.dir = dir;
        files = new JournalFiles(dir);
        watches = new Watches(dir);
    }

    /// The samples of the last `span`, oldest first.
    public List<Sample> samples(Duration span, Instant now) { return files.last(span, now); }

    public static Path defaultDir() { return Path.of(System.getProperty("user.home"), "littlejlib", "rammon"); }

    public List<Alert> tick(Instant now) {
        var m = memory.read();
        var tags = pool.tags();
        var tokens = tags.stream().filter(t -> t.tag().equals("Toke")).mapToLong(PoolTag::live).findFirst().orElse(-1);
        var all = processes.snapshot();
        var boot = all.stream().filter(p -> p.pid() == 4 && p.started().isAfter(Instant.EPOCH)).map(ProcessInfo::started).findFirst().orElse(Instant.EPOCH);
        var compressed = all.stream().filter(p -> p.name().equals("Memory Compression")).mapToLong(ProcessInfo::workingSet).findFirst().orElse(-1);
        var sample = new Sample(now, m.total(), m.available(), m.committed(), m.commitLimit(), m.pagedPool(), m.nonPagedPool(),
            tokens, boot, compressed, AppUse.top(all, APPS_KEPT), sensed());
        files.append(sample);
        latest = sample;
        var active = Rules.check(files.last(WEEK, now));
        var fresh = new AlertState(dir).fresh(active, now);
        if (!fresh.isEmpty()) evidence(now, active, tags);
        return fresh;
    }

    /** Used bytes per volume at the first sample of the current boot, from the journal; empty when the boot or the sensors were not recorded. */
    public Map<String, Long> usedAtBoot(Instant now) {
        var week = files.last(WEEK, now);
        if (week.isEmpty() || !week.getLast().bootKnown()) return Map.of();
        var boot = week.getLast().boot();
        return week.stream().filter(s -> s.boot().equals(boot) && s.sensors().known()).findFirst()
            .map(s -> s.sensors().volumes().stream().collect(java.util.stream.Collectors.toMap(Volume::root, v -> v.total() - v.free(), (a, b) -> a))).orElse(Map.of());
    }

    Sensors sensed() { return seen().sensors(); }

    /** A failing sensor must never stop the memory journal. */
    Vitals seen() {
        try { return sensors.vitals(); } catch (RuntimeException | LinkageError e) { return new Vitals(Sensors.NONE, new GpuUse(List.of(), Map.of(), List.of())); }
    }

    /** The report over what is already recorded; it takes no new sample. */
    public String report(Instant now) {
        return Report.write(files.last(DAY, now), Rules.check(files.last(WEEK, now)));
    }

    void evidence(Instant now, List<Alert> active, List<PoolTag> tags) {
        var top = PoolTag.table(tags, 15);
        try {
            var folder = Files.createDirectories(dir.resolve("alerts"));
            Files.writeString(folder.resolve(now.toString().substring(0, 19).replace(":", "") + "Z.md"),
                Report.write(files.last(DAY, now), active) + (top.isEmpty() ? "" : "\n## For a technical helper: what holds Windows' own memory\n\n"
                    + "Each line is a kernel pool tag, a 4-letter label for the part that asked for the memory (Toke = security tokens).\n\n" + String.join("\n", top) + "\n"));
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }
}
