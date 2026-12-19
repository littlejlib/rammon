package littlejlib.rammon.run;

import java.io.File;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.function.Supplier;

/// `rammon run [--gpu-max C] [--cpu-max C] -- <command>`: runs the command and pauses it while the laptop is too hot.
/// Standard output is the command's alone; rammon speaks on standard error.
public final class RunCmd {

    static final String USAGE = "Use: rammon run [--gpu-max C] [--cpu-max C] -- <command> [its arguments]";
    static final int BAND = 5, EVERY_MS = 1000, LOWEST = 50, HIGHEST = 95;
    static final long REMIND_MS = 60_000;
    static final Set<String> ELSEWHERE = Set.of("wsl", "docker", "podman");

    public static int run(List<String> args, int gpuDefault, int cpuDefault, Supplier<int[]> temperatures, Supplier<Work> work) throws IOException, InterruptedException {
        var split = args.indexOf("--");
        var options = new ArrayList<>(split < 0 ? args : args.subList(0, split));
        var command = split < 0 ? List.<String>of() : List.copyOf(args.subList(split + 1, args.size()));
        var gpuMax = option(options, "--gpu-max", gpuDefault);
        var cpuMax = option(options, "--cpu-max", cpuDefault);
        if (command.isEmpty() || !options.isEmpty()) return refuse(USAGE);
        if (Math.min(gpuMax, cpuMax) < LOWEST || Math.max(gpuMax, cpuMax) > HIGHEST) return refuse("A limit must be from " + LOWEST + " to " + HIGHEST + " C.");
        var outside = outside(command);
        if (!outside.isEmpty()) return refuse(outside);
        var first = temperatures.get();
        if (first[0] < 0 && first[1] < 0) return refuse("No temperature can be read on this PC, so nothing could guard the work. Not started.");
        var program = find(command.getFirst(), System.getenv("PATH"), Path.of(""));
        if (program.isEmpty()) return refuse("Not found: " + command.getFirst());
        var full = new ArrayList<>(command);
        full.set(0, program.get().toString());
        say("guarding: pauses at graphics " + gpuMax + " C or processor " + cpuMax + " C, goes on " + BAND + " C below. Now " + both(first) + ".");
        try (var guarded = work.get()) { return guard(new ProcessBuilder(full).inheritIO().start(), guarded, new Cooler(gpuMax, cpuMax, BAND, first), temperatures); }
    }

    static int guard(Process process, Work work, Cooler cooler, Supplier<int[]> temperatures) throws InterruptedException {
        var started = System.currentTimeMillis();
        var paused = false;
        var said = 0L;
        while (!process.waitFor(EVERY_MS, java.util.concurrent.TimeUnit.MILLISECONDS)) {
            var now = System.currentTimeMillis();
            var t = read(temperatures);
            var pause = cooler.pause(t[0], t[1], now);
            if (pause && !paused) {
                work.pause();
                say("paused: " + cooler.why() + ".");
                said = now;
            } else if (!pause && paused) {
                work.resume();
                say("going on: " + both(t) + ".");
            } else if (pause && now - said >= REMIND_MS) {
                say("still paused: " + both(t) + ".");
                said = now;
            }
            paused = pause;
        }
        var now = System.currentTimeMillis();
        say("finished after " + (now - started) / 1000 + " s: " + cooler.summary(now) + ".");
        return process.exitValue();
    }

    static int[] read(Supplier<int[]> temperatures) {
        try { return temperatures.get(); } catch (RuntimeException unavailable) { return new int[] {-1, -1}; }
    }

    /// Work that another program runs on this one's behalf would go on unguarded; saying yes to it would be a false promise.
    static String outside(List<String> command) {
        var name = Path.of(command.getFirst()).getFileName().toString().toLowerCase(Locale.ROOT).replaceFirst("\\.(exe|cmd|bat)$", "");
        if (ELSEWHERE.contains(name)) return "Work inside " + name + " runs in a virtual machine that rammon cannot pause. Not started.";
        if (name.equals("ollama") && (command.size() < 2 || !command.get(1).equals("serve")))
            return "ollama's models run in its server, not in this command. Stop the running ollama, then guard the server: rammon run -- ollama serve";
        return "";
    }

    /// Windows itself only looks for .exe files; scripts such as npm.cmd need their full name.
    static Optional<Path> find(String name, String path, Path here) {
        var endings = name.matches("(?i).*\\.(exe|cmd|bat|com)") ? List.of("") : List.of(".exe", ".cmd", ".bat", ".com");
        var folders = name.contains("/") || name.contains("\\") ? List.of(here) : Arrays.stream(path.split(File.pathSeparator)).filter(p -> !p.isBlank()).map(p -> Path.of(p.replace("\"", ""))).toList();
        return folders.stream().flatMap(f -> endings.stream().map(e -> f.resolve(name + e))).filter(Files::isRegularFile).map(Path::toAbsolutePath).findFirst();
    }

    static int option(List<String> options, String flag, int otherwise) {
        var i = options.indexOf(flag);
        if (i < 0) return otherwise;
        options.remove(i);
        return Integer.parseInt(options.remove(i < options.size() ? i : options.size()));
    }

    static String both(int[] t) { return "graphics " + (t[0] < 0 ? "unknown" : t[0] + " C") + ", processor " + (t[1] < 0 ? "unknown" : t[1] + " C"); }

    static void say(String line) { System.err.println("rammon: " + line); }

    static int refuse(String line) {
        say(line);
        return 2;
    }
}
