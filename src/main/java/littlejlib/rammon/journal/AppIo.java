package littlejlib.rammon.journal;

/// One app's file I/O in bytes per second, all processes summed. It counts every file, pipe and network transfer the app issued, not only disk.
public record AppIo(String name, int processes, double readBps, double writeBps) {}
