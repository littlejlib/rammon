package littlejlib.rammon.web.page;

import littlejlib.rammon.picture.Node;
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

/** The same parts as a list, largest first; the first nine open with their number. */
enum SideList implements CssClass {
    list, row, current, key, swatch, entry, amount, share;

    static Frag_I<?> view(State state, Node of) {
        var out = new ArrayList<Frag_I<?>>();
        var i = 0;
        for (var n : of.children()) {
            var number = ++i <= 9 ? String.valueOf(i) : "";
            var percent = of.bytes() == 0 ? 0 : Math.round(n.bytes() * 100.0 / of.bytes());
            out.add(li(cls(row, n.label().equals(state.selected) ? current : null), onclick(() -> state.zoom(n.label())),
                span(cls(key), number), span(cls(swatch), styleAttr("background:" + n.kind().color)),
                span(cls(entry), n.label() + (n.children().isEmpty() ? "" : " ▸")), span(cls(amount), size(n.bytes())),
                span(cls(share), percent + "%")));
        }
        if (out.isEmpty()) out.add(li(of.label() + " has no parts."));
        return ol(cls(list), all(out));
    }

    static CssRules styles() {
        return rules(
            list.____(width(px(340)), overflow_y(AUTO), list_style(NONE), background(panel), border_radius(px(8)), padding(px(6))),
            row.____(display(GRID), grid_template_columns("14px 12px 1fr auto 40px"), gap(px(8)), align_items(CENTER),
                padding(px(5), px(6)), border_radius(px(5)), cursor(POINTER)),
            row.and(current).____(background(raised), outline(px(2), SOLID, accent.ref()), outline_offset(px(-2))),
            key.____(color(accent), font_weight(700)),
            swatch.____(width(px(12)), height(px(12)), border_radius(px(3))),
            entry.____(overflow(HIDDEN), text_overflow(ELLIPSIS), white_space(NOWRAP)),
            share.____(color(muted), text_align(RIGHT)));
    }
}
