package littlejlib.rammon;

import jarrunner.jr.apputils.*;

import java.time.Duration;

/// The tray's side of updating: a quiet check once a day, and one menu item that checks or updates.
public final class Updates {

    volatile UpdateResult last;
    volatile boolean busy;

    public boolean available() { return JrApp.launchedByJr(); }

    /// Cheap to call often: it asks the release only when a day has passed.
    public void checkQuietly() {
        if (available()) Updater.inBackground(Duration.ofDays(1), r -> last = r);
    }

    public String label() {
        var r = last;
        if (busy) return "Updating...";
        if (r == null) return "Check for &updates";
        if (r.status() == UpdateResult.Status.NEWER) return "&Update now and restart";
        return r.ok() ? "&Up to date, check again" : "Update check failed, try &again";
    }

    /// Off the tray thread; `restart` runs only when a new version was put in place.
    public void act(Runnable restart) {
        if (busy) return;
        busy = true;
        var update = last != null && last.status() == UpdateResult.Status.NEWER;
        Thread.ofPlatform().daemon().start(() -> {
            try {
                var r = update ? Updater.update() : Updater.check();
                last = r;
                if (r.updated()) restart.run();
            } finally { busy = false; }
        });
    }
}
