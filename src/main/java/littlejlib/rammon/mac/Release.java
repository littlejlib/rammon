package littlejlib.rammon.mac;

/// Tells every app that memory is short, as macOS itself would. Needs an administrator; macOS asks for the password.
final class Release {

    static final String WARNING = "Experimental, and not as good as trimming on Windows.\n\n"
        + "rammon asks macOS to tell every app that memory is short. Apps that listen free their own caches; many do nothing. "
        + "macOS asks for an administrator password, which rammon never sees.";

    static final String COMMAND = "/usr/bin/memory_pressure -S -l warn";

    static String run() {
        var before = Vm.read();
        var done = Sh.run("osascript", "-e", "do shell script \"" + COMMAND + "\" with administrator privileges");
        if (done.exit() != 0) return done.out().contains("-128") ? "Cancelled. Nothing was done." : "It did not work: " + done.out().strip();
        var after = Vm.read();
        return String.format(java.util.Locale.ROOT, "Apps were asked to release memory.%nUsed: %.1f GB before, %.1f GB now.",
            Squeeze.gb(before.used()), Squeeze.gb(after.used()));
    }
}
