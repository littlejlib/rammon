package littlejlib.rammon;

import littlejlib.rammon.journal.ProcessInfo;

import java.util.Set;

/// Which processes must never be ended from rammon.
public final class Protection {

    static final Set<String> WINDOWS = Set.of("system", "registry", "memory compression", "secure system", "smss.exe", "csrss.exe",
        "wininit.exe", "winlogon.exe", "services.exe", "lsass.exe", "lsaiso.exe", "svchost.exe", "dwm.exe", "fontdrvhost.exe");

    /// Why it cannot be ended, or null when it can. `critical` is Windows' own mark on the process.
    public static String reason(ProcessInfo p, boolean critical, long self) {
        if (p.pid() == self) return "It is rammon itself. Use Exit in the tray menu.";
        if (p.pid() <= 4 || critical || WINDOWS.contains(p.name().toLowerCase()))
            return "It is part of Windows. Ending it could crash the PC or sign you out.";
        return null;
    }
}
