package littlejlib.rammon.fx;

import javafx.animation.PauseTransition;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.util.Duration;
import littlejlib.rammon.journal.win.WinProcessProbe;
import littlejlib.rammon.win.WinProcessActions;

import java.io.IOException;
import java.util.List;

/// `rammon self-test`: runs the window's actions on a process of its own making, so a native build proves them.
final class SelfTest {

    static void run(MainWindow window) {
        window.show();
        later(5, () -> {
            try { act(window); }
            catch (Throwable t) { t.printStackTrace(); }
        });
    }

    static void act(MainWindow window) throws IOException, InterruptedException {
        var victim = new ProcessBuilder("ping", "-n", "60", "127.0.0.1").redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
        var info = new WinProcessProbe().snapshot().stream().filter(p -> p.pid() == victim.pid()).findFirst().orElseThrow();
        var target = new Target("ping", List.of(info), true);
        window.popup(window.stage.getX() + 100, window.stage.getY() + 100);
        window.actions.properties(target);
        window.actions.end(target);
        window.actions.trim(target);
        var details = Actions.details(target);
        window.actions.kill(target.processes());
        var ended = victim.waitFor(5, java.util.concurrent.TimeUnit.SECONDS);
        later(3, () -> {
            System.err.println("self-test " + (ended && details.contains("ping") ? "ok" : "FAILED") + ", critical="
                + WinProcessActions.critical(ProcessHandle.current().pid()));
            if (window.menu != null) window.menu.hide();
            Window.getWindows().stream().toList().forEach(w -> { if (w instanceof Stage s && s.getOwner() != null) s.close(); });
            window.stage.hide();
        });
    }

    static void later(int seconds, Runnable r) {
        var wait = new PauseTransition(Duration.seconds(seconds));
        wait.setOnFinished(e -> r.run());
        wait.play();
    }
}
