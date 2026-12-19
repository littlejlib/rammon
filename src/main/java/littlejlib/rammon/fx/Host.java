package littlejlib.rammon.fx;

import littlejlib.rammon.journal.ProcessInfo;

import java.util.List;

/// What the window needs from the operating system. Only `read`, `end` and `reclaim` may take long; they run off the UI thread.
public interface Host {

    /// The system's name as the texts use it.
    String name();

    String swapName();

    /// The second figure of a process, beside what it holds in RAM.
    String ownName();

    String keys();

    Snapshot read();

    /// Null when the system does not let us see it.
    String path(long pid);

    String commandLine(long pid);

    /// Why this process must not be ended, or null when it may be.
    String refusal(ProcessInfo p);

    /// What ending it can cost, for the question before it.
    String endWarning(Target t);

    /// Null when all went, otherwise what to tell the user. `chosen` leaves out the protected processes of the target.
    String end(Target t, List<ProcessInfo> chosen);

    /// F6: the system's own way to get an app's memory back.
    String reclaimLabel();

    /// The question to ask first, or null to go ahead at once.
    String reclaimQuestion(Target t);

    String reclaim(Target t);

    String revealLabel();

    void reveal(String path);

    String propertiesLabel();

    void fileProperties(String path);
}
