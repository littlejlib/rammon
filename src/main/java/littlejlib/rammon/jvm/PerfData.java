package littlejlib.rammon.jvm;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.*;

/// The counters a HotSpot JVM publishes in its hsperfdata file: longs and strings by name. Read-only, nothing is attached.
public final class PerfData {

    static final int MAGIC = 0xcafec0c0;

    /// An empty map when the file is not a finished hsperfdata file (the JVM may still be starting).
    public static Map<String, Object> parse(byte[] file) {
        var out = new LinkedHashMap<String, Object>();
        if (file.length < 32 || ByteBuffer.wrap(file).getInt(0) != MAGIC || file[7] == 0) return out;
        var b = ByteBuffer.wrap(file).order(file[4] == 0 ? ByteOrder.BIG_ENDIAN : ByteOrder.LITTLE_ENDIAN);
        var at = b.getInt(24);
        for (var i = b.getInt(28); i > 0 && at >= 32 && at + 20 <= file.length; i--) {
            var length = b.getInt(at);
            var name = text(file, at + b.getInt(at + 4), file.length);
            var vector = b.getInt(at + 8);
            var dataAt = at + b.getInt(at + 16);
            if (length <= 0) break;
            if ((char) file[at + 12] == 'J' && vector == 0 && dataAt + 8 <= file.length) out.put(name, b.getLong(dataAt));
            else if ((char) file[at + 12] == 'B' && dataAt >= 0 && dataAt + vector <= file.length) out.put(name, text(file, dataAt, dataAt + vector));
            at += length;
        }
        return out;
    }

    static String text(byte[] file, int from, int to) {
        var end = from;
        while (end < to && file[end] != 0) end++;
        return new String(file, from, end - from, java.nio.charset.StandardCharsets.UTF_8);
    }
}
