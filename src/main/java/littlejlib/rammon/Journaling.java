package littlejlib.rammon;

import littlejlib.rammon.journal.*;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.*;
import java.time.Instant;
import java.util.concurrent.*;
import java.util.function.Consumer;

/// Runs the journal in the resident app: a sample every 30 minutes off the UI thread, unless switched off.
public final class Journaling {

    static final long FIRST_SECONDS = 30, PERIOD_SECONDS = 1800, HEAT_FIRST_SECONDS = 90, HEAT_PERIOD_SECONDS = 60;

    final Journal journal;
    final Path dir = Journal.defaultDir(), off = dir.resolve("journal.off");

    public Journaling(Journal journal) { this.journal = journal; }

    public void start(Consumer<Alert> alert, Runnable sampled) {
        var timer = Executors.newSingleThreadScheduledExecutor(Thread.ofPlatform().daemon().name("journal").factory());
        timer.scheduleWithFixedDelay(() -> {
            if (!on()) return;
            try {
                journal.tick(Instant.now()).forEach(alert);
                sampled.run();
            } catch (Throwable t) { t.printStackTrace(); }
        }, FIRST_SECONDS, PERIOD_SECONDS, TimeUnit.SECONDS);
        timer.scheduleWithFixedDelay(() -> {
            if (!on()) return;
            try { journal.heat(Instant.now()).forEach(alert); }
            catch (Throwable t) { t.printStackTrace(); }
        }, HEAT_FIRST_SECONDS, HEAT_PERIOD_SECONDS, TimeUnit.SECONDS);
    }

    /** Uptime, tokens and compression from the latest sample, for the tray menu. */
    public java.util.List<String> glance() { return journal.glance(Instant.now()); }

    public boolean on() { return !Files.exists(off); }

    public void toggle() {
        try {
            Files.createDirectories(dir);
            if (on()) Files.createFile(off);
            else Files.delete(off);
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }

    /// The title of the latest alert nobody has opened yet, or null. Kept on disk across restarts.
    public String unseen() {
        try { return Files.exists(dir.resolve("unseen.txt")) ? Files.readString(dir.resolve("unseen.txt")).strip() : null; }
        catch (IOException e) { return null; }
    }

    public void unseen(String title) {
        try {
            Files.createDirectories(dir);
            if (title == null) Files.deleteIfExists(dir.resolve("unseen.txt"));
            else Files.writeString(dir.resolve("unseen.txt"), title);
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }

    public Path alerts() {
        try { return Files.createDirectories(dir.resolve("alerts")); }
        catch (IOException e) { throw new UncheckedIOException(e); }
    }
}
