package littlejlib.rammon.web;

import littlejlib.rammon.picture.Node;

import java.util.stream.Collectors;

/** The picture's tree as compact JSON: l label, b bytes, k kind, n note, c children. */
final class TreeJson {

    static String of(Node node) {
        return "{\"l\":" + quote(node.label()) + ",\"b\":" + node.bytes() + ",\"k\":" + quote(node.kind().name()) + ",\"n\":" + quote(node.note())
            + ",\"c\":" + node.children().stream().map(TreeJson::of).collect(Collectors.joining(",", "[", "]")) + "}";
    }

    static String quote(String s) {
        var out = new StringBuilder("\"");
        for (var c : s.toCharArray()) {
            if (c == '"' || c == '\\') out.append('\\').append(c);
            else if (c < ' ') out.append(String.format("\\u%04x", (int) c));
            else out.append(c);
        }
        return out.append('"').toString();
    }
}
