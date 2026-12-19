package littlejlib.rammon.fx;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.image.*;
import javafx.stage.Stage;
import littlejlib.fxtray.FxTray;
import littlejlib.fxtray.Theme;
import littlejlib.rammon.*;
import littlejlib.rammon.card.TaskbarCard;
import littlejlib.rammon.journal.Alert;
import littlejlib.rammon.journal.Journal;
import littlejlib.rammon.pc.win.WinPcProbe;
import littlejlib.rammon.picture.win.WinRamPicture;
import littlejlib.rammon.win.*;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;

import static littlejlib.fxtray.FxTray.item;

/// The tray app. A timer thread reads memory; the UI thread is woken only when something changed.
public final class RammonFx extends Application {

    static final int PERIOD_SECONDS = 2, TRIM_AFTER_TICKS = 5, UPDATE_CHECK_TICKS = 1800;

    static Journaling journaling;
    static AutoTrim autoTrim;
    static boolean restart;

    final MemoryProbe probe = new WinMemoryProbe();
    final Updates updates = new Updates();
    final Pressure pressure = new Pressure();
    final Map<String, Image> icons = new HashMap<>();
    final TaskbarCard card = new TaskbarCard(Journal.defaultDir(), probe, this::menu, this::window, this::cardChanged);
    FxTray tray;
    PcWindow window;
    volatile Display shown;
    volatile String unseen;
    volatile int ticksToTrim = TRIM_AFTER_TICKS;
    int ticks;

    /// Returns when the user exits; true when it should be started again after an update.
    public static boolean run(Journaling j, AutoTrim a) {
        journaling = j;
        autoTrim = a;
        Application.launch(RammonFx.class);
        return restart;
    }

    @Override public void start(Stage primary) {
        shown = Display.of(probe.read());
        unseen = journaling.unseen();
        Commands.take();
        tray = FxTray.of("rammon")
            .icon(this::icon)
            .tooltip(() -> (unseen == null ? "" : "Alert: " + unseen + "\n") + shown.tooltip())
            .status(() -> shown.lines().getFirst())
            .items(this::menu)
            .onClick(this::open);
        if (!tray.install()) {
            System.err.println("rammon: this desktop has no tray");
            Platform.exit();
            return;
        }
        card.start();
        updates.checkQuietly();
        journaling.start(this::alert, () -> ticksToTrim = TRIM_AFTER_TICKS);
        autoTrim.start(() -> ticksToTrim = TRIM_AFTER_TICKS);
        var timer = Executors.newSingleThreadScheduledExecutor(r -> {
            var t = new Thread(r, "rammon-tick");
            t.setDaemon(true);
            return t;
        });
        timer.scheduleWithFixedDelay(this::tick, PERIOD_SECONDS, PERIOD_SECONDS, TimeUnit.SECONDS);
    }

    Image icon(int size, Theme taskbar) {
        var d = shown;
        var light = taskbar == Theme.LIGHT;
        var alert = unseen != null;
        return icons.computeIfAbsent((card.shown() ? "rammon" : d.number() + d.full() + light) + alert + size, key -> {
            var image = new WritableImage(size, size);
            image.getPixelWriter().setPixels(0, 0, size, size, PixelFormat.getIntArgbInstance(),
                card.shown() ? TrayIconPixels.rammon(size, alert) : TrayIconPixels.of(d, size, light, alert), 0, size);
            return image;
        });
    }

    void cardChanged() { if (tray != null) tray.refresh(); }

    void tick() {
        try {
            var stats = probe.read();
            var next = Display.of(stats);
            if (!next.equals(shown)) {
                shown = next;
                tray.refresh();
            }
            if (++ticks % UPDATE_CHECK_TICKS == 0) updates.checkQuietly();
            if (pressure.report(stats, Instant.now())) Platform.runLater(this::critical);
            var command = Commands.take();
            if (!command.isEmpty()) Platform.runLater(() -> command(command));
            if (ticksToTrim > 0 && --ticksToTrim == 0 && (window == null || !window.showing())) {
                System.gc();
                WinProcessActions.trimSelf();
            }
        } catch (Throwable t) { t.printStackTrace(); }
    }

    void command(String word) {
        if (word.startsWith("focus ")) {
            window(word.substring(6));
            return;
        }
        switch (word) {
            case "quit" -> quit();
            case "show" -> open();
            case "all", "cpu", "gpu", "ram", "disk" -> window(word);
            case "test-alert" -> {
                tray.balloon("rammon", "This is a test alert.", false, this::open);
                mark("test alert");
            }
            case "test-pressure" -> critical();
            case "self-test" -> {
                window().show("all");
                SelfTest.later(8, () -> SelfTest.picture(window.stage, "self-test-pc.png"));
                SelfTest.run(new MainWindow(new WinHost()), "ping", "-n", "60", "127.0.0.1");
            }
            default -> {}
        }
    }

    PcWindow window() {
        if (window == null) window = make();
        return window;
    }

    PcWindow make() {
        var w = new PcWindow(new WinHost(), WinPcProbe::new);
        w.onHidden = () -> ticksToTrim = TRIM_AFTER_TICKS;
        w.onOwnWindow = meter -> {
            var own = make();
            own.stage.setTitle("rammon: " + meter.replace('.', ' '));
            own.show(meter);
        };
        return w;
    }

    /// The window the way it was left.
    void open() { window().show(null); }

    /// "all", or the figure to focus on.
    void window(String which) { window().show(which); }

    /// The window is built now, so that the click on the notification finds it ready.
    void critical() {
        window();
        var largest = new WinHost().read().apps().entrySet().stream()
            .map(e -> new Target(e.getKey(), e.getValue(), true))
            .sorted(Comparator.comparingLong(Target::inRam).reversed()).limit(2)
            .map(t -> t.app() + " " + Snapshot.size(t.inRam())).toList();
        tray.balloon("Memory is almost full: " + Snapshot.size(probe.read().available()) + " RAM available",
            "Largest: " + String.join(", ", largest) + ". Click to see and end apps.", false, this::open);
    }

    void alert(Alert a) {
        tray.balloon(a.title(), a.detail(), false, () -> openAlerts());
        Platform.runLater(() -> mark(a.title()));
    }

    void mark(String title) {
        journaling.unseen(title);
        unseen = title;
        tray.refresh();
    }

    void openAlerts() {
        WinProcessActions.open(journaling.alerts().toString());
        mark(null);
    }

    List<MenuItem> menu() {
        var items = new ArrayList<MenuItem>();
        if (unseen != null) items.addAll(List.of(item("Alert: " + unseen, this::openAlerts), new SeparatorMenuItem()));
        var glance = journaling.glance();
        for (var line : glance) {
            var info = new MenuItem(line);
            info.setDisable(true);
            items.add(info);
        }
        if (!glance.isEmpty()) items.add(new SeparatorMenuItem());
        items.addAll(List.of(
            item("Open rammon", this::open),
            item("Task Manager", () -> WinProcessActions.open("taskmgr.exe")),
            item("Resource Monitor", () -> WinProcessActions.open("resmon.exe")),
            item("Save RAM picture", () -> Thread.ofPlatform().daemon().start(() -> WinRamPicture.save(true))),
            item("Map in browser", () -> Thread.ofPlatform().daemon().start(WinRamPicture::serve)),
            new SeparatorMenuItem(),
            item(card.on() ? "Taskbar card is on, turn off" : "Taskbar card is off, turn on", card::toggle),
            item(autoTrim.on() ? "Idle trim of Vivaldi is on, turn off" : "Idle trim of Vivaldi is off, turn on", autoTrim::toggle),
            item("Alerts folder", this::openAlerts),
            item(journaling.on() ? "Journal is on, turn off" : "Journal is off, turn on", journaling::toggle),
            new SeparatorMenuItem()));
        if (updates.available()) items.add(item(updates.label().replace("&", ""), () -> updates.act(() -> Platform.runLater(() -> {
            restart = true;
            quit();
        }))));
        items.add(item("Exit rammon", this::quit));
        return items;
    }

    void quit() {
        card.stop();
        tray.remove();
        Platform.exit();
    }
}
