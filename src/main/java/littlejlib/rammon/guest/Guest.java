package littlejlib.rammon.guest;

import java.util.List;

/// One guest as rammon sees it from outside: its state, what runs inside when it answers, and what the host pays for it.
/// A number that is not known is -1; a list that is not known is empty.
public record Guest(String name, String kind, String state, List<String> settings, Mem mem, String pressure, String load,
    List<Proc> busiest, Host host, String note) {

    /// Bytes. used is what applications hold (total less what the guest could hand back), cache is what it can drop.
    public record Mem(long total, long used, long free, long cache, long compressed, long swapUsed, long swapTotal) {
        public static final Mem NONE = new Mem(-1, -1, -1, -1, -1, -1, -1);
        public boolean known() { return total > 0; }
    }

    public record Proc(String name, double cpu, long rss) {}

    /// What the VM process costs the host. visible is false when Windows hides the VM process from this session.
    public record Host(boolean visible, long workingSet, long committed, double cpu, String process) {
        public static final Host NONE = new Host(false, -1, -1, -1, "");
    }

    public boolean running() { return state.equals("running"); }

    public Guest withHost(Host h) { return new Guest(name, kind, state, settings, mem, pressure, load, busiest, h, note); }

    public Guest withNote(String n) { return new Guest(name, kind, state, settings, mem, pressure, load, busiest, host, n); }

    public static Guest of(String name, String kind, String state, List<String> settings, String note) {
        return new Guest(name, kind, state, settings, Mem.NONE, "", "", List.of(), Host.NONE, note);
    }
}
