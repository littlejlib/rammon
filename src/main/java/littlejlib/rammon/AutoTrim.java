package littlejlib.rammon;

import littlejlib.rammon.cli.Trim;
import littlejlib.rammon.journal.*;

import java.io.IOException;
import java.nio.file.*;
import java.time.*;
import java.util.concurrent.*;

/// Trims one app once after it has been out of front for three minutes, unless sound is playing or
/// recording, or its advisor says it is busy. Off switch: the marker file `autotrim.off`.
public final class AutoTrim {

    static final String APP = "vivaldi";
    static final Duration IDLE = Duration.ofMinutes(3);
    static final long PERIOD_SECONDS = 15;

    final ProcessProbe processes;
    final Trimmer trimmer;
    final AudioProbe audio;
    final Advisor advisor = new Advisor("cdpg", "busy", APP, "--json");
    final Path dir = Journal.defaultDir(), off = dir.resolve("autotrim.off"), log = dir.resolve("autotrim.log");
    final IdlePeriod period = new IdlePeriod(IDLE);
    ScheduledExecutorService timer;

    public AutoTrim(ProcessProbe processes, Trimmer trimmer, AudioProbe audio) {
        this.processes = processes;
        this.trimmer = trimmer;
        this.audio = audio;
    }

    public void start(Runnable trimmed) {
        timer = Executors.newSingleThreadScheduledExecutor(Thread.ofPlatform().daemon().name("autotrim").factory());
        timer.scheduleWithFixedDelay(() -> {
            try { if (check(Instant.now())) trimmed.run(); }
            catch (Throwable t) { t.printStackTrace(); }
        }, PERIOD_SECONDS, PERIOD_SECONDS, TimeUnit.SECONDS);
    }

    boolean check(Instant now) throws IOException, InterruptedException {
        if (!on()) return false;
        var all = processes.snapshot();
        var running = Trim.pids(all, APP);
        if (!period.due(now, !running.isEmpty(), running.contains(trimmer.foregroundPid()))) return false;
        if (audio.active() || advisor.busy()) return false;
        var outcome = Trim.run(processes, trimmer, APP, false, 0, dir.resolve("never-trim.txt"), true);
        period.done();
        write(outcome.text());
        for (var minutes : new int[]{1, 10})
            timer.schedule(() -> write("{\"after_minutes\":" + minutes + ",\"inRamMB\":" + inRam() + "}"), minutes, TimeUnit.MINUTES);
        return true;
    }

    long inRam() {
        var all = processes.snapshot();
        var pids = Trim.pids(all, APP);
        return all.stream().filter(p -> pids.contains(p.pid())).mapToLong(ProcessInfo::privateWorkingSet).sum() >> 20;
    }

    void write(String line) {
        try {
            Files.createDirectories(dir);
            Files.writeString(log, LocalDateTime.now().withNano(0) + " " + line + "\n", StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) { e.printStackTrace(); }
    }

    public boolean on() { return !Files.exists(off); }

    public void toggle() { Marker.toggle(off); }
}
