package littlejlib.rammon.pc;

import littlejlib.rammon.journal.*;
import littlejlib.rammon.picture.AppGroups;

import java.util.*;
import java.util.stream.Stream;

/// The whole PC at one moment: may heavy work start, each pair with who uses it, and every app with all its figures.
/// The window draws it, the command line prints it.
public record Pc(Reading read, Headroom room, List<Pair> pairs, Map<String, List<ProcessInfo>> apps) {

    public static Pc of(Reading r) {
        var apps = AppGroups.of(r.processes());
        return new Pc(r, Headroom.of(r.ram(), r.vitals().sensors()), Pairs.of(r, apps), apps);
    }

    public Stream<Meter> meters() { return pairs.stream().flatMap(p -> Stream.of(p.load(), p.memory())); }

    public List<Pair> cards() { return pairs.stream().filter(p -> !p.load().id().equals(Figures.CPU) && !p.load().id().equals(Figures.DISK)).toList(); }

    /// Null when this PC has no such figure.
    public Meter meter(String id) { return meters().filter(m -> m.id().equals(id)).findFirst().orElse(null); }

    /// The place of a figure in the values, or -1.
    public int at(String column) {
        for (var i = 0; i < read.columns().size(); i++) if (read.columns().get(i).id().equals(column)) return i;
        return -1;
    }

    public Column column(String id) { return read.columns().get(at(id)); }

    public double[] values(long pid) { return read.values().getOrDefault(pid, new double[read.columns().size()]); }

    /// An app's figures: those of its processes added up.
    public double[] sum(List<ProcessInfo> processes) {
        var out = new double[read.columns().size()];
        for (var p : processes) {
            var v = values(p.pid());
            for (var i = 0; i < out.length; i++) out[i] += v[i];
        }
        return out;
    }

    /// The figures that belong to a meter, its own first. Null is the whole PC: one or two for each pair.
    public List<String> columnsFor(String meter) {
        var cards = cards();
        if (meter == null) {
            var all = new ArrayList<>(List.of(Figures.CPU, Figures.RAM, Figures.COMMITTED));
            cards.forEach(c -> all.addAll(List.of(c.load().column(), c.memory().column())));
            all.add(Figures.DISK);
            return all;
        }
        return switch (meter) {
            case Figures.CPU -> List.of(Figures.CPU, Figures.KERNEL, Figures.MINUTE, Figures.RAM);
            case Figures.RAM -> List.of(Figures.RAM, Figures.COMMITTED, Figures.CPU, Figures.MINUTE);
            case Figures.DISK, Figures.SPACE -> List.of(Figures.DISK, Figures.READ, Figures.WRITE, Figures.RAM);
            default -> {
                var own = cards.stream().filter(c -> meter.equals(c.load().id()) || meter.equals(c.memory().id())).findFirst().orElseThrow();
                var out = new ArrayList<>(List.of(own.memory().column(), own.load().column()));
                cards.stream().filter(c -> c != own).limit(1).forEach(c -> out.addAll(List.of(c.memory().column(), c.load().column())));
                out.add(Figures.BORROWED);
                yield out;
            }
        };
    }
}
