package littlejlib.rammon.cli;

import littlejlib.rammon.journal.Watches;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/// `rammon watch`: list, add and remove watches. A watch ends by itself after --hours (default 24).
public final class Watch {

    public static String run(List<String> rest, Watches watches, Instant now) {
        if (rest.isEmpty()) {
            var all = watches.active(now);
            return all.isEmpty() ? "No watches. Add one: rammon watch cpu <app> --over 20 [--for 5] [--hours 24]" : numbered(all);
        }
        var kind = rest.removeFirst();
        if (kind.equals("remove")) return watches.remove(Integer.parseInt(rest.getFirst()), now) ? "Removed." : "No such watch number. See: rammon watch";
        if (!List.of("cpu", "gpu", "free").contains(kind) || rest.isEmpty()) throw new IllegalArgumentException(
            "Use: rammon watch cpu|gpu <app> --over PERCENT [--for MIN] [--hours H]   rammon watch free <C:> --under GB [--hours H]   rammon watch remove N");
        var target = rest.removeFirst();
        var free = kind.equals("free");
        var limit = value(rest, free ? "--under" : "--over");
        var minutes = free ? 0 : Math.max(1, (int) value(rest, "--for", 5));
        var hours = value(rest, "--hours", 24);
        var w = new littlejlib.rammon.journal.Watch(kind, target, (int) (free ? limit : Math.round(limit * 10)), minutes, now.plus(Duration.ofHours(hours)));
        watches.add(w, now);
        return "Watching: " + w;
    }

    static String numbered(List<littlejlib.rammon.journal.Watch> all) {
        var out = new StringBuilder();
        for (var i = 0; i < all.size(); i++) out.append(i + 1).append("  ").append(all.get(i)).append('\n');
        return out.toString().stripTrailing();
    }

    static long value(List<String> rest, String flag) {
        var i = rest.indexOf(flag);
        if (i < 0) throw new IllegalArgumentException("Missing " + flag);
        return value(rest, flag, 0);
    }

    static long value(List<String> rest, String flag, long otherwise) {
        var i = rest.indexOf(flag);
        if (i < 0) return otherwise;
        rest.remove(i);
        return Long.parseLong(rest.remove(i));
    }
}
