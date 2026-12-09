package littlejlib.rammon.journal.win;

import java.lang.foreign.MemorySegment;

import static java.lang.foreign.ValueLayout.JAVA_INT;

/// All page files together, in bytes.
public record WinPageFile(long total, long used) {

    static final int PAGE_FILE_INFORMATION = 18;
    static final long PAGE = 4096;

    public static WinPageFile read() { return new SystemQuery(PAGE_FILE_INFORMATION).read(WinPageFile::parse); }

    /// Entries of NextEntryOffset, TotalSize, TotalInUse (all ULONG, in pages); with no page file the first is all zero.
    static WinPageFile parse(MemorySegment b) {
        long total = 0, used = 0, at = 0;
        while (true) {
            total += Integer.toUnsignedLong(b.get(JAVA_INT, at + 4)) * PAGE;
            used += Integer.toUnsignedLong(b.get(JAVA_INT, at + 8)) * PAGE;
            var next = b.get(JAVA_INT, at);
            if (next == 0) return new WinPageFile(total, used);
            at += next;
        }
    }
}
