package littlejlib.rammon.pc;

import java.util.*;
import java.util.regex.*;

/// A regular expression over the names of apps and their processes, letter case aside.
public final class AppFilter {

    final Pattern whole;
    /// What stands between the `|` outside brackets, so that each can be told apart when it matches nothing.
    final List<String> alternatives;

    AppFilter(Pattern whole, List<String> alternatives) {
        this.whole = whole;
        this.alternatives = alternatives;
    }

    /// Throws PatternSyntaxException for an expression that is not one.
    public static AppFilter of(String expression) {
        return new AppFilter(compile(expression), split(expression));
    }

    static Pattern compile(String e) { return Pattern.compile(e, Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE); }

    public boolean matches(Collection<String> names) { return names.stream().anyMatch(n -> whole.matcher(n).find()); }

    /// The alternatives that match none of these names. Empty alternatives are left out.
    public List<String> unmatched(Collection<String> names) {
        if (alternatives.size() < 2) return List.of();
        return alternatives.stream().filter(a -> !a.isEmpty()).filter(a -> {
            try {
                var p = compile(a);
                return names.stream().noneMatch(n -> p.matcher(n).find());
            } catch (PatternSyntaxException partOfAGroup) { return false; }
        }).toList();
    }

    static List<String> split(String e) {
        var out = new ArrayList<String>();
        var depth = 0;
        var inClass = false;
        var from = 0;
        for (var i = 0; i < e.length(); i++) {
            switch (e.charAt(i)) {
                case '\\' -> i++;
                case '[' -> inClass = true;
                case ']' -> inClass = false;
                case '(' -> { if (!inClass) depth++; }
                case ')' -> { if (!inClass) depth--; }
                case '|' -> {
                    if (inClass || depth > 0) break;
                    out.add(e.substring(from, i));
                    from = i + 1;
                }
                default -> { }
            }
        }
        out.add(e.substring(from));
        return out;
    }

    /// The name at most two letters away from a plain word, for a slip of the finger.
    public static Optional<String> near(String word, Collection<String> names) {
        var w = word.toLowerCase(Locale.ROOT);
        if (w.length() < 4 || !w.matches("[\\p{L}\\p{N} _.-]+")) return Optional.empty();
        return names.stream().filter(n -> distance(w, n.toLowerCase(Locale.ROOT)) <= 2)
            .min(Comparator.comparingInt((String n) -> distance(w, n.toLowerCase(Locale.ROOT))).thenComparing(n -> n));
    }

    static int distance(String a, String b) {
        var row = new int[b.length() + 1];
        for (var j = 0; j < row.length; j++) row[j] = j;
        for (var i = 1; i <= a.length(); i++) {
            var diagonal = row[0];
            row[0] = i;
            for (var j = 1; j <= b.length(); j++) {
                var above = row[j];
                row[j] = Math.min(Math.min(row[j - 1] + 1, above + 1), diagonal + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1));
                diagonal = above;
            }
        }
        return row[b.length()];
    }
}
