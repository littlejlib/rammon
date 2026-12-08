package littlejlib.rammon.win;

import littlejlib.rammon.Display;

import java.lang.foreign.*;

import static littlejlib.rammon.win.Win32.*;

/// A native popup menu: arrows, Enter, Esc and the underlined single letter all work.
final class TrayMenu {

    static final int TASK_MANAGER = 1, RESOURCE_MONITOR = 2, EXIT = 3, UPDATE = 4, ALERTS = 5, JOURNAL = 6, AUTOTRIM = 7, UNSEEN = 8, PICTURE = 9, MAP = 10;
    static final int GRAYED = 0x1, SEPARATOR = 0x800, FLAGS = 0x2 | 0x20 | 0x100;

    /// The chosen item, or 0.
    static int show(MemorySegment hwnd, Display d, String unseen, String update, boolean journal, boolean autoTrim, int x, int y) throws Throwable {
        try (var a = Arena.ofConfined()) {
            var menu = (MemorySegment) CreatePopupMenu.invokeExact();
            if (unseen != null) {
                item(a, menu, 0, UNSEEN, "&Alert: " + unseen.replace("&", "&&"));
                item(a, menu, SEPARATOR, 0, "");
            }
            for (var line : d.lines()) item(a, menu, GRAYED, 0, line);
            item(a, menu, SEPARATOR, 0, "");
            item(a, menu, 0, TASK_MANAGER, "&Task Manager");
            item(a, menu, 0, RESOURCE_MONITOR, "&Resource Monitor");
            item(a, menu, 0, PICTURE, "RAM &picture");
            item(a, menu, 0, MAP, "RAM &map, live in the browser");
            item(a, menu, SEPARATOR, 0, "");
            item(a, menu, 0, AUTOTRIM, autoTrim ? "Idle trim of &Vivaldi is on, turn off" : "Idle trim of &Vivaldi is off, turn on");
            item(a, menu, 0, ALERTS, "Alerts &folder");
            item(a, menu, 0, JOURNAL, journal ? "&Journal is on, turn off" : "&Journal is off, turn on");
            item(a, menu, SEPARATOR, 0, "");
            if (update != null) item(a, menu, 0, UPDATE, update);
            item(a, menu, 0, EXIT, "E&xit rammon");
            var front = (int) SetForegroundWindow.invokeExact(hwnd);
            var chosen = (int) TrackPopupMenu.invokeExact(menu, FLAGS, x, y, 0, hwnd, NULL);
            var posted = (int) PostMessageW.invokeExact(hwnd, 0, 0L, 0L);
            var destroyed = (int) DestroyMenu.invokeExact(menu);
            return chosen;
        }
    }

    static void item(Arena a, MemorySegment menu, int flags, int id, String text) throws Throwable {
        var added = (int) AppendMenuW.invokeExact(menu, flags, (long) id, wide(a, text));
    }

    /// Opens with the registered handler; false when there is none.
    static boolean open(String program) throws Throwable { return open(program, null); }

    static boolean open(String program, String parameters) throws Throwable {
        try (var a = Arena.ofConfined()) {
            var args = parameters == null ? NULL : wide(a, parameters);
            var result = (MemorySegment) ShellExecuteW.invokeExact(NULL, wide(a, "open"), wide(a, program),
                args, NULL, 1);
            return result.address() > 32;
        }
    }
}
