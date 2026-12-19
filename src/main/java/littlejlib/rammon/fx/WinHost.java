package littlejlib.rammon.fx;

import littlejlib.rammon.*;
import littlejlib.rammon.journal.ProcessInfo;
import littlejlib.rammon.journal.win.*;
import littlejlib.rammon.picture.AppGroups;
import littlejlib.rammon.picture.win.WinRamPicture;
import littlejlib.rammon.win.*;

import java.util.List;
import java.util.stream.Collectors;

import static littlejlib.rammon.fx.Snapshot.size;

final class WinHost implements Host {

    @Override public String name() { return "Windows"; }

    @Override public String swapName() { return "Page file"; }

    @Override public String ownName() { return "Committed"; }

    @Override public String keys() {
        return "Tab map/list · Arrows choose · Enter opens · Backspace back · type to filter (/ from the map) · Menu key actions · Del end · "
            + "F8 end app · F6 trim · F4 location · F9 properties · F10 copy · S page file (on map) · F5 refresh · Esc hides";
    }

    @Override public Snapshot read() {
        var processes = new WinProcessProbe().snapshot();
        var stats = new WinMemoryProbe().read();
        var pageFile = WinPageFile.read();
        return new Snapshot(WinRamPicture.tree(processes), AppGroups.of(processes), WinRamPicture.roles(processes), stats,
            new Swap(pageFile.total(), pageFile.used()), "Committed " + size(stats.committed()) + " of " + size(stats.commitLimit()));
    }

    @Override public String path(long pid) { return WinProcessActions.path(pid); }

    @Override public String commandLine(long pid) { return WinRamPicture.commandLine(pid); }

    @Override public String refusal(ProcessInfo p) {
        return Protection.reason(p, WinProcessActions.critical(p.pid()), ProcessHandle.current().pid());
    }

    @Override public String endWarning(Target t) { return "Unsaved work in it is lost."; }

    /// Only a process that is still the one listed: Windows reuses process numbers.
    @Override public String end(Target t, List<ProcessInfo> chosen) {
        var now = new WinProcessProbe().snapshot().stream().collect(Collectors.toMap(ProcessInfo::pid, ProcessInfo::started, (a, b) -> a));
        var failed = chosen.stream().filter(p -> p.started().equals(now.get(p.pid())))
            .filter(p -> !WinProcessActions.end(p.pid())).count();
        return failed == 0 ? null : failed + " could not be ended. Windows denied access: they may run as administrator or have just closed.";
    }

    @Override public String reclaimLabel() { return "Trim: move idle memory out of RAM"; }

    @Override public String reclaimQuestion(Target t) { return null; }

    @Override public String reclaim(Target t) {
        var trimmer = new WinTrimmer();
        var done = t.processes().stream().filter(p -> trimmer.trim(p.pid())).count();
        return done == t.processes().size() ? null : "Trimmed " + done + " of " + t.processes().size() + " processes.";
    }

    @Override public String revealLabel() { return "Open file location"; }

    @Override public void reveal(String path) { WinProcessActions.reveal(path); }

    @Override public String propertiesLabel() { return "Windows properties"; }

    @Override public void fileProperties(String path) { WinProcessActions.fileProperties(path); }
}
