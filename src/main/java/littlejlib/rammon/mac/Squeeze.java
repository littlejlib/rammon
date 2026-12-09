package littlejlib.rammon.mac;

import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;
import java.util.ArrayList;
import java.util.Locale;
import java.util.Random;

/// Takes memory until macOS reports pressure, then gives it all back. macOS compresses idle apps to make room.
/// Stops early when swap starts to grow, after a minute, or at 90% of installed RAM.
final class Squeeze {

    static final long CHUNK = 256L << 20, SWAP_LIMIT = 256L << 20, MOST_NANOS = 60_000_000_000L;

    static final String WARNING = "Experimental, and not as good as trimming on Windows.\n\n"
        + "rammon takes memory until macOS says it is short, then gives it back. That pushes macOS to compress what idle apps hold. "
        + "It cannot choose an app, nothing is truly freed, and the Mac may feel slow while it runs and while apps wake up again. "
        + "Do not run it during a call or a recording.";

    static String run() throws InterruptedException {
        var before = Vm.read();
        var block = new byte[1 << 20];
        new Random().nextBytes(block);
        var random = MemorySegment.ofArray(block);
        var started = System.nanoTime();
        var held = new ArrayList<Arena>();
        var stopped = "reached 90% of installed RAM";
        long taken = 0;
        try {
            while (taken + CHUNK <= before.total() / 10 * 9) {
                var now = Vm.read();
                if (now.level() >= 2) { stopped = "macOS reported memory pressure"; break; }
                if (now.swapUsed() - before.swapUsed() > SWAP_LIMIT) { stopped = "macOS started using the disk"; break; }
                if (System.nanoTime() - started > MOST_NANOS) { stopped = "a minute passed"; break; }
                var arena = Arena.ofShared();
                held.add(arena);
                var chunk = arena.allocate(CHUNK);
                // random bytes do not compress, so macOS has to find room among the other apps
                for (long at = 0; at < CHUNK; at += block.length) MemorySegment.copy(random, 0, chunk, at, block.length);
                taken += CHUNK;
            }
            Thread.sleep(3000);
        } finally {
            held.forEach(Arena::close);
        }
        Thread.sleep(2000);
        return result(before, Vm.read(), taken, stopped);
    }

    static String result(Vm before, Vm after, long taken, String stopped) {
        return String.format(Locale.ROOT, "Squeeze done (%s after taking %.1f GB).%nFree memory: %.1f GB before, %.1f GB now.%nCompressed: %.1f GB before, %.1f GB now.",
            stopped, gb(taken), gb(before.free()), gb(after.free()), gb(before.compressed()), gb(after.compressed()));
    }

    static double gb(long bytes) { return bytes / (double) (1L << 30); }
}
