package littlejlib.rammon.fx;

import javafx.application.Platform;
import javafx.scene.control.*;
import javafx.scene.input.*;
import javafx.scene.layout.*;
import javafx.stage.Window;
import littlejlib.rammon.journal.ProcessInfo;

import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.function.Supplier;

import static littlejlib.rammon.fx.Snapshot.size;

/// What can be done to a target, from the menu or its key.
final class Actions {

    final Host host;
    final Window owner;
    final Runnable changed;
    /// The key of "show where the program is" in this window's menu; empty where the key means something else.
    String revealKey = "F4";

    Actions(Host host, Window owner, Runnable changed) {
        this.host = host;
        this.owner = owner;
        this.changed = changed;
    }

    ContextMenu menu(Target t, Target app) {
        var menu = new ContextMenu();
        if (!t.wholeApp()) menu.getItems().add(item("End process", "Del", () -> end(t)));
        menu.getItems().addAll(
            item("End whole app (" + app.processes().size() + ")", "F8", () -> end(app)),
            item(host.reclaimLabel(), "F6", () -> reclaim(t)),
            item(host.revealLabel(), revealKey, () -> location(t)),
            item("Properties", "F9", () -> properties(t)),
            item("Copy details", "F10", () -> copy(t)));
        return menu;
    }

    static MenuItem item(String text, String key, Runnable action) {
        var item = new MenuItem();
        var gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);
        var line = new HBox(26, new Label(text), gap, new Label(key));
        line.setMinWidth(300);
        line.setMaxWidth(300);
        item.setGraphic(line);
        item.setOnAction(e -> action.run());
        return item;
    }

    void end(Target t) {
        var allowed = new ArrayList<ProcessInfo>();
        String refusal = null;
        for (var p : t.processes()) {
            var reason = host.refusal(p);
            if (reason == null) allowed.add(p);
            else refusal = reason;
        }
        if (allowed.isEmpty()) {
            Dialogs.tell(owner, t.app() + " cannot be ended", refusal);
            return;
        }
        var left = t.processes().size() - allowed.size();
        var text = "Frees about " + size(allowed.stream().mapToLong(ProcessInfo::privateWorkingSet).sum()) + ". " + host.endWarning(t)
            + (left > 0 ? " " + left + " protected processes are left running." : "");
        Dialogs.confirm(owner, "End " + t.title() + "?", text, "End", () -> kill(t, allowed));
    }

    void kill(Target t, List<ProcessInfo> chosen) { background("Not all ended", () -> host.end(t, chosen), 500); }

    void reclaim(Target t) {
        var question = host.reclaimQuestion(t);
        Runnable go = () -> background(t.app(), () -> host.reclaim(t), 0);
        if (question == null) go.run();
        else Dialogs.confirm(owner, t.app(), question, "Go ahead", go);
    }

    /// The window is read again afterwards; a text that comes back is shown.
    void background(String title, Supplier<String> work, long settleMillis) {
        Thread.ofPlatform().daemon().start(() -> {
            String trouble;
            try {
                trouble = work.get();
                Thread.sleep(settleMillis);
            } catch (InterruptedException e) { return; }
            catch (RuntimeException e) {
                e.printStackTrace();
                trouble = "It did not work: " + e.getMessage();
            }
            var text = trouble;
            Platform.runLater(() -> {
                if (text != null) Dialogs.tell(owner, title, text);
                changed.run();
            });
        });
    }

    String path(Target t) {
        return t.processes().stream().map(p -> host.path(p.pid())).filter(Objects::nonNull).findFirst().orElse(null);
    }

    void location(Target t) {
        var path = path(t);
        if (path == null) Dialogs.tell(owner, t.app(), host.name() + " does not let rammon see where this program is.");
        else host.reveal(path);
    }

    String details(Target t) {
        var p = t.processes().stream().max(Comparator.comparingLong(ProcessInfo::privateWorkingSet)).orElseThrow();
        var path = host.path(p.pid());
        var command = host.commandLine(p.pid());
        var age = Duration.between(p.started(), Instant.now());
        var handles = t.processes().stream().mapToInt(ProcessInfo::handles).sum();
        return t.title() + "\nFile: " + (path == null ? "not available" : path)
            + "\nCommand line: " + (command == null || command.isBlank() ? "not available" : command)
            + "\nPID " + p.pid() + ", started by PID " + p.parentPid() + ", " + age.toHours() + " h " + age.toMinutesPart() + " min ago"
            + "\nIn RAM " + size(t.inRam()) + ", " + host.ownName().toLowerCase() + " "
            + size(t.processes().stream().mapToLong(ProcessInfo::privateBytes).sum()) + (handles > 0 ? ", handles " + handles : "");
    }

    void properties(Target t) {
        var location = new Button("F4 " + host.revealLabel());
        var system = new Button("F9 " + host.propertiesLabel());
        var close = new Button("Esc Close");
        var stage = Dialogs.open(owner, t.app(), details(t), location, system, close);
        Runnable file = () -> {
            var path = path(t);
            if (path != null) host.fileProperties(path);
        };
        location.setOnAction(e -> location(t));
        system.setOnAction(e -> file.run());
        close.setOnAction(e -> stage.close());
        stage.getScene().addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() == KeyCode.F4) location(t);
            if (e.getCode() == KeyCode.F9) file.run();
        });
        stage.show();
    }

    void copy(Target t) {
        var content = new ClipboardContent();
        content.putString(details(t));
        Clipboard.getSystemClipboard().setContent(content);
    }
}
