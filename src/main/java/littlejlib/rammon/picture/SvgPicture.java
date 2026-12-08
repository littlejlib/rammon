package littlejlib.rammon.picture;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The tree as one static SVG image. */
public final class SvgPicture {

    static final int W = 1800, H = 1000, TOP = 86, BOTTOM = 34;
    static final double CHAR = 0.56;

    public static String draw(Node root, String when) {
        var out = new ArrayList<String>();
        out.add("<svg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 " + W + " " + H + "' width='100%' height='100%' "
            + "font-family='Segoe UI, sans-serif' fill='#fff'>");
        out.add("<rect width='" + W + "' height='" + H + "' fill='" + Kind.ALL.color + "'/>");
        out.add(text(14, 38, 30, "RAM " + size(root.bytes()) + " installed, " + when, true));
        out.add(text(14, 68, 19, summary(root), false));
        var areas = Squarify.layout(root.children(), new Rect(4, TOP, W - 8, H - TOP - BOTTOM));
        for (var i = 0; i < areas.size(); i++) block(out, root.children().get(i), areas.get(i), 0);
        out.add(text(14, H - 11, 15, "Area is size. Apps show private working set (their own memory in RAM now). "
            + "Shared memory belongs to no single app, so it is in its own block. Hover a block for its figure.", false));
        out.add("</svg>");
        return String.join("\n", out) + "\n";
    }

    static String summary(Node root) {
        return String.join("   |   ", root.children().stream().map(n -> n.label() + " " + size(n.bytes())).toList());
    }

    static void block(List<String> out, Node n, Rect r, int depth) {
        out.add(String.format(Locale.ROOT, "<g><title>%s: %s %s</title><rect x='%.1f' y='%.1f' width='%.1f' height='%.1f' fill='%s' "
            + "fill-opacity='%s' stroke='#101216' stroke-width='%s'/>", escape(n.label()), size(n.bytes()), escape(n.note()),
            r.x(), r.y(), r.w(), r.h(), n.kind().color, depth == 0 ? "1" : "0.85", depth == 0 ? "5" : "1.5"));
        var head = 0.0;
        if (!n.children().isEmpty() && r.h() > 60 && r.w() > 80) {
            head = depth == 0 ? 34 : 22;
            title(out, n, r, head);
        }
        if (n.children().isEmpty() || r.h() - head < 24 || r.w() < 30) {
            if (head == 0) label(out, n, r);
        } else {
            var areas = Squarify.layout(n.children(), new Rect(r.x() + 3, r.y() + head + 1, r.w() - 6, r.h() - head - 4));
            for (var i = 0; i < areas.size(); i++) block(out, n.children().get(i), areas.get(i), depth + 1);
        }
        out.add("</g>");
    }

    static void title(List<String> out, Node n, Rect r, double head) {
        var font = head * 0.66;
        out.add(text(r.x() + 7, r.y() + head * 0.72, font, fit(n.label() + "  " + size(n.bytes()), r.w() - 12, font), true));
    }

    /** Name over size, as large as the block allows; nothing when it cannot be read. */
    static void label(List<String> out, Node n, Rect r) {
        var font = Math.min(30, Math.min(r.w() / (Math.max(6, n.label().length()) * CHAR + 1), r.h() / 2.8));
        font = Math.max(font, 11);
        if (r.h() < 15 || r.w() < 40) return;
        out.add(text(r.x() + 5, r.y() + font + 2, font, fit(n.label(), r.w() - 8, font), true));
        if (r.h() > font * 2.3) out.add(text(r.x() + 5, r.y() + font * 2.1 + 2, font * 0.85, fit(size(n.bytes()), r.w() - 8, font * 0.85), false));
        if (r.h() > font * 4 && !n.note().isEmpty()) out.add(text(r.x() + 5, r.y() + font * 3.1 + 2, 13, fit(n.note(), r.w() - 8, 13), false));
    }

    static String fit(String s, double width, double font) {
        var chars = (int) (width / (font * CHAR));
        return s.length() <= chars ? s : chars < 3 ? "" : s.substring(0, chars - 1) + "…";
    }

    static String text(double x, double y, double font, String s, boolean bold) {
        return String.format(Locale.ROOT, "<text x='%.1f' y='%.1f' font-size='%.1f'%s>%s</text>", x, y, font,
            bold ? " font-weight='600'" : "", escape(s));
    }

    static String size(long bytes) {
        return bytes >= 1L << 30 ? String.format(Locale.ROOT, "%.1f GB", bytes / (double) (1L << 30)) : (bytes >> 20) + " MB";
    }

    static String escape(String s) { return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("'", "&apos;"); }
}
