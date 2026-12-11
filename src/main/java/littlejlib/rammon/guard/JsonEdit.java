package littlejlib.rammon.guard;

/// Text edits at the places a JsonSpan names; everything outside the edit stays byte for byte.
final class JsonEdit {

    static String replace(String text, JsonSpan at, String with) { return text.substring(0, at.start) + with + text.substring(at.end); }

    static String addElement(String text, JsonSpan container, String key, String value) {
        var member = key == null ? value : JsonSpan.quote(key) + ": " + value;
        if (container.kids.isEmpty()) return text.substring(0, container.start + 1) + member + text.substring(container.end - 1);
        var last = container.kids.getLast();
        return text.substring(0, last.end) + "," + indent(text, last.start) + member + text.substring(last.end);
    }

    static String remove(String text, JsonSpan container, int index) {
        var kids = container.kids;
        var kid = kids.get(index);
        if (kids.size() == 1) return text.substring(0, container.start + 1) + text.substring(container.end - 1);
        if (index < kids.size() - 1) return text.substring(0, start(text, container, index)) + text.substring(start(text, container, index + 1));
        return text.substring(0, kids.get(index - 1).end) + text.substring(kid.end);
    }

    /// Where the entry begins, including its key.
    private static int start(String text, JsonSpan container, int index) {
        var kid = container.kids.get(index);
        if (container.kind == '[') return kid.start;
        var key = text.lastIndexOf('"', text.lastIndexOf('"', kid.start - 1) - 1);
        return key;
    }

    /// The line break and indentation in front of a value, so a new neighbour lines up with it.
    private static String indent(String text, int at) {
        var i = at;
        while (i > 0 && (text.charAt(i - 1) == ' ' || text.charAt(i - 1) == '\t')) i--;
        return i > 0 && text.charAt(i - 1) == '\n' ? text.substring(i - (i > 1 && text.charAt(i - 2) == '\r' ? 2 : 1), at) : " ";
    }
}
