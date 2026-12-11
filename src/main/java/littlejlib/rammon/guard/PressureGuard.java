package littlejlib.rammon.guard;

import littlejlib.rammon.*;
import littlejlib.rammon.cli.Trim;
import littlejlib.rammon.journal.*;

import java.io.IOException;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.Collectors;

/// Every minute: total RAM at the soft level trims Claude Code; still at the hard level trims the next biggest apps.
/// Off switch: the marker file `guard.off`. Writes `guard-status.json` for the hook and `guard.log`.
public final class PressureGuard {

    static final String CLAUDE = "claude";
    static final int OTHERS_PER_TICK = 3;

    final MemoryProbe memory;
    final ProcessProbe processes;
    final Trimmer trimmer;
    final AudioProbe audio;
    final Path dir;
    final Path off, status, log, never;

    public PressureGuard(MemoryProbe memory, ProcessProbe processes, Trimmer trimmer, AudioProbe audio, Path dir) {
        this.memory = memory;
        this.processes = processes;
        this.trimmer = trimmer;
        this.audio = audio;
        this.dir = dir;
        off = dir.resolve("guard.off");
        status = dir.resolve("guard-status.json");
        log = dir.resolve("guard.log");
        never = dir.resolve("never-trim.txt");
    }

    public static Path statusFile(Path dir) { return dir.resolve("guard-status.json"); }

    public void start() {
        var timer = Executors.newSingleThreadScheduledExecutor(Thread.ofPlatform().daemon().name("pressure-guard").factory());
        timer.scheduleWithFixedDelay(() -> {
            try { tick(System.currentTimeMillis()); }
            catch (Throwable t) { t.printStackTrace(); }
        }, 5, 60, TimeUnit.SECONDS);
    }

    public GuardStatus tick(long nowMs) throws IOException, InterruptedException {
        var levels = GuardSettings.load(dir.resolve("guard.txt"));
        var action = "none";
        var pct = memory.read().percent();
        if (pct >= levels.soft()) {
            if (Files.exists(off)) action = "off";
            else if (audio.active()) action = "sound active, not trimmed";
            else action = trimAll(pct, levels);
            if (!action.equals("none") && !action.equals("off")) note(pct + "% " + action);
        }
        var all = processes.snapshot();
        var pids = Trim.pids(all, CLAUDE);
        var claudes = all.stream().filter(p -> pids.contains(p.pid())).sorted(Comparator.comparingLong(ProcessInfo::privateWorkingSet).reversed())
            .map(p -> new long[]{p.pid(), p.privateWorkingSet() >> 20}).toList();
        var result = new GuardStatus(nowMs, memory.read().percent(), levels, action, claudes);
        result.write(status);
        return result;
    }

    String trimAll(int pct, GuardSettings levels) throws IOException, InterruptedException {
        var done = new ArrayList<String>();
        if (ClaudeTrim.run(processes, trimmer, never) > 0) done.add(CLAUDE);
        var now = memory.read().percent();
        if (now >= levels.hard()) {
            for (var app : biggest()) {
                if (memory.read().percent() < levels.hard() || done.size() > OTHERS_PER_TICK) break;
                if (Trim.run(processes, trimmer, app, false, 0, never, true).exit() == 0) done.add(app);
            }
        }
        return done.isEmpty() ? "nothing to trim" : "trimmed " + String.join(", ", done);
    }

    List<String> biggest() {
        return processes.snapshot().stream().filter(p -> p.pid() != 0 && !p.name().isEmpty())
            .collect(Collectors.groupingBy(PressureGuard::app, Collectors.summingLong(ProcessInfo::privateWorkingSet)))
            .entrySet().stream().filter(e -> !e.getKey().equals(CLAUDE)).sorted(Map.Entry.<String, Long>comparingByValue().reversed())
            .map(Map.Entry::getKey).limit(8).toList();
    }

    static String app(ProcessInfo p) {
        var n = p.name().toLowerCase(Locale.ROOT);
        return n.endsWith(".exe") ? n.substring(0, n.length() - 4) : n;
    }

    void note(String line) {
        try { Files.writeString(log, LocalDateTime.now().withNano(0) + " " + line + "\n", StandardOpenOption.CREATE, StandardOpenOption.APPEND); }
        catch (IOException e) { e.printStackTrace(); }
    }
}
