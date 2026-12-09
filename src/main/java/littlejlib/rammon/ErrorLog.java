package littlejlib.rammon;

import littlejlib.rammon.journal.Journal;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;

/// Where errors go when there is no console to show them: ~/littlejlib/rammon/errors.log, started afresh when large.
public final class ErrorLog {

    static final long LIMIT = 200_000;

    public static File file() throws IOException {
        var file = Files.createDirectories(Journal.defaultDir()).resolve("errors.log");
        if (Files.exists(file) && Files.size(file) > LIMIT) Files.delete(file);
        return file.toFile();
    }

    /// For the tray, which nobody watches.
    public static void takeStandardError() throws IOException {
        System.setErr(new PrintStream(new FileOutputStream(file(), true), true));
    }
}
