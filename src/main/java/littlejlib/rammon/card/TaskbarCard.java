package littlejlib.rammon.card;

import ccsuite.taskbarslot.tray.*;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.*;
import javafx.scene.layout.Region;
import javafx.stage.*;
import javafx.util.Duration;
import littlejlib.rammon.*;
import littlejlib.rammon.journal.Vitals;
import littlejlib.rammon.journal.win.WinSensorProbe;

import java.io.*;
import java.nio.file.*;
import java.util.List;
import java.util.concurrent.*;
import java.util.function.*;

/// The card in the Windows taskbar: a click opens rammon, a right click its menu, resting on it the details.
/// The file `card.off` switches it off. `changed` runs when the card appears or goes, on the JavaFX thread.
public final class TaskbarCard {

    static final String TITLE = "rammon-taskbar-card";
    static final int ORDER = 20, GAP = 6, BEAT_SECONDS = 2, SAMPLE_SECONDS = 5, AVERAGED_MS = 500, REST_MS = 500;

    final Path off;
    final MemoryProbe memory;
    final Supplier<List<MenuItem>> menu;
    final Consumer<String> open;
    final Runnable changed;
    final WinSensorProbe probe = new WinSensorProbe();
    final Canvas canvas = new Canvas();
    final Popup popup = new Popup();
    final PauseTransition rest = new PauseTransition(Duration.millis(REST_MS));
    final ContextMenu context = new ContextMenu();
    final ScheduledExecutorService timer = Executors.newSingleThreadScheduledExecutor(Thread.ofPlatform().daemon().name("card").factory());
    volatile Vitals vitals;
    volatile MemoryStats ram;
    FxTrayCard card;
    Stage owner;
    int height;
    boolean shown, vertical;
    double mouseX, mouseY;

    /// `open` gets the figure that was clicked, or "all" for a name.
    public TaskbarCard(Path dir, MemoryProbe memory, Supplier<List<MenuItem>> menu, Consumer<String> open, Runnable changed) {
        off = dir.resolve("card.off");
        this.memory = memory;
        this.menu = menu;
        this.open = open;
        this.changed = changed;
        rest.setOnFinished(e -> details());
    }

    public void start() {
        timer.scheduleWithFixedDelay(this::sample, 0, SAMPLE_SECONDS, TimeUnit.SECONDS);
        timer.scheduleWithFixedDelay(() -> Platform.runLater(this::beat), 1, BEAT_SECONDS, TimeUnit.SECONDS);
    }

    public boolean on() { return !Files.exists(off); }

    /// True while the card is on the taskbar.
    public boolean shown() { return shown; }

    public void toggle() {
        try {
            Files.createDirectories(off.getParent());
            if (on()) Files.createFile(off);
            else Files.delete(off);
        } catch (IOException e) { throw new UncheckedIOException(e); }
        beat();
    }

    void sample() {
        if (!on()) return;
        try {
            var v = probe.read(AVERAGED_MS);
            ram = memory.read();
            vitals = v;
        } catch (Throwable t) { if (!timer.isShutdown()) t.printStackTrace(); }
    }

    /// Keeps the card in its place. A fault here must never take the tray down with it.
    void beat() {
        try {
            if (on() && vitals != null && TrayCard.route()) {
                var model = CardModel.of(ram, vitals);
                vertical = TrayBar.now().map(TrayBar::vertical).orElse(false);
                if (card != null && model.height() != height) release();
                if (card == null) {
                    height = model.height();
                    card = new FxTrayCard(TITLE, ORDER, CardPainter.WIDTH + 2 * GAP, height + 2 * GAP, canvas, this::paint, this::input);
                }
                card.tick();
            } else release();
        } catch (RuntimeException | LinkageError e) {
            e.printStackTrace();
            timer.shutdown();
            release();
        }
        var now = card != null && card.embedded();
        if (now != shown) {
            shown = now;
            changed.run();
        }
    }

    /// Takes the card off the taskbar, which gives its room back to the taskbar's buttons.
    public void release() {
        hide();
        if (card != null) card.release();
        card = null;
    }

    public void stop() {
        timer.shutdownNow();
        release();
    }

    /// The gap to the neighbours stays transparent, so the taskbar shows through: above and below on a vertical taskbar, left and right on
    /// a horizontal one. A vertical taskbar may be wider than the card, which then uses the width; a low horizontal one shrinks everything.
    void paint() {
        var g = canvas.getGraphicsContext2D();
        g.clearRect(0, 0, canvas.getWidth(), canvas.getHeight());
        var width = canvas.getWidth() - (vertical ? 0 : 2 * GAP);
        var tall = canvas.getHeight() - (vertical ? 2 * GAP : 0);
        var scale = Math.min(1, tall / height);
        g.save();
        g.translate(vertical ? 0 : GAP, vertical ? GAP : 0);
        g.scale(scale, scale);
        CardPainter.draw(g, CardModel.of(ram, vitals), width / scale, tall / scale);
        g.restore();
    }

    void input(TrayEvent e) {
        mouseX = e.screenX();
        mouseY = e.screenY();
        switch (e.kind()) {
            case MOVE -> { if (!popup.isShowing() && !context.isShowing()) rest.playFromStart(); }
            case LEAVE -> hide();
            case PRESS -> {
                hide();
                open.accept(window(e.x(), e.y()));
            }
            case RIGHT -> {
                hide();
                var at = owner();
                context.getItems().setAll(menu.get());
                at.requestFocus();
                context.show(at, mouseX, mouseY);
            }
            case WHEEL -> { }
        }
    }

    /// Load opens the processor or the graphics window, memory the RAM, graphics or disk one; the heading opens the RAM window.
    String window(double x, double y) {
        var tall = canvas.getHeight() - (vertical ? 2 * GAP : 0);
        var scale = Math.min(1, tall / height);
        var row = CardPainter.rowAt((y - (vertical ? GAP : 0)) / scale);
        var rows = CardModel.of(ram, vitals).rows();
        var wide = (canvas.getWidth() - (vertical ? 0 : 2 * GAP)) / scale;
        var across = (x - (vertical ? 0 : GAP)) / scale;
        if (row < 0 || row >= rows.size() || across < CardPainter.loadStarts(wide)) return "all";
        var load = across < CardPainter.memoryStarts(wide);
        return switch (rows.get(row).name()) {
            case "PC" -> load ? "cpu" : "ram";
            case "DSK" -> load ? "disk.load" : "disk.space";
            case "NVD" -> load ? "nvidia.load" : "nvidia.memory";
            case "INT" -> load ? "intel.load" : "intel.memory";
            case "AMD" -> load ? "amd.load" : "amd.memory";
            default -> load ? "gpu.load" : "gpu";
        };
    }

    void hide() {
        rest.stop();
        popup.hide();
    }

    void details() {
        var content = CardDetails.of(ram, vitals);
        popup.getContent().setAll(content);
        popup.show(owner(), mouseX + 14, mouseY - 10);
        var b = Screen.getScreensForRectangle(mouseX, mouseY, 1, 1).stream().findFirst().orElse(Screen.getPrimary()).getVisualBounds();
        popup.setX(Math.clamp(popup.getX(), b.getMinX(), Math.max(b.getMinX(), b.getMaxX() - popup.getWidth())));
        popup.setY(Math.clamp(popup.getY(), b.getMinY(), Math.max(b.getMinY(), b.getMaxY() - popup.getHeight())));
    }

    /// Pop-ups need an owner window, and the card is not a JavaFX one: this utility window has no taskbar button and is never seen.
    Stage owner() {
        if (owner != null) return owner;
        owner = new Stage(StageStyle.UTILITY);
        owner.setScene(new Scene(new Region(), 1, 1));
        owner.setOpacity(0);
        owner.setX(-32000);
        owner.setY(-32000);
        owner.show();
        return owner;
    }
}
