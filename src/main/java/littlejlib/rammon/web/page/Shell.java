package littlejlib.rammon.web.page;

import luvs.CssClass;
import luvs.CssRules;
import luvx.Frag_I;

import static littlejlib.rammon.web.page.Theme.*;
import static littlejlib.rammon.web.page.Ui.cls;
import static luvml.E.*;
import static luvs.CssRules.rules;
import static luvs.HtmlTag.*;
import static luvs.P.*;
import static luvs.V.*;

/** The page's frame: trail and status on top, map and list in the middle, the keys at the bottom. */
enum Shell implements CssClass {
    app, status, stage;

    static Frag_I<?> view(State state) {
        if (state.root == null) return div(cls(status), state.status);
        var current = state.chain().getLast();
        return div(cls(app),
            header(Crumbs.view(state), div(state.root.note()), div(cls(status), state.status)),
            div(cls(stage), Treemap.view(state, current), SideList.view(state, current)),
            footer("Arrows choose · Enter opens · Backspace goes back · 1-9 open from the list · Home all · P pause · R refresh · N name browser pages · L apps by size. "
                + "Apps show their own memory in RAM now; shared memory is a block of its own."));
    }

    static CssRules styles() {
        return rules(
            $root.____(back.def("#101216"), panel.def("#181b21"), raised.def("#333a46"), muted.def("#aab1bc"),
                faint.def("#8a919c"), accent.def("#ffd54a")),
            $all.____(box_sizing(BORDER_BOX), margin(0), padding(0)),
            body.____(background(back), color("#fff"), font_family("\"Segoe UI\", sans-serif"), font_size(px(15)),
                height(vh(100)), overflow(HIDDEN)),
            app.____(height(vh(100)), display(FLEX), flex_direction(COLUMN), gap(px(8)), padding(px(10))),
            header.____(display(FLEX), justify_content(SPACE_BETWEEN), align_items(CENTER), gap(px(12))),
            status.____(color(muted)),
            stage.____(flex(1), display(FLEX), gap(px(10)), min_height(ZERO)),
            footer.____(color(faint), font_size(px(13))));
    }
}
