package littlejlib.rammon.guard;

import java.util.*;

/// A JSON value that remembers where it sits in the text, so a file can be edited without rewriting the rest of it.
final class JsonSpan {

    final char kind;
    final int start, end;
    final List<String> keys = new ArrayList<>();
    final List<JsonSpan> kids = new ArrayList<>();

    JsonSpan(char kind, int start, int end) {
        this.kind = kind;
        this.start = start;
        this.end = end;
    }

    JsonSpan get(String key) {
        var i = keys.indexOf(key);
        return i < 0 ? null : kids.get(i);
    }

    static String quote(String s) { return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\""; }

    String raw(String text) { return text.substring(start, end); }

    static JsonSpan parse(String text) {
        var p = new Parser(text);
        p.skip();
        var v = p.value();
        p.skip();
        if (p.i != text.length()) throw new IllegalArgumentException("text after the JSON value at " + p.i);
        return v;
    }

    private static final class Parser {
        final String s;
        int i;

        Parser(String s) { this.s = s; i = s.startsWith("﻿") ? 1 : 0; }

        void skip() { while (i < s.length() && Character.isWhitespace(s.charAt(i))) i++; }

        JsonSpan value() {
            if (i >= s.length()) throw new IllegalArgumentException("unexpected end");
            var c = s.charAt(i);
            return switch (c) {
                case '{' -> container('{', '}');
                case '[' -> container('[', ']');
                case '"' -> { var a = i; string(); yield new JsonSpan('s', a, i); }
                default -> { var a = i; while (i < s.length() && ",]} \t\r\n".indexOf(s.charAt(i)) < 0) i++; yield new JsonSpan('p', a, i); }
            };
        }

        void string() {
            i++;
            while (s.charAt(i) != '"') i += s.charAt(i) == '\\' ? 2 : 1;
            i++;
        }

        JsonSpan container(char open, char close) {
            var a = i++;
            var keys = new ArrayList<String>();
            var kids = new ArrayList<JsonSpan>();
            skip();
            while (s.charAt(i) != close) {
                if (open == '{') {
                    var k = i;
                    string();
                    keys.add(s.substring(k + 1, i - 1));
                    skip();
                    if (s.charAt(i++) != ':') throw new IllegalArgumentException("colon expected at " + (i - 1));
                    skip();
                }
                kids.add(value());
                skip();
                if (s.charAt(i) == ',') { i++; skip(); }
                else if (s.charAt(i) != close) throw new IllegalArgumentException("comma expected at " + i);
            }
            i++;
            var v = new JsonSpan(open, a, i);
            v.keys.addAll(keys);
            v.kids.addAll(kids);
            return v;
        }
    }
}
