package littlejlib.rammon;

/// The OS side of trimming.
public interface Trimmer {
    /// Moves a process's pages out of RAM; false when the OS does not allow it.
    boolean trim(long pid);

    /// The process owning the window in front, or 0.
    long foregroundPid();
}
