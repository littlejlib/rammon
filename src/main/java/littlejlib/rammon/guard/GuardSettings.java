package littlejlib.rammon.guard;

import java.io.IOException;
import java.nio.file.*;

/// The two pressure levels, in percent of RAM, from `guard.txt` (lines `soft=72`, `hard=78`).
public record GuardSettings(int soft, int hard) {

    public static final GuardSettings DEFAULT = new GuardSettings(72, 78);

    public static GuardSettings load(Path file) {
        var soft = DEFAULT.soft();
        var hard = DEFAULT.hard();
        try {
            if (Files.exists(file)) for (var line : Files.readAllLines(file)) {
                var kv = line.strip().split("=", 2);
                if (kv.length != 2) continue;
                var value = Integer.parseInt(kv[1].strip());
                if (kv[0].strip().equals("soft")) soft = value;
                else if (kv[0].strip().equals("hard")) hard = value;
            }
        } catch (IOException | NumberFormatException e) { return DEFAULT; }
        return soft > 0 && hard >= soft && hard < 100 ? new GuardSettings(soft, hard) : DEFAULT;
    }
}
