package littlejlib.rammon;

import java.io.*;
import java.nio.file.*;

/// An off switch kept as an empty file.
final class Marker {

    static void toggle(Path off) {
        try {
            Files.createDirectories(off.getParent());
            if (!Files.deleteIfExists(off)) Files.createFile(off);
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }
}
