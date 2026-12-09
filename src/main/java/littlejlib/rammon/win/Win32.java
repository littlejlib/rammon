package littlejlib.rammon.win;

import java.lang.foreign.*;
import java.lang.invoke.MethodHandle;
import java.nio.charset.StandardCharsets;

import static java.lang.foreign.ValueLayout.*;

/// The Win32 downcalls. Each distinct signature also needs a line in reachability-metadata.json.
final class Win32 {

    static final Linker LINKER = Linker.nativeLinker();
    static final MemorySegment NULL = MemorySegment.NULL;
    static final AddressLayout P = ADDRESS;
    static final ValueLayout.OfInt I = JAVA_INT;
    static final ValueLayout.OfLong L = JAVA_LONG;
    static final SymbolLookup
        USER32 = lib("user32"),
        KERNEL32 = lib("kernel32"),
        SHELL32 = lib("shell32"),
        GDI32 = lib("gdi32"),
        ADVAPI32 = lib("advapi32");

    static final MethodHandle
        GetModuleHandleW = fn(KERNEL32, "GetModuleHandleW", P, P),
        TerminateProcess = fn(KERNEL32, "TerminateProcess", I, P, I),
        IsProcessCritical = fn(KERNEL32, "IsProcessCritical", I, P, P),
        QueryFullProcessImageNameW = fn(KERNEL32, "QueryFullProcessImageNameW", I, P, I, P, P),
        SHObjectProperties = fn(SHELL32, "SHObjectProperties", I, P, I, P, P),
        OpenProcess = fn(KERNEL32, "OpenProcess", P, I, I, I),
        K32EmptyWorkingSet = fn(KERNEL32, "K32EmptyWorkingSet", I, P),
        CloseHandle = fn(KERNEL32, "CloseHandle", I, P),
        GetForegroundWindow = fn(USER32, "GetForegroundWindow", P),
        GetWindowThreadProcessId = fn(USER32, "GetWindowThreadProcessId", I, P, P),
        K32GetPerformanceInfo = fn(KERNEL32, "K32GetPerformanceInfo", I, P, I),
        SetProcessWorkingSetSize = fn(KERNEL32, "SetProcessWorkingSetSize", I, P, L, L),
        RegisterClassExW = fn(USER32, "RegisterClassExW", JAVA_SHORT, P),
        CreateWindowExW = fn(USER32, "CreateWindowExW", P, I, P, P, I, I, I, I, I, P, P, P, P),
        DefWindowProcW = fn(USER32, "DefWindowProcW", L, P, I, L, L),
        GetMessageW = fn(USER32, "GetMessageW", I, P, P, I, I),
        DispatchMessageW = fn(USER32, "DispatchMessageW", L, P),
        PostMessageW = fn(USER32, "PostMessageW", I, P, I, L, L),
        PostQuitMessage = fn(USER32, "PostQuitMessage", null, I),
        DestroyWindow = fn(USER32, "DestroyWindow", I, P),
        FindWindowW = fn(USER32, "FindWindowW", P, P, P),
        SetForegroundWindow = fn(USER32, "SetForegroundWindow", I, P),
        SetTimer = fn(USER32, "SetTimer", L, P, L, I, P),
        RegisterWindowMessageW = fn(USER32, "RegisterWindowMessageW", I, P),
        SetProcessDpiAwarenessContext = fn(USER32, "SetProcessDpiAwarenessContext", I, P),
        GetDpiForWindow = fn(USER32, "GetDpiForWindow", I, P),
        GetSystemMetricsForDpi = fn(USER32, "GetSystemMetricsForDpi", I, I, I),
        CreatePopupMenu = fn(USER32, "CreatePopupMenu", P),
        AppendMenuW = fn(USER32, "AppendMenuW", I, P, I, L, P),
        TrackPopupMenu = fn(USER32, "TrackPopupMenu", I, P, I, I, I, I, P, P),
        DestroyMenu = fn(USER32, "DestroyMenu", I, P),
        DrawTextW = fn(USER32, "DrawTextW", I, P, P, I, P, I),
        CreateIconIndirect = fn(USER32, "CreateIconIndirect", P, P),
        DestroyIcon = fn(USER32, "DestroyIcon", I, P),
        Shell_NotifyIconW = fn(SHELL32, "Shell_NotifyIconW", I, I, P),
        ShellExecuteW = fn(SHELL32, "ShellExecuteW", P, P, P, P, P, P, I),
        CreateCompatibleDC = fn(GDI32, "CreateCompatibleDC", P, P),
        DeleteDC = fn(GDI32, "DeleteDC", I, P),
        CreateDIBSection = fn(GDI32, "CreateDIBSection", P, P, P, I, P, P, I),
        CreateBitmap = fn(GDI32, "CreateBitmap", P, I, I, I, I, P),
        CreateFontW = fn(GDI32, "CreateFontW", P, I, I, I, I, I, I, I, I, I, I, I, I, I, P),
        SelectObject = fn(GDI32, "SelectObject", P, P, P),
        DeleteObject = fn(GDI32, "DeleteObject", I, P),
        SetBkMode = fn(GDI32, "SetBkMode", I, P, I),
        SetTextColor = fn(GDI32, "SetTextColor", I, P, I),
        GdiFlush = fn(GDI32, "GdiFlush", I),
        RegGetValueW = fn(ADVAPI32, "RegGetValueW", I, P, P, P, I, P, P, P);

    static SymbolLookup lib(String name) { return SymbolLookup.libraryLookup(name, Arena.global()); }

    static MethodHandle fn(SymbolLookup lib, String name, MemoryLayout result, MemoryLayout... args) {
        var d = result == null ? FunctionDescriptor.ofVoid(args) : FunctionDescriptor.of(result, args);
        return LINKER.downcallHandle(lib.findOrThrow(name), d);
    }

    static MemorySegment wide(Arena a, String s) { return a.allocateFrom(s, StandardCharsets.UTF_16LE); }

    static MemorySegment handle(long address) { return MemorySegment.ofAddress(address); }

    static RuntimeException fail(Throwable t) {
        if (t instanceof Error e) throw e;
        return t instanceof RuntimeException r ? r : new IllegalStateException(t);
    }

    private Win32() {}
}
