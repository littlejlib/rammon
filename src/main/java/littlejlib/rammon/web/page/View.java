package littlejlib.rammon.web.page;

import littlejlib.rammon.picture.Node;
import littlejlib.rammon.picture.Rect;
import littlejlib.rammon.picture.Squarify;
import luvx.Frag_I;

import java.util.ArrayList;
import java.util.List;

import static luvml.A.*;
import static luvml.E.*;
import static luvml.Frags.*;

/** Breadcrumb, the map of the zoomed block with one level of children boxed inside their parent, and the same as a list. */
final class View {

    static final double W = 1300, H = 800;

    final State state;

    View(State state) { this.state = state; }

    Frag_I<?> view() {
        if (state.root == null) return div(class_("status"), state.status);
        var chain = state.chain();
        var current = chain.getLast();
        return div(class_("app"),
            header(nav(class_("crumbs"), crumbs(chain)), div(class_("status"), state.status)),
            div(class_("main"), div(class_("map"), boxes(current, W, H, 0)), ol(class_("list"), rows(current))),
            footer("Arrows choose · Enter opens · Backspace goes back · 1-9 open from the list · Home all · P pause · R refresh. "
                + "Apps show their own memory in RAM now; shared memory is a block of its own."));
    }

    Frag_I<?> crumbs(List<Node> chain) {
        var out = new ArrayList<Frag_I<?>>();
        for (var i = 0; i < chain.size(); i++) {
            var levels = chain.size() - 1 - i;
            var n = chain.get(i);
            if (i > 0) out.add(span(class_("sep"), "›"));
            out.add(button(class_(levels == 0 ? "crumb here" : "crumb"), onclick(() -> state.out(levels)), n.label() + "  " + size(n.bytes())));
        }
        return frags(out.toArray(Frag_I<?>[]::new));
    }

    /** depth 0 are the children of the zoomed block; their children sit inside them, under the parent's own title bar. */
    Frag_I<?> boxes(Node parent, double width, double height, int depth) {
        var out = new ArrayList<Frag_I<?>>();
        var children = parent.children();
        if (children.isEmpty()) return frags(out.toArray(Frag_I<?>[]::new));
        var areas = Squarify.layout(children, new Rect(0, 0, width, height));
        for (var i = 0; i < children.size(); i++) out.add(box(children.get(i), areas.get(i), width, height, depth));
        return frags(out.toArray(Frag_I<?>[]::new));
    }

    Frag_I<?> box(Node n, Rect r, double width, double height, int depth) {
        var nested = depth == 0 && !n.children().isEmpty() && r.w() > 70 && r.h() > 60;
        var name = "box " + (nested ? "parent" : "leaf") + (depth == 0 && n.label().equals(state.selected) ? " selected" : "")
            + (r.w() < 55 || r.h() < 28 ? " tiny" : "");
        var style = "left:" + r.x() * 100 / width + "%;top:" + r.y() * 100 / height + "%;width:" + r.w() * 100 / width
            + "%;height:" + r.h() * 100 / height + "%;--c:" + n.kind().color;
        var title = div(class_("title"), span(class_("name"), n.label()), span(class_("size"), size(n.bytes())));
        var tip = titleAttr(n.label() + ": " + size(n.bytes()) + (n.note().isEmpty() ? "" : " (" + n.note() + ")"));
        if (depth > 0) return div(class_(name), styleAttr(style), tip, title);
        return div(class_(name), styleAttr(style), tip, onclick(() -> state.zoom(n.label())), title,
            nested ? div(class_("inner"), boxes(n, r.w() - 8, r.h() - 30, 1)) : span());
    }

    Frag_I<?> rows(Node current) {
        var out = new ArrayList<Frag_I<?>>();
        var i = 0;
        for (var n : current.children()) {
            var number = ++i <= 9 ? String.valueOf(i) : "";
            var share = current.bytes() == 0 ? 0 : Math.round(n.bytes() * 100.0 / current.bytes());
            out.add(li(class_(n.label().equals(state.selected) ? "selected" : ""), onclick(() -> state.zoom(n.label())),
                span(class_("key"), number), span(class_("swatch"), styleAttr("background:" + n.kind().color)),
                span(class_("name"), n.label() + (n.children().isEmpty() ? "" : " ▸")), span(class_("size"), size(n.bytes())),
                span(class_("share"), share + "%")));
        }
        if (out.isEmpty()) out.add(li(current.label() + " has no parts."));
        return frags(out.toArray(Frag_I<?>[]::new));
    }

    static String size(long bytes) {
        if (bytes < 1L << 30) return (bytes >> 20) + " MB";
        var tenths = Math.round(bytes * 10.0 / (1L << 30));
        return tenths / 10 + "." + tenths % 10 + " GB";
    }
}
