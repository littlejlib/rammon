package littlejlib.rammon.mac;

import jarrunner.jr.apputils.JrApp;
import littlejlib.rammon.*;
import littlejlib.rammon.journal.Journal;

import java.awt.*;
import java.io.IOException;
import java.time.Duration;
import java.util.Locale;
import java.util.concurrent.*;

/// The menu bar icon. Timer and menu work happen off the AWT thread; only widgets are touched on it.
final class MacMenu {

    final Updates updates = new Updates();
    final Journaling journaling = new Journaling(MacMain.journal());
    final Menu status = new Menu("RAM"), apps = new Menu("Quit or restart an app");
    final MenuItem unseen = new MenuItem(), update = new MenuItem("Check for updates"), journal = new MenuItem();
    final PopupMenu menu = new PopupMenu();
    TrayIcon icon;
    String shown;
    boolean restart;
    final CountDownLatch closed = new CountDownLatch(1);

    /// True when a new version was put in place and the app should start again.
    boolean run() throws Exception {
        build();
        EventQueue.invokeAndWait(() -> {
            try {
                icon = new TrayIcon(MenuIcon.draw(0, 1, false), "rammon", menu);
                icon.setImageAutoSize(true);
                SystemTray.getSystemTray().add(icon);
            } catch (AWTException e) { throw new IllegalStateException(e); }
        });
        var timer = Executors.newSingleThreadScheduledExecutor(Thread.ofPlatform().daemon().name("menubar").factory());
        timer.scheduleWithFixedDelay(() -> safely(this::refresh), 0, 5, TimeUnit.SECONDS);
        timer.scheduleWithFixedDelay(() -> safely(this::listApps), 2, 60, TimeUnit.SECONDS);
        timer.scheduleWithFixedDelay(updates::checkQuietly, 5, Duration.ofHours(1).toSeconds(), TimeUnit.SECONDS);
        journaling.start(a -> {
            journaling.unseen(a.title());
            Dialog.notify(a.title(), a.detail());
        }, () -> {});
        closed.await();
        timer.shutdownNow();
        EventQueue.invokeAndWait(() -> SystemTray.getSystemTray().remove(icon));
        return restart;
    }

    void build() {
        status.add(new MenuItem(""));
        status.add(new MenuItem(""));
        status.add(new MenuItem(""));
        menu.add(status);
        unseen.addActionListener(e -> background(this::openAlerts));
        menu.addSeparator();
        item("Live RAM map", MacMain::startMap);
        item("RAM picture", () -> MacPicture.show(MacPicture.write()));
        item("Alerts folder", this::openAlerts);
        menu.addSeparator();
        menu.add(apps);
        item("Squeeze all (experimental)...", () -> {
            if (Dialog.confirm(Squeeze.WARNING, "Squeeze")) Dialog.tell(Squeeze.run());
        });
        item("Ask apps to release memory (admin)...", () -> {
            if (Dialog.confirm(Release.WARNING, "Continue")) Dialog.tell(Release.run());
        });
        menu.addSeparator();
        journal.addActionListener(e -> background(journaling::toggle));
        menu.add(journal);
        update.addActionListener(e -> updates.act(() -> {
            restart = true;
            closed.countDown();
        }));
        if (updates.available()) menu.add(update);
        item("Quit rammon", closed::countDown);
    }

    interface Action { void run() throws Exception; }

    void item(String label, Action action) {
        var item = new MenuItem(label);
        item.addActionListener(e -> background(action));
        menu.add(item);
    }

    static void background(Action action) { Thread.ofPlatform().daemon().start(() -> safely(action)); }

    static void safely(Action action) {
        try { action.run(); }
        catch (Throwable t) { t.printStackTrace(); }
    }

    void openAlerts() {
        journaling.unseen(null);
        Sh.run("open", journaling.alerts().toString());
    }

    void refresh() {
        var m = Vm.read();
        var alert = journaling.unseen();
        var percent = m.stats().percent();
        var key = percent + " " + m.level() + " " + (alert != null);
        var image = key.equals(shown) ? null : MenuIcon.draw(percent, m.level(), alert != null);
        shown = key;
        EventQueue.invokeLater(() -> {
            if (image != null) icon.setImage(image);
            icon.setToolTip("RAM " + percent + "%, pressure " + m.pressure());
            status.setLabel("RAM " + percent + "%, pressure " + m.pressure());
            status.getItem(0).setLabel(gb("Used", m.used()) + " of " + gb("", m.total()).strip());
            status.getItem(1).setLabel(gb("Compressed", m.compressed()));
            status.getItem(2).setLabel(gb("Swap on disk", m.swapUsed()));
            journal.setLabel(journaling.on() ? "Stop the journal" : "Start the journal");
            update.setLabel(updates.label().replace("&", ""));
            if (alert == null) menu.remove(unseen);
            else {
                unseen.setLabel("Alert: " + alert);
                if (unseen.getParent() == null) menu.insert(unseen, 1);
            }
        });
    }

    static String gb(String label, long bytes) { return String.format(Locale.ROOT, "%s %.1f GB", label, Squeeze.gb(bytes)); }

    void listApps() {
        var largest = MacApps.list().stream().limit(8).toList();
        EventQueue.invokeLater(() -> {
            apps.removeAll();
            for (var app : largest) {
                var sub = new Menu(app.name() + "  " + (app.bytes() >> 20) + " MB");
                for (var restartIt : new boolean[]{false, true}) {
                    var choice = new MenuItem(restartIt ? "Restart" : "Quit");
                    choice.addActionListener(e -> background(() -> {
                        if (Dialog.confirm(choice.getLabel() + " " + app.name() + "?", choice.getLabel()))
                            Dialog.tell(MacApps.act(app, restartIt));
                        listApps();
                    }));
                    sub.add(choice);
                }
                apps.add(sub);
            }
        });
    }
}
