package littlejlib.rammon;

/// Memory the system has moved to disk, in bytes: the page files on Windows, swap on a Mac.
public record Swap(long total, long used) {}
