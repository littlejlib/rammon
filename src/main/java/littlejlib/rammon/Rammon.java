package littlejlib.rammon;

import littlejlib.rammon.win.*;

import java.nio.file.Path;

/// `rammon` shows the tray icon; `--quit` ends a running one; `--stats` prints one reading;
/// `--render <dir>` writes sample icons as PPM files.
public final class Rammon {

    public static void main(String[] args) throws Exception {
        if (!System.getProperty("os.name").startsWith("Windows")) throw new UnsupportedOperationException("rammon runs on Windows only, for now");
        switch (args.length == 0 ? "" : args[0]) {
            case "" -> new WinTray().run(new WinMemoryProbe());
            case "--quit" -> WinTray.quitRunning();
            case "--stats" -> System.out.println(Display.of(new WinMemoryProbe().read()).tooltip());
            case "--render" -> Samples.write(Path.of(args[1]));
            default -> {
                System.err.println("usage: rammon [--quit | --stats | --render <dir>]");
                System.exit(2);
            }
        }
    }
}
