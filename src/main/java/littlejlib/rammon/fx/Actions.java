package littlejlib.rammon.fx;

import javafx.application.Platform;
import javafx.scene.control.*;
import javafx.scene.input.*;
import javafx.stage.Window;
import littlejlib.rammon.Protection;
import littlejlib.rammon.journal.ProcessInfo;
import littlejlib.rammon.journal.win.WinProcessProbe;
import littlejlib.rammon.picture.win.WinRamPicture;
import littlejlib.rammon.win.*;

import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

import static littlejlib.rammon.fx.Snapshot.size;

/// What can be done to a target, from the menu or its key.
final class Actions {

    final Window owner;
    final Runnable changed;

    Actions(Window owner, Runnable changed) {
        this.owner = owner;
        this.changed = changed;
    }

    ContextMenu menu(Target t, Target app) {
        var menu = new ContextMenu();
        if (!t.wholeApp()) menu.getItems().add(item("End process", "Del", () -> end(t)));
        menu.getItems().addAll(
            item("End whole app (" + app.processes().size() + ")", "F8", () -> end(app)),
            item("Trim: move idle memory out of RAM", "F6", () -> trim(t)),
            item("Open file location", "F4", () -> location(t)),
            item("Properties", "F9", () -> properties(t)),
            item("Copy details", "F10", () -> copy(t)));
        return menu;
    }

    static MenuItem item(String text, String key, Runnable action) {
        var item = new MenuItem(text + "    " + key);
        item.setMnemonicParsing(false);
        item.setOnAction(e -> action.run());
        return item;
    }

    void end(Target t) {
        var self = ProcessHandle.current().pid();
        var allowed = new ArrayList<ProcessInfo>();
        String refusal = null;
        for (var p : t.processes()) {
            var reason = Protection.reason(p, WinProcessActions.critical(p.pid()), self);
            if (reason == null) allowed.add(p);
            else refusal = reason;
        }
        if (allowed.isEmpty()) {
            Dialogs.tell(owner, t.app() + " cannot be ended", refusal);
            return;
        }
        var left = t.processes().size() - allowed.size();
        var text = "Frees about " + size(allowed.stream().mapToLong(ProcessInfo::privateWorkingSet).sum()) + ". Unsaved work in it is lost."
            + (left > 0 ? " " + left + " protected processes are left running." : "");
        Dialogs.confirm(owner, "End " + t.title() + "?", text, "End", () -> kill(allowed));
    }

    /// Only a process that is still the one listed: Windows reuses process numbers.
    void kill(List<ProcessInfo> chosen) {
        var now = new WinProcessProbe().snapshot().stream().collect(Collectors.toMap(ProcessInfo::pid, ProcessInfo::started, (a, b) -> a));
        var failed = chosen.stream().filter(p -> p.started().equals(now.get(p.pid())))
            .filter(p -> !WinProcessActions.end(p.pid())).count();
        if (failed > 0) Dialogs.tell(owner, "Not all ended",
            failed + " could not be ended. Windows denied access: they may run as administrator or have just closed.");
        Thread.ofPlatform().daemon().start(() -> {
            try { Thread.sleep(500); }
            catch (InterruptedException e) { return; }
            Platform.runLater(changed);
        });
    }

    void trim(Target t) {
        var trimmer = new WinTrimmer();
        var done = t.processes().stream().filter(p -> trimmer.trim(p.pid())).count();
        if (done < t.processes().size()) Dialogs.tell(owner, "Trim", "Trimmed " + done + " of " + t.processes().size() + " processes.");
        changed.run();
    }

    static String path(Target t) {
        return t.processes().stream().map(p -> WinProcessActions.path(p.pid())).filter(Objects::nonNull).findFirst().orElse(null);
    }

    void location(Target t) {
        var path = path(t);
        if (path == null) Dialogs.tell(owner, t.app(), "Windows does not let rammon see where this program is.");
        else WinProcessActions.reveal(path);
    }

    static String details(Target t) {
        var p = t.processes().stream().max(Comparator.comparingLong(ProcessInfo::privateWorkingSet)).orElseThrow();
        var path = WinProcessActions.path(p.pid());
        var command = WinRamPicture.commandLine(p.pid());
        var age = Duration.between(p.started(), Instant.now());
        return t.title() + "\nFile: " + (path == null ? "not available" : path)
            + "\nCommand line: " + (command == null || command.isBlank() ? "not available" : command)
            + "\nPID " + p.pid() + ", started by PID " + p.parentPid() + ", " + age.toHours() + " h " + age.toMinutesPart() + " min ago"
            + "\nIn RAM " + size(t.inRam()) + ", committed " + size(t.processes().stream().mapToLong(ProcessInfo::privateBytes).sum())
            + ", handles " + t.processes().stream().mapToInt(ProcessInfo::handles).sum();
    }

    void properties(Target t) {
        var location = new Button("F4 Open location");
        var windows = new Button("F9 Windows properties");
        var close = new Button("Esc Close");
        var stage = Dialogs.open(owner, t.app(), details(t), location, windows, close);
        Runnable file = () -> {
            var path = path(t);
            if (path != null) WinProcessActions.fileProperties(path);
        };
        location.setOnAction(e -> location(t));
        windows.setOnAction(e -> file.run());
        close.setOnAction(e -> stage.close());
        stage.getScene().addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() == KeyCode.F4) location(t);
            if (e.getCode() == KeyCode.F9) file.run();
        });
        stage.show();
    }

    static void copy(Target t) {
        var content = new ClipboardContent();
        content.putString(details(t));
        Clipboard.getSystemClipboard().setContent(content);
    }
}
