package littlejlib.rammon.fx;

import littlejlib.rammon.journal.ProcessInfo;

import java.util.List;

/// What an action applies to: one process, or every process of an app.
public record Target(String app, List<ProcessInfo> processes, boolean wholeApp) {

    String title() {
        if (wholeApp) return app + " (" + processes.size() + (processes.size() == 1 ? " process)" : " processes)");
        return app + ", PID " + processes.getFirst().pid();
    }

    long inRam() { return processes.stream().mapToLong(ProcessInfo::privateWorkingSet).sum(); }
}
