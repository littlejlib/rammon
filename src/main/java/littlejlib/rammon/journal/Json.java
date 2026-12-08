package littlejlib.rammon.journal;

import java.util.ArrayList;
import java.util.LinkedHashMap;

/** Reads the JSON the journal writes: objects, arrays, strings, whole numbers. */
public final class Json {

    final String text;
    int at;

    Json(String text) { this.text = text; }

    public static Object parse(String text) { return new Json(text).value(); }

    static String quote(String s) {
        var out = new StringBuilder("\"");
        for (var c : s.toCharArray()) {
            if (c == '"' || c == '\\') out.append('\\').append(c);
            else if (c < ' ') out.append(String.format("\\u%04x", (int) c));
            else out.append(c);
        }
        return out.append('"').toString();
    }

    Object value() {
        return switch (text.charAt(at)) {
            case '"' -> string();
            case '{' -> object();
            case '[' -> array();
            default -> number();
        };
    }

    Object object() {
        var map = new LinkedHashMap<String, Object>();
        at++;
        while (!take('}')) {
            var key = string();
            at++;
            map.put(key, value());
            take(',');
        }
        return map;
    }

    Object array() {
        var list = new ArrayList<>();
        at++;
        while (!take(']')) {
            list.add(value());
            take(',');
        }
        return list;
    }

    Long number() {
        var from = at;
        while (at < text.length() && "-0123456789".indexOf(text.charAt(at)) >= 0) at++;
        return Long.parseLong(text.substring(from, at));
    }

    boolean take(char c) {
        if (text.charAt(at) != c) return false;
        at++;
        return true;
    }

    String string() {
        var out = new StringBuilder();
        for (at++; text.charAt(at) != '"'; at++) {
            if (text.charAt(at) != '\\') out.append(text.charAt(at));
            else if (text.charAt(++at) == 'u') {
                out.append((char) Integer.parseInt(text.substring(at + 1, at + 5), 16));
                at += 4;
            } else out.append(text.charAt(at));
        }
        at++;
        return out.toString();
    }
}
