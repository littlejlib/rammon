package littlejlib.rammon.fx;

import littlejlib.rammon.MemoryStats;
import littlejlib.rammon.Swap;
import littlejlib.rammon.journal.ProcessInfo;
import littlejlib.rammon.picture.Node;

import java.util.List;
import java.util.Map;

/// Everything the window shows, read at one moment, off the UI thread. `note` is the system's own last figure in the header.
public record Snapshot(Node tree, Map<String, List<ProcessInfo>> apps, Map<Long, String> roles, MemoryStats stats, Swap swap, String note) {

    public static String size(long bytes) {
        return bytes < 1L << 30 ? (bytes >> 20) + " MB" : String.format("%.1f GB", bytes / (double) (1L << 30));
    }
}
