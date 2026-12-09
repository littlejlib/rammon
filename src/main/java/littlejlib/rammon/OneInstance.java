package littlejlib.rammon;

import littlejlib.rammon.journal.Journal;

import java.io.IOException;
import java.nio.channels.*;
import java.nio.file.*;

/// A file lock held while the tray runs, so two starts at the same instant cannot both show an icon.
public final class OneInstance implements AutoCloseable {

    final FileChannel channel;

    OneInstance(FileChannel channel) { this.channel = channel; }

    /// Null when another tray holds the lock.
    public static OneInstance take() throws IOException {
        var file = Files.createDirectories(Journal.defaultDir()).resolve("tray.lock");
        var channel = FileChannel.open(file, StandardOpenOption.CREATE, StandardOpenOption.WRITE);
        if (channel.tryLock() != null) return new OneInstance(channel);
        channel.close();
        return null;
    }

    @Override public void close() throws IOException { channel.close(); }
}
