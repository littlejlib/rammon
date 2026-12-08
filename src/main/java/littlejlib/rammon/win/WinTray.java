package littlejlib.rammon.win;

import jarrunner.jr.apputils.JrApp;
import littlejlib.rammon.*;
import littlejlib.rammon.journal.Alert;
import littlejlib.rammon.journal.Journal;
import littlejlib.rammon.picture.win.WinRamPicture;
import java.nio.file.Path;

import java.lang.foreign.*;
import java.lang.invoke.*;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

import static littlejlib.rammon.win.Nid.*;
import static littlejlib.rammon.win.Win32.*;

/// One thread: a hidden top-level window, its message loop and a timer. The window is not
/// message-only, which would never hear Explorer's TaskbarCreated broadcast.
public final class WinTray implements Tray {

    static final String CLASS = "littlejlib.rammon";
    static final int CALLBACK = 0x8001, WM_DESTROY = 0x2, WM_CLOSE = 0x10, WM_ENDSESSION = 0x16, WM_SETTINGCHANGE = 0x1A,
        WM_DISPLAYCHANGE = 0x7E, WM_CONTEXTMENU = 0x7B, WM_TIMER = 0x113, WM_DPICHANGED = 0x2E0, NIN_SELECT = 0x400, NIN_KEYSELECT = 0x401,
        ALERT = 0x8002, SAMPLED = 0x8003, TEST_ALERT = 0x8004;
    static final int PERIOD_MILLIS = 2000, TRIM_AFTER_TICKS = 5;

    static final int UPDATE_CHECK_TICKS = 1800;

    final Updates updates = new Updates();
    final Journaling journaling;
    final Queue<Alert> alerts = new ConcurrentLinkedQueue<>();

    final AutoTrim autoTrim;

    public WinTray(Journaling journaling, AutoTrim autoTrim) {
        this.journaling = journaling;
        this.autoTrim = autoTrim;
    }
    MemoryProbe probe;
    boolean restart;

    public boolean restartWanted() { return restart; }
    int ticks;
    MemorySegment hwnd, icon = NULL;
    Nid nid;
    Display shown;
    String unseen, shownUnseen;
    Style style;
    int taskbarCreated, ticksToTrim = TRIM_AFTER_TICKS;
    boolean menuOpen;
    long menuClosedAt;

    @Override public void run(MemoryProbe probe) {
        this.probe = probe;
        try (var a = Arena.ofConfined()) {
            if (!running(a).equals(NULL)) return;
            var aware = (int) SetProcessDpiAwarenessContext.invokeExact(handle(-4L));
            taskbarCreated = (int) RegisterWindowMessageW.invokeExact(wide(a, "TaskbarCreated"));
            hwnd = window(a);
            nid = new Nid(hwnd, CALLBACK);
            unseen = journaling.unseen();
            refresh();
            add();
            var timer = (long) SetTimer.invokeExact(hwnd, 1L, PERIOD_MILLIS, NULL);
            updates.checkQuietly();
            journaling.start(this::alert, () -> post(SAMPLED));
            autoTrim.start(() -> post(SAMPLED));
            var msg = a.allocate(48, 8);
            while ((int) GetMessageW.invokeExact(msg, NULL, 0, 0) > 0) {
                var done = (long) DispatchMessageW.invokeExact(msg);
            }
        } catch (Throwable t) { throw fail(t); }
    }

    /// From the journal thread.
    void alert(Alert a) {
        alerts.add(a);
        post(ALERT);
    }

    void post(int message) {
        try { var posted = (int) PostMessageW.invokeExact(hwnd, message, 0L, 0L); }
        catch (Throwable t) { throw fail(t); }
    }

    void showAlerts() throws Throwable {
        for (Alert a; (a = alerts.poll()) != null; ) {
            nid.balloon(a.title(), a.detail()).send(NIM_MODIFY, NIF_INFO | NIF_SHOWTIP);
            mark(a.title());
        }
    }

    /// From the update thread: close the window, then start the new exe once the loop has ended.
    void requestRestart() {
        restart = true;
        quitRunning();
    }

    /// Writes a picture of all RAM and, if asked, shows it; Edge when nothing is registered for SVG.
    public static Path picture(boolean show) {
        var file = WinRamPicture.write(Journal.defaultDir().resolve("pictures"));
        try {
            if (show && !TrayMenu.open(file.toString())) TrayMenu.open("msedge.exe", "\"" + file + "\"");
        } catch (Throwable t) { throw fail(t); }
        return file;
    }

    public static void browse(String address) {
        try { TrayMenu.open(address); }
        catch (Throwable t) { throw fail(t); }
    }

    /// The map server is its own process, so the tray stays small.
    static void startMap() throws java.io.IOException {
        var exe = JrApp.exe();
        if (exe.isPresent()) new ProcessBuilder(exe.get().toString(), "web")
            .redirectOutput(ProcessBuilder.Redirect.DISCARD)
            .redirectError(ProcessBuilder.Redirect.appendTo(ErrorLog.file())).start();
    }

    public static void testAlert() { send(TEST_ALERT); }

    public static void quitRunning() { send(WM_CLOSE); }

    static void send(int message) {
        try (var a = Arena.ofConfined()) {
            var w = running(a);
            if (!w.equals(NULL)) { var posted = (int) PostMessageW.invokeExact(w, message, 0L, 0L); }
        } catch (Throwable t) { throw fail(t); }
    }

    static MemorySegment running(Arena a) throws Throwable {
        return (MemorySegment) FindWindowW.invokeExact(wide(a, CLASS), NULL);
    }

    MemorySegment window(Arena a) throws Throwable {
        var type = MethodType.methodType(long.class, MemorySegment.class, int.class, long.class, long.class);
        var target = MethodHandles.lookup().findVirtual(WinTray.class, "proc", type).bindTo(this);
        var upcall = LINKER.upcallStub(target, FunctionDescriptor.of(L, P, I, L, L), Arena.global());
        var name = wide(a, CLASS);
        var module = (MemorySegment) GetModuleHandleW.invokeExact(NULL);
        var wc = a.allocate(80, 8);
        wc.set(I, 0, 80);
        wc.set(P, 8, upcall);
        wc.set(P, 24, module);
        wc.set(P, 64, name);
        if ((short) RegisterClassExW.invokeExact(wc) == 0) throw new IllegalStateException("RegisterClassExW failed");
        var w = (MemorySegment) CreateWindowExW.invokeExact(0x80, name, name, 0x80000000, 0, 0, 0, 0, NULL, NULL, module, NULL);
        if (w.equals(NULL)) throw new IllegalStateException("CreateWindowExW failed");
        return w;
    }

    long proc(MemorySegment h, int msg, long w, long l) {
        try {
            if (msg == taskbarCreated && taskbarCreated != 0) { add(); return 0; }
            switch (msg) {
                case CALLBACK -> callback((int) (l & 0xFFFF), (short) w, (short) (w >> 16));
                case WM_TIMER -> tick();
                case ALERT -> showAlerts();
                case TEST_ALERT -> {
                    System.out.println("test alert accepted by Windows: " + nid.balloon("rammon", "This is a test alert.").send(NIM_MODIFY, NIF_INFO | NIF_SHOWTIP));
                    mark("test alert");
                }
                case SAMPLED -> ticksToTrim = TRIM_AFTER_TICKS;
                case WM_SETTINGCHANGE, WM_DISPLAYCHANGE, WM_DPICHANGED -> refresh();
                case WM_ENDSESSION -> { if (w != 0) nid.send(NIM_DELETE, 0); }
                case WM_CLOSE -> { var destroyed = (int) DestroyWindow.invokeExact(h); }
                case WM_DESTROY -> { nid.send(NIM_DELETE, 0); PostQuitMessage.invokeExact(0); }
                default -> { return (long) DefWindowProcW.invokeExact(h, msg, w, l); }
            }
        } catch (Throwable t) { t.printStackTrace(); }
        return 0;
    }

    void callback(int event, int x, int y) throws Throwable {
        if (event != NIN_SELECT && event != NIN_KEYSELECT && event != WM_CONTEXTMENU) return;
        if (menuOpen || System.nanoTime() - menuClosedAt < 300_000_000L) return;
        menuOpen = true;
        refresh();
        var chosen = TrayMenu.show(hwnd, shown, unseen, updates.available() ? updates.label() : null, journaling.on(), autoTrim.on(), x, y);
        menuOpen = false;
        menuClosedAt = System.nanoTime();
        ticksToTrim = TRIM_AFTER_TICKS;
        switch (chosen) {
            case TrayMenu.TASK_MANAGER -> TrayMenu.open("taskmgr.exe");
            case TrayMenu.RESOURCE_MONITOR -> TrayMenu.open("resmon.exe");
            case TrayMenu.PICTURE -> Thread.ofPlatform().daemon().start(() -> picture(true));
            case TrayMenu.MAP -> startMap();
            case TrayMenu.EXIT -> { var destroyed = (int) DestroyWindow.invokeExact(hwnd); }
            case TrayMenu.UPDATE -> updates.act(this::requestRestart);
            case TrayMenu.ALERTS, TrayMenu.UNSEEN -> {
                TrayMenu.open(journaling.alerts().toString());
                mark(null);
            }
            case TrayMenu.JOURNAL -> journaling.toggle();
            case TrayMenu.AUTOTRIM -> autoTrim.toggle();
            default -> nid.send(NIM_SETFOCUS, 0);
        }
    }

    /// Redraws the icon only when the number or the taskbar changed.
    void refresh() throws Throwable {
        var next = Display.of(probe.read());
        var nextStyle = Style.current();
        var marked = (unseen == null) != (shownUnseen == null);
        var redraw = marked || shown == null || !nextStyle.equals(style) || !next.number().equals(shown.number()) || next.full() != shown.full();
        if (!redraw && next.equals(shown) && java.util.Objects.equals(unseen, shownUnseen)) return;
        var old = icon;
        if (redraw) icon = IconPainter.icon(next, nextStyle, unseen != null);
        shownUnseen = unseen;
        shown = next;
        style = nextStyle;
        nid.icon(icon).tip(unseen == null ? next.tooltip() : "Alert: " + unseen + "\n" + next.tooltip()).send(NIM_MODIFY, NIF_ICON | NIF_TIP | NIF_SHOWTIP);
        if (redraw && !old.equals(NULL)) { var destroyed = (int) DestroyIcon.invokeExact(old); }
    }

    void mark(String title) throws Throwable {
        journaling.unseen(title);
        unseen = title;
        refresh();
    }

    void add() {
        if (nid.send(NIM_ADD, NIF_MESSAGE | NIF_ICON | NIF_TIP | NIF_SHOWTIP)) nid.send(NIM_SETVERSION, 0);
    }

    /// Once per quiet stretch, hand the unused pages back to Windows.
    void tick() throws Throwable {
        if (++ticks % UPDATE_CHECK_TICKS == 0) updates.checkQuietly();
        refresh();
        if (ticksToTrim > 0 && --ticksToTrim == 0) {
            System.gc();
            var trimmed = (int) SetProcessWorkingSetSize.invokeExact(handle(-1L), -1L, -1L);
        }
    }
}
