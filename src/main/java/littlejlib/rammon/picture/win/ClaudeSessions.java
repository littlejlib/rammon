package littlejlib.rammon.picture.win;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;

/** The names of running Claude Code sessions by process id, from the files Claude Code keeps for them. */
final class ClaudeSessions {

    static final Pattern NAME = Pattern.compile("\"name\":\"((?:\\\\.|[^\"\\\\])*)\""),
        PID = Pattern.compile("\"pid\":(\\d+)");

    /** Empty when Claude Code is not installed; a file being rewritten is skipped this time. */
    static Map<Long, String> read() {
        var out = new HashMap<Long, String>();
        var configured = System.getenv("CLAUDE_CONFIG_DIR");
        var dir = (configured == null ? Path.of(System.getProperty("user.home"), ".claude") : Path.of(configured)).resolve("sessions");
        if (!Files.isDirectory(dir)) return out;
        try (var files = Files.newDirectoryStream(dir, "*.json")) {
            for (var f : files) {
                try {
                    var text = Files.readString(f);
                    var pid = PID.matcher(text);
                    var name = NAME.matcher(text);
                    if (pid.find()) out.put(Long.parseLong(pid.group(1)), name.find() ? name.group(1).replaceAll("\\\\(.)", "$1") : "unnamed " + pid.group(1));
                } catch (IOException beingWritten) { }
            }
        } catch (IOException e) { return out; }
        return out;
    }
}
