package littlejlib.rammon.guard;

import littlejlib.rammon.Trimmer;
import littlejlib.rammon.cli.Trim;
import littlejlib.rammon.journal.ProcessProbe;

import java.io.IOException;
import java.nio.file.*;

/// Trims every Claude Code process directly. `Trim.run` leaves the whole tree of the app in front alone, and Claude Code
/// sessions all live inside the terminal in front, so it would never trim them; a command line program has no window to stutter.
final class ClaudeTrim {

    /// How many processes were trimmed; 0 when `claude` is in the never-trim file.
    static int run(ProcessProbe processes, Trimmer trimmer, Path neverFile) throws IOException {
        if (Files.exists(neverFile) && Files.readAllLines(neverFile).stream().anyMatch(l -> l.strip().toLowerCase().replaceAll("\\.exe$", "").equals("claude"))) return 0;
        var front = trimmer.foregroundPid();
        var n = 0;
        for (var pid : Trim.pids(processes.snapshot(), "claude")) if (pid != front && trimmer.trim(pid)) n++;
        return n;
    }
}
