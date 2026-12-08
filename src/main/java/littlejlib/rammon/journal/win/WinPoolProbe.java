package littlejlib.rammon.journal.win;

import littlejlib.rammon.journal.PoolProbe;
import littlejlib.rammon.journal.PoolTag;

import java.lang.foreign.MemorySegment;
import java.util.ArrayList;
import java.util.List;

import static java.lang.foreign.ValueLayout.*;
import static java.nio.charset.StandardCharsets.US_ASCII;

/** Kernel pool use by tag; needs no elevation. 64-bit layout. */
public final class WinPoolProbe implements PoolProbe {

    static final int POOL_TAG_INFORMATION = 22, FIRST = 8, ENTRY = 40;

    final SystemQuery query = new SystemQuery(POOL_TAG_INFORMATION);

    @Override public List<PoolTag> tags() { return query.read(WinPoolProbe::parse); }

    static List<PoolTag> parse(MemorySegment buffer) {
        var count = buffer.get(JAVA_INT, 0);
        var list = new ArrayList<PoolTag>(count);
        for (var i = 0; i < count; i++) {
            var e = buffer.asSlice(FIRST + (long) i * ENTRY, ENTRY);
            var live = Integer.toUnsignedLong(e.get(JAVA_INT, 4) - e.get(JAVA_INT, 8))
                + Integer.toUnsignedLong(e.get(JAVA_INT, 24) - e.get(JAVA_INT, 28));
            list.add(new PoolTag(new String(e.asSlice(0, 4).toArray(JAVA_BYTE), US_ASCII), e.get(JAVA_LONG, 16), e.get(JAVA_LONG, 32), live));
        }
        return list;
    }
}
