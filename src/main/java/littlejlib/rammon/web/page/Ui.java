package littlejlib.rammon.web.page;

import luvml.HtmlAttribute;
import luvs.CssClass;
import luvx.Frag_I;

import java.util.List;

import static luvml.A.class_;
import static luvml.Frags.frags;

/** What every component needs. */
final class Ui {

    /** A class attribute from the names that apply; null means "not this one". */
    static HtmlAttribute cls(CssClass... names) {
        var out = new StringBuilder();
        for (var n : names) if (n != null) out.append(out.isEmpty() ? "" : " ").append(n.getClassName());
        return class_(out.toString());
    }

    static Frag_I<?> all(List<Frag_I<?>> children) { return frags(children.toArray(Frag_I<?>[]::new)); }

    static String size(long bytes) {
        if (bytes < 1L << 30) return (bytes >> 20) + " MB";
        var tenths = Math.round(bytes * 10.0 / (1L << 30));
        return tenths / 10 + "." + tenths % 10 + " GB";
    }
}
