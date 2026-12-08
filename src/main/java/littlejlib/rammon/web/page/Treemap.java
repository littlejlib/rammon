package littlejlib.rammon.web.page;

import littlejlib.rammon.picture.Node;
import littlejlib.rammon.picture.Rect;
import littlejlib.rammon.picture.Squarify;
import luvs.CssClass;
import luvs.CssRules;
import luvx.Frag_I;

import java.util.ArrayList;

import static littlejlib.rammon.web.page.Theme.*;
import static littlejlib.rammon.web.page.Ui.*;
import static luvml.A.*;
import static luvml.E.*;
import static luvs.CssRules.rules;
import static luvs.P.*;
import static luvs.V.*;

/** The map of the open block. A block with parts keeps its own title bar and frame, with the parts inside. */
enum Treemap implements CssClass {
    map, box, parent, picked, tiny, title, label, bytes, inner;

    static final double W = 1300, H = 800;

    static Frag_I<?> view(State state, Node current) {
        return div(cls(map), boxes(state, current, W, H, 0));
    }

    static Frag_I<?> boxes(State state, Node of, double width, double height, int depth) {
        var out = new ArrayList<Frag_I<?>>();
        var children = of.children();
        if (!children.isEmpty()) {
            var areas = Squarify.layout(children, new Rect(0, 0, width, height));
            for (var i = 0; i < children.size(); i++) out.add(block(state, children.get(i), areas.get(i), width, height, depth));
        }
        return all(out);
    }

    static Frag_I<?> block(State state, Node n, Rect r, double width, double height, int depth) {
        var nested = depth == 0 && !n.children().isEmpty() && r.w() > 70 && r.h() > 60;
        var names = cls(box, nested ? parent : null, depth == 0 && n.label().equals(state.selected) ? picked : null,
            r.w() < 55 || r.h() < 28 ? tiny : null);
        var at = styleAttr("left:" + r.x() * 100 / width + "%;top:" + r.y() * 100 / height + "%;width:" + r.w() * 100 / width
            + "%;height:" + r.h() * 100 / height + "%;--kind:" + n.kind().color);
        var tip = titleAttr(n.label() + ": " + size(n.bytes()) + (n.note().isEmpty() ? "" : " (" + n.note() + ")"));
        var head = div(cls(title), span(cls(label), n.label()), span(cls(bytes), size(n.bytes())));
        if (depth > 0) return div(names, at, tip, head);
        return div(names, at, tip, onclick(() -> state.zoom(n.label())), head,
            nested ? div(cls(inner), boxes(state, n, r.w() - 8, r.h() - 30, 1)) : span());
    }

    static CssRules styles() {
        return rules(
            map.____(flex(1), position(RELATIVE), min_width(ZERO)),
            box.____(position(ABSOLUTE), overflow(HIDDEN), border(px(1), SOLID, back.ref()), background(kind), cursor(POINTER)),
            title.____(display(FLEX), flex_direction(COLUMN), padding(px(3), px(6)), white_space(NOWRAP), overflow(HIDDEN)),
            label.____(font_weight(600), font_size(px(16)), overflow(HIDDEN), text_overflow(ELLIPSIS)),
            bytes.____(font_size(px(13)), opacity(0.9)),
            box.and(tiny).descendant(title).____(display(NONE)),
            box.and(parent).____(border(px(4), SOLID, kind.ref()), background(panel), border_radius(px(6))),
            box.and(parent).child(title.asSelector()).____(flex_direction(ROW), gap(px(8)), align_items(BASELINE),
                background(kind), height(px(24)), padding("0 4px 4px")),
            inner.____(position(ABSOLUTE), left(px(3)), right(px(3)), top(px(25)), bottom(px(3))),
            inner.descendant(box).____(background("color-mix(in srgb, var(--kind) 62%, #fff 8%)"), cursor(INHERIT),
                border(px(1), SOLID, panel.ref())),
            inner.descendant(label).____(font_size(px(13))),
            box.and(picked).____(outline(px(4), SOLID, accent.ref()), outline_offset(px(-4)), z_index(1)));
    }
}
