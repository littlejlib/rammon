package littlejlib.rammon.journal;

import java.time.Instant;

/// A watch added from the command line: kind is cpu or gpu (limit in tenths of a percent, held for `minutes`) or free (limit in GB, volume root as target).
/// It ends by itself at `expires`.
public record Watch(String kind, String target, int limit, int minutes, Instant expires) {

    String line() { return String.join("\t", kind, target, "" + limit, "" + minutes, expires.toString()); }

    static Watch parse(String line) {
        var p = line.split("\t");
        return new Watch(p[0], p[1], Integer.parseInt(p[2]), Integer.parseInt(p[3]), Instant.parse(p[4]));
    }

    @Override public String toString() {
        return switch (kind) {
            case "free" -> "free " + target + " under " + limit + " GB";
            default -> kind + " " + target + " over " + Sensors.percent(limit) + " for " + minutes + " min";
        } + " (until " + expires.toString().substring(0, 16).replace('T', ' ') + " UTC)";
    }
}
