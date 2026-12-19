package littlejlib.rammon.cli;

import littlejlib.rammon.pc.*;

import java.util.*;

/// Which apps to show.
final class PcPick {

    /// The exact name, else the only one that contains the word.
    static List<String> app(Pc pc, String asked) {
        var word = asked.toLowerCase(Locale.ROOT).replaceFirst("\\.exe$", "");
        var exact = pc.apps().keySet().stream().filter(a -> a.equalsIgnoreCase(word)).toList();
        return exact.isEmpty() ? pc.apps().keySet().stream().filter(a -> a.toLowerCase(Locale.ROOT).contains(word)).sorted().toList() : exact.subList(0, 1);
    }

    static List<String> by(Pc pc, String column, int top) {
        var at = pc.at(column);
        var unit = pc.column(column).unit();
        return pc.apps().keySet().stream().filter(a -> unit.shows(pc.sum(pc.apps().get(a))[at]))
            .sorted(Comparator.comparingDouble((String a) -> pc.sum(pc.apps().get(a))[at]).reversed()).limit(top).toList();
    }

    /// The `top` biggest of every column, by RAM.
    static List<String> biggest(Pc pc, List<String> columns, int top) {
        var all = new HashSet<String>();
        columns.forEach(c -> all.addAll(by(pc, c, top)));
        var at = pc.at(Figures.RAM);
        return all.stream().sorted(Comparator.comparingDouble((String a) -> pc.sum(pc.apps().get(a))[at]).reversed()).toList();
    }

    static List<String> without(List<String> columns, String left) { return columns.stream().filter(c -> !c.equals(left)).toList(); }
}
