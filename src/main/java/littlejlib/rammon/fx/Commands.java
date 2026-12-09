package littlejlib.rammon.fx;

import littlejlib.rammon.journal.Journal;

import java.io.IOException;
import java.nio.file.*;

/// How a later `rammon` talks to the running tray: one word in a file, picked up on the next tick.
public final class Commands {

    static Path file() { return Journal.defaultDir().resolve("command.txt"); }

    public static void send(String word) {
        try {
            Files.createDirectories(file().getParent());
            Files.writeString(file(), word);
        } catch (IOException e) { e.printStackTrace(); }
    }

    static String take() {
        try {
            if (!Files.exists(file())) return "";
            var word = Files.readString(file()).strip();
            Files.delete(file());
            return word;
        } catch (IOException e) { return ""; }
    }
}
