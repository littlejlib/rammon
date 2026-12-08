package littlejlib.rammon.win;

import java.lang.foreign.*;

import static java.lang.foreign.ValueLayout.*;
import static littlejlib.rammon.win.Win32.*;

/// The two things about the taskbar that change how the icon is drawn.
record Style(int size, boolean light) {

    static Style current() { return new Style(iconSize(), lightTaskbar()); }

    static int iconSize() {
        try (var a = Arena.ofConfined()) {
            var taskbar = (MemorySegment) FindWindowW.invokeExact(wide(a, "Shell_TrayWnd"), NULL);
            var dpi = taskbar.equals(NULL) ? 96 : (int) GetDpiForWindow.invokeExact(taskbar);
            return (int) GetSystemMetricsForDpi.invokeExact(49, dpi == 0 ? 96 : dpi);
        } catch (Throwable t) { throw fail(t); }
    }

    static boolean lightTaskbar() {
        try (var a = Arena.ofConfined()) {
            var value = a.allocate(JAVA_INT);
            var length = a.allocateFrom(JAVA_INT, 4);
            var error = (int) RegGetValueW.invokeExact(handle(0xFFFFFFFF80000001L),
                wide(a, "Software\\Microsoft\\Windows\\CurrentVersion\\Themes\\Personalize"),
                wide(a, "SystemUsesLightTheme"), 0x10, NULL, value, length);
            return error == 0 && value.get(JAVA_INT, 0) != 0;
        } catch (Throwable t) { throw fail(t); }
    }
}
