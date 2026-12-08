package littlejlib.rammon.web.page;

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

/** The trail from all of RAM down to what is open; each step goes back to it. */
enum Crumbs implements CssClass {
    crumbs, crumb, here, sep;

    static Frag_I<?> view(State state) {
        var chain = state.chain();
        var out = new ArrayList<Frag_I<?>>();
        for (var i = 0; i < chain.size(); i++) {
            var levels = chain.size() - 1 - i;
            var n = chain.get(i);
            if (i > 0) out.add(span(cls(sep), "›"));
            out.add(button(cls(crumb, levels == 0 ? here : null), onclick(() -> state.out(levels)), n.label() + "  " + size(n.bytes())));
        }
        return nav(cls(crumbs), all(out));
    }

    static CssRules styles() {
        return rules(
            crumbs.____(display(FLEX), flex_wrap(WRAP), align_items(CENTER), gap(px(6))),
            crumb.____(font("600 20px \"Segoe UI\", sans-serif"), color("#fff"), background("#23272f"),
                border(px(1), SOLID, "#3a404b"), border_radius(px(6)), padding(px(4), px(12)), cursor(POINTER)),
            crumb.and(here).____(background("#fff"), color(back)),
            sep.____(font_size(px(22)), color(faint)));
    }
}
