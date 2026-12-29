package littlejlib.rammon.cli;

import littlejlib.rammon.pc.*;

import java.util.List;
import java.util.function.Supplier;

/// `rammon all`, `rammon apps [expression]`, `rammon focus <figure>` and `rammon app <name>`: what the window shows, for people without one and for agents.
public final class PcCmd {

    static final int TOP_ALL = 5, TOP_ONE = 15;

    /// `top` is -1 when it was not given. The exit code: 2 for a wrong figure, 3 for no such app.
    public static int run(String verb, List<String> rest, int top, boolean json, Supplier<Pc> read) {
        if (verb.equals("apps")) return AppsCmd.run(rest, top, json, read);
        if (verb.equals("all")) {
            if (!rest.isEmpty()) return fail(2, "rammon all takes only --top N and --json. One figure: rammon focus <figure>. One app: rammon app <name>");
            var n = top < 0 ? TOP_ALL : top;
            System.out.println(json ? PcJson.all(read.get(), n) : PcText.all(read.get(), n));
            return 0;
        }
        var n = top < 0 ? TOP_ONE : top;
        var asked = String.join(" ", rest);
        if (asked.isBlank()) return fail(2, verb.equals("app") ? "Name one app: rammon app <name>. See the names with: rammon all" : "Name one figure: rammon focus cpu|ram|gpu|disk|space. See them all with: rammon all");
        var pc = read.get();
        if (verb.equals("focus")) {
            var m = Names.meter(pc, asked);
            if (m.isEmpty()) return fail(2, "No figure '" + asked + "'. This PC has: " + Names.ids(pc));
            System.out.println(json ? PcJson.focus(pc, m.get(), n) : PcText.focus(pc, m.get(), n));
            return 0;
        }
        var found = PcPick.app(pc, asked);
        if (found.size() != 1) return fail(3, found.isEmpty() ? "No app '" + asked + "' is running. See the names with: rammon all" : "Several apps match '" + asked + "': " + String.join(", ", found));
        System.out.println(json ? PcJson.app(pc, found.getFirst(), n) : PcText.app(pc, found.getFirst(), n));
        return 0;
    }

    static int fail(int code, String message) {
        System.err.println(message);
        return code;
    }
}
