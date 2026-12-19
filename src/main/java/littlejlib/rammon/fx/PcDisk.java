package littlejlib.rammon.fx;

import javafx.application.Platform;
import javafx.scene.input.*;
import littlejlib.rammon.journal.Vitals;
import littlejlib.rammon.win.WinProcessActions;

import java.time.Duration;
import java.time.Instant;
import java.util.*;

/// What is different when the focus is on the disk's space: folders instead of apps, from a saved scan that is made again on demand.
final class PcDisk {

    final PcWindow w;
    boolean scanning;
    /// What the list shows now; its lines are made again only when this changes, because a scan does not change by itself.
    List<Object> filled;

    PcDisk(PcWindow w) { this.w = w; }

    /// A disk that was never scanned is scanned the first time one looks at it.
    void entered() {
        var f = w.folders();
        if (f == null || scanning) return;
        if (!f.known()) {
            scan();
            return;
        }
        var i = f.info();
        w.maps.busy = "Scanned " + ago(Duration.between(f.scanned(), Instant.now())) + " ago: " + String.format(Locale.ROOT, "%,d", i.files()) + " files"
            + (i.unreadable() > 0 ? ", " + i.unreadable() + " places could not be read" : "") + ". F5 scans again.";
    }

    static String ago(Duration d) {
        return d.toDays() > 1 ? d.toDays() + " days" : d.toHours() > 1 ? d.toHours() + " hours" : Math.max(1, d.toMinutes()) + (d.toMinutes() > 1 ? " minutes" : " minute");
    }

    void scan() {
        var f = w.folders();
        if (f == null || scanning) return;
        scanning = true;
        say("Scanning the disk ... (some Windows folders cannot be read without elevation)");
        Thread.ofPlatform().daemon().name("rammon-scan").start(() -> {
            try {
                f.scan(n -> Platform.runLater(() -> say("Scanning the disk: " + String.format(Locale.ROOT, "%,d", n) + " files ...")));
                Platform.runLater(() -> {
                    scanning = false;
                    filled = null;
                    w.view.forget();
                    w.readNow();
                });
            } catch (Exception e) {
                Platform.runLater(() -> say("The scan did not work: " + e.getMessage()));
            }
        });
    }

    void say(String text) {
        w.maps.busy = text;
        if (w.view.onDisk()) w.maps.draw();
    }

    void fill() {
        var f = w.folders();
        if (f == null) return;
        w.list.columns("Folder", Heading.FOLDERS, null, false);
        var now = Arrays.<Object>asList(List.copyOf(w.view.path), w.list.typed(), f.scanned(), w.view.block);
        if (now.equals(filled) && w.list.table.getRoot().getChildren().stream().noneMatch(i -> i.getValue().folder().isEmpty())) return;
        filled = now;
        var total = w.view.pc.read().vitals().sensors().volumes().stream().filter(Vitals::system).mapToLong(v -> v.total()).findFirst().orElse(1);
        w.list.show(Rows.folders(w.view.node(), w.view.path, f, total, w.list.typed(), w.view.block), new ListRow("", "", 0, steps(), List.of(), List.of(), 0));
    }

    List<String> steps() {
        var out = new ArrayList<>(w.view.path);
        if (!w.view.block.isEmpty()) out.add(w.view.block);
        return out;
    }

    /// The folder chosen in the half that has the keyboard.
    String chosen() {
        var row = w.maps.isFocused() ? null : w.list.selected();
        return w.folders() == null ? null : w.folders().path(row == null ? steps() : row.folder());
    }

    void reveal() {
        var p = chosen();
        if (p != null) WinProcessActions.reveal(p);
    }

    void copy() {
        var p = chosen();
        if (p == null) return;
        var c = new ClipboardContent();
        c.putString(p);
        Clipboard.getSystemClipboard().setContent(c);
    }

    /// Enter on a line of the list goes into that folder.
    void enter(ListRow row) {
        w.view.path.clear();
        w.view.path.addAll(row.folder().subList(0, row.folder().size() - 1));
        w.view.block = row.folder().getLast();
        w.view.enter();
    }
}
