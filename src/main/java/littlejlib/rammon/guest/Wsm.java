package littlejlib.rammon.guest;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/// The WSM macOS guest: QEMU on the host, reached over WSM's own loopback SSH port with WSM's own key. Read-only commands only.
public final class Wsm {

    static final int SSH_PORT = 2222;
    static final String SCRIPT = String.join("; ",
        "echo @@size; sysctl -n hw.memsize", "echo @@swap; sysctl -n vm.swapusage", "echo @@level; sysctl -n kern.memorystatus_vm_pressure_level",
        "echo @@load; sysctl -n vm.loadavg", "echo @@vm; vm_stat", "echo @@mp; memory_pressure | tail -n 4",
        "echo @@top; top -l 2 -s 1 -n 3 -o cpu -stats pid,command,cpu,mem");

    public static Path home() { return Path.of(System.getenv().getOrDefault("LOCALAPPDATA", System.getProperty("user.home")), "Programs", "WSM"); }

    /// WSM's local manager API, the same one its window uses: vCPUs, RAM, uptime and its own view of the state.
    static final String STATUS_URL = "http://127.0.0.1:17421/api/vm/status";

    record Status(String state, int vcpus, long ramMb, long uptimeMs) {}

    /// The few fields rammon needs, by name (the manager's JSON also carries booleans and long texts).
    static Optional<Status> status(String json) {
        var state = text(json, "state");
        var vcpus = number(json, "vcpus");
        var ram = number(json, "ram_mb");
        if (state == null || vcpus < 0 || ram < 0) return Optional.empty();
        return Optional.of(new Status(state, (int) vcpus, ram, Math.max(0, number(json, "uptime_ms"))));
    }

    static String text(String json, String key) {
        var m = java.util.regex.Pattern.compile("\"" + key + "\":\"([^\"]*)\"").matcher(json);
        return m.find() ? m.group(1) : null;
    }

    static long number(String json, String key) {
        var m = java.util.regex.Pattern.compile("\"" + key + "\":(\\d+)").matcher(json);
        return m.find() ? Long.parseLong(m.group(1)) : -1;
    }

    static Optional<Status> fetchStatus() {
        try {
            var c = (java.net.HttpURLConnection) java.net.URI.create(STATUS_URL).toURL().openConnection();
            c.setConnectTimeout(1000);
            c.setReadTimeout(3000);
            try (var in = c.getInputStream()) { return status(new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8)); }
        } catch (IOException e) { return Optional.empty(); }
    }

    static List<String> settings(Optional<Status> st, boolean idleShutdown) {
        var out = new ArrayList<String>();
        st.ifPresent(s -> { out.add(s.vcpus() + " vCPUs"); out.add("RAM " + s.ramMb() + " MB"); });
        out.add("idle shutdown " + (idleShutdown ? "on" : "off"));
        return out;
    }

    /// Does the guest's SSH server greet us? Open but silent means the guest is still booting.
    static boolean sshGreets() {
        try (var s = new Socket()) {
            s.connect(new InetSocketAddress("127.0.0.1", SSH_PORT), 1000);
            s.setSoTimeout(2500);
            return new String(s.getInputStream().readNBytes(4)).equals("SSH-");
        } catch (IOException e) {
            return false;
        }
    }

    public static Optional<Guest> read(Cmd.Run cmd, boolean vmRunning, java.util.function.BooleanSupplier greets) {
        var home = home();
        if (!Files.isDirectory(home)) return Optional.empty();
        var idle = false;
        try { idle = Files.readString(home.resolve("runtime/config/idle-shutdown")).strip().equals("on"); } catch (IOException e) { /* unset */ }
        if (!vmRunning) return Optional.of(Guest.of("wsm", "macOS, WSM", "stopped", List.of("idle shutdown " + (idle ? "on" : "off")), ""));
        var st = fetchStatus();
        var settings = settings(st, idle);
        st.filter(x -> x.uptimeMs() > 0).ifPresent(x -> settings.add("up " + Guests.age(java.time.Duration.ofMillis(x.uptimeMs()))));
        if (!greets.getAsBoolean())
            return Optional.of(Guest.of("wsm", "macOS, WSM", "booting", settings, "QEMU runs but the guest SSH server does not answer yet (booting or hung)"));
        var key = home.resolve("runtime/config/guest/id_ed25519");
        var ssh = cmd.run(90, Cmd.UTF8, "C:\\Windows\\System32\\OpenSSH\\ssh.exe", "-i", key.toString(), "-p", String.valueOf(SSH_PORT),
            "-o", "BatchMode=yes", "-o", "ConnectTimeout=5", "-o", "StrictHostKeyChecking=no", "-o", "UserKnownHostsFile=NUL", "-o", "LogLevel=ERROR",
            "wsm@127.0.0.1", SCRIPT);
        if (!ssh.ok() && !ssh.out().contains("@@")) return Optional.of(Guest.of("wsm", "macOS, WSM", "unreachable", settings, "ssh failed: " + Wsl.first(ssh.out())));
        var s = Parse.sections(ssh.out());
        long memsize;
        try { memsize = Long.parseLong(s.getOrDefault("size", "").strip()); } catch (NumberFormatException e) { memsize = -1; }
        return Optional.of(new Guest("wsm", "macOS, WSM", "running", settings, Parse.vmStat(s.getOrDefault("vm", ""), memsize, s.getOrDefault("swap", "")),
            Parse.macPressure(s.getOrDefault("level", ""), s.getOrDefault("mp", "")), Parse.load(s.getOrDefault("load", "")),
            Parse.macTop(s.getOrDefault("top", ""), 3), Guest.Host.NONE, ssh.ok() ? "" : "the guest answered only in part (exit " + ssh.exit() + ")"));
    }

    private Wsm() {}
}
