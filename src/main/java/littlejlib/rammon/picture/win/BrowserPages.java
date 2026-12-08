package littlejlib.rammon.picture.win;

import littlejlib.rammon.journal.Json;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Names browser processes by what they hold, on request, through cdpgate's `cdpg admin pages`; cdpgate asks the user
 * to approve. The browser profile is the single line of ~/littlejlib/rammon/browser-profile.txt. Names stay in memory.
 */
public final class BrowserPages {

    static volatile Map<Long, String> labels = Map.of();

    /** Returns one line saying what happened, for the page's status. */
    public static synchronized String name() {
        var setting = Path.of(System.getProperty("user.home"), "littlejlib", "rammon", "browser-profile.txt");
        try {
            if (!Files.exists(setting)) return "to name browser pages, put your browser profile's name in " + setting;
            var out = Files.createTempFile("rammon-pages", ".json");
            var err = Files.createTempFile("rammon-pages", ".txt");
            try {
                var cdpg = new ProcessBuilder("cdpg", "admin", "pages", "--profiles", Files.readString(setting).strip(), "--app", "rammon")
                    .redirectOutput(out.toFile()).redirectError(err.toFile()).start();
                if (!cdpg.waitFor(3, TimeUnit.MINUTES)) {
                    cdpg.destroyForcibly();
                    return "browser pages not named: no answer from cdpg";
                }
                if (cdpg.exitValue() != 0) return "browser pages not named: " + lastLine(Files.readString(err, StandardCharsets.ISO_8859_1));
                labels = labels(Files.readString(out));
                return "named " + labels.size() + " browser processes";
            } finally {
                Files.delete(out);
                Files.delete(err);
            }
        } catch (Exception e) {
            return "browser pages not named (is cdpgate installed?): " + e.getClass().getSimpleName();
        }
    }

    static String lastLine(String text) {
        var lines = text.strip().lines().toList();
        var line = lines.isEmpty() ? "cdpg refused" : lines.getLast();
        return line.length() > 160 ? line.substring(0, 160) : line;
    }

    static Map<Long, String> labels(String json) {
        var out = new HashMap<Long, String>();
        for (var o : (List<?>) Json.parse(compact(json))) {
            var row = (Map<?, ?>) o;
            var tabs = (List<?>) row.get("tabs");
            var extensions = (List<?>) row.get("extensions");
            var label = !tabs.isEmpty() ? "page: " + title((Map<?, ?>) tabs.getFirst()) + more(tabs.size())
                : !extensions.isEmpty() ? "extension: " + extensions.getFirst() + more(extensions.size()) : null;
            if (label != null) out.put((Long) row.get("pid"), label);
        }
        return out;
    }

    static String title(Map<?, ?> tab) {
        var title = String.valueOf(tab.get("title"));
        if (title.isBlank()) title = String.valueOf(URI.create(String.valueOf(tab.get("url"))).getHost());
        return title.length() > 60 ? title.substring(0, 59) + "…" : title;
    }

    static String more(int count) { return count > 1 ? " +" + (count - 1) + " more" : ""; }

    /** Drops the white space between values, which the small reader does not expect. */
    static String compact(String json) {
        var out = new StringBuilder(json.length());
        var inString = false;
        for (var i = 0; i < json.length(); i++) {
            var c = json.charAt(i);
            if (inString && c == '\\') out.append(c).append(json.charAt(++i));
            else if (inString || !Character.isWhitespace(c)) {
                out.append(c);
                if (c == '"') inString = !inString;
            }
        }
        return out.toString();
    }
}
