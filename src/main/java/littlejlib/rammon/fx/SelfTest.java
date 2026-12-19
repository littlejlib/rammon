package littlejlib.rammon.fx;

import javafx.animation.PauseTransition;
import javafx.scene.image.PixelFormat;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.util.Duration;
import littlejlib.fxtray.Png;
import littlejlib.rammon.journal.Journal;
import littlejlib.rammon.journal.ProcessInfo;

import java.io.IOException;
import java.nio.file.Files;
import java.util.List;
import java.util.concurrent.TimeUnit;

/// `rammon self-test`: runs the window's actions on a process of its own making, so a native build (and a Mac) proves them.
public final class SelfTest {

    public static void run(MainWindow window, String... victim) {
        window.show();
        later(5, () -> {
            try { act(window, victim); }
            catch (Throwable t) { t.printStackTrace(); }
        });
    }

    static void act(MainWindow window, String... command) throws IOException, InterruptedException {
        var victim = new ProcessBuilder(command).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
        var host = window.host;
        picture(window.stage, "self-test.png");
        var info = find(host, victim.pid());
        var target = new Target(command[0], List.of(info), false);
        window.popup(window.stage.getX() + 100, window.stage.getY() + 100);
        window.actions.properties(target);
        window.actions.end(target);
        if (host.reclaimQuestion(target) == null) window.actions.reclaim(target);
        var details = window.actions.details(target);
        window.actions.kill(target, target.processes());
        var ended = victim.waitFor(8, TimeUnit.SECONDS);
        var self = host.refusal(find(host, ProcessHandle.current().pid())) != null;
        later(3, () -> {
            System.err.println("self-test " + (ended && self && details.contains(command[0]) ? "ok" : "FAILED")
                + ", ended=" + ended + ", own process protected=" + self);
            if (window.menu != null) window.menu.hide();
            Window.getWindows().stream().toList().forEach(w -> { if (w instanceof Stage s && s.getOwner() != null) s.close(); });
            window.stage.hide();
        });
    }

    /// What the window looks like, for a machine whose screen cannot be captured.
    static void picture(Stage stage, String name) {
        var shot = stage.getScene().snapshot(null);
        var w = (int) shot.getWidth();
        var h = (int) shot.getHeight();
        var px = new int[w * h];
        shot.getPixelReader().getPixels(0, 0, w, h, PixelFormat.getIntArgbInstance(), px, 0, w);
        try { Files.write(Journal.defaultDir().resolve(name), Png.encode(px, w, h)); }
        catch (IOException e) { throw new java.io.UncheckedIOException(e); }
    }

    static ProcessInfo find(Host host, long pid) {
        return host.read().apps().values().stream().flatMap(List::stream).filter(p -> p.pid() == pid).findFirst().orElseThrow();
    }

    static void later(int seconds, Runnable r) {
        var wait = new PauseTransition(Duration.seconds(seconds));
        wait.setOnFinished(e -> r.run());
        wait.play();
    }
}
