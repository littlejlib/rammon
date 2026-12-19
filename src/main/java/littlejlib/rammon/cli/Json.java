package littlejlib.rammon.cli;

import java.util.*;
import java.util.stream.*;

/// Enough JSON for the command output: maps, lists, strings, numbers and booleans. Plain ASCII, so that no console or pipe can spoil a name.
public final class Json {

    public static String of(Object value) {
        return switch (value) {
            case null -> "null";
            case Map<?, ?> m -> m.entrySet().stream().map(e -> of(e.getKey().toString()) + ":" + of(e.getValue())).collect(Collectors.joining(",", "{", "}"));
            case List<?> l -> l.stream().map(Json::of).collect(Collectors.joining(",", "[", "]"));
            case Number n -> n.toString();
            case Boolean b -> b.toString();
            default -> quote(value.toString());
        };
    }

    static String quote(String s) {
        return s.chars().mapToObj(c -> c == '"' || c == '\\' ? "\\" + (char) c : c < 32 || c > 126 ? String.format("\\u%04x", c) : String.valueOf((char) c))
            .collect(Collectors.joining("", "\"", "\""));
    }

    public static Map<String, Object> map(Object... pairs) {
        var m = new LinkedHashMap<String, Object>();
        for (var i = 0; i < pairs.length; i += 2) m.put((String) pairs[i], pairs[i + 1]);
        return m;
    }

    static long mb(long bytes) { return Math.round(bytes / 1048576.0); }
}
