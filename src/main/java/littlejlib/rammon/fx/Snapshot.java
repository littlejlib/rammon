package littlejlib.rammon.fx;

import littlejlib.rammon.MemoryStats;
import littlejlib.rammon.journal.ProcessInfo;
import littlejlib.rammon.journal.win.WinPageFile;
import littlejlib.rammon.journal.win.WinProcessProbe;
import littlejlib.rammon.picture.AppGroups;
import littlejlib.rammon.picture.Node;
import littlejlib.rammon.picture.win.WinRamPicture;
import littlejlib.rammon.win.WinMemoryProbe;

import java.util.List;
import java.util.Map;

/// Everything the window shows, read at one moment, off the UI thread.
record Snapshot(Node tree, Map<String, List<ProcessInfo>> apps, Map<Long, String> roles, MemoryStats stats, WinPageFile swap) {

    static Snapshot take() {
        var processes = new WinProcessProbe().snapshot();
        return new Snapshot(WinRamPicture.tree(processes), AppGroups.of(processes), WinRamPicture.roles(processes),
            new WinMemoryProbe().read(), WinPageFile.read());
    }

    static String size(long bytes) {
        return bytes < 1L << 30 ? (bytes >> 20) + " MB" : String.format("%.1f GB", bytes / (double) (1L << 30));
    }
}
