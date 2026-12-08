package littlejlib.rammon.web.page;

import littlejlib.rammon.picture.Kind;
import littlejlib.rammon.picture.Node;

import java.util.ArrayList;

/** Reads what TreeJson writes. */
final class Tree {

    final String text;
    int at;

    Tree(String text) { this.text = text; }

    static Node parse(String text) { return new Tree(text).node(); }

    Node node() {
        skip("{\"l\":");
        var label = string();
        skip(",\"b\":");
        var from = at;
        while (Character.isDigit(text.charAt(at))) at++;
        var bytes = Long.parseLong(text.substring(from, at));
        skip(",\"k\":");
        var kind = Kind.valueOf(string());
        skip(",\"n\":");
        var note = string();
        skip(",\"c\":[");
        var children = new ArrayList<Node>();
        while (text.charAt(at) != ']') {
            children.add(node());
            if (text.charAt(at) == ',') at++;
        }
        skip("]}");
        return new Node(label, bytes, kind, note, children);
    }

    void skip(String expected) {
        if (!text.startsWith(expected, at)) throw new IllegalArgumentException("unexpected data at " + at);
        at += expected.length();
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
