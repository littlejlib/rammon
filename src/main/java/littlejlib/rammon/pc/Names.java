package littlejlib.rammon.pc;

import java.util.*;
import java.util.stream.Collectors;

/// Finds a figure by the names people, agents and the taskbar card use.
public final class Names {

    static final Map<String, String> SAME = Map.ofEntries(Map.entry("processor", Figures.CPU), Map.entry("cpu.load", Figures.CPU), Map.entry("load", Figures.CPU),
        Map.entry("pc.load", Figures.CPU), Map.entry("pc.memory", Figures.RAM), Map.entry("memory", Figures.RAM), Map.entry("mem", Figures.RAM), Map.entry("pc", Figures.RAM),
        Map.entry("io", Figures.DISK), Map.entry("disk.io", Figures.DISK), Map.entry("storage", Figures.SPACE), Map.entry("disk", Figures.SPACE), Map.entry("space", Figures.SPACE),
        Map.entry("disk.memory", Figures.SPACE), Map.entry("disk-space", Figures.SPACE));

    public static String ids(Pc pc) { return pc.meters().map(Meter::id).collect(Collectors.joining("|")); }

    /// A name alone means what is full, not what is busy: `pc` its RAM, `nvidia` its memory, `disk` its space. `gpu` is the card that can run out:
    /// NVIDIA's where there is one.
    public static Optional<Meter> meter(Pc pc, String asked) {
        var word = asked.toLowerCase(Locale.ROOT).strip().replace(' ', '.');
        if (word.startsWith("gpu") || word.startsWith("vram") || word.startsWith("graphics")) {
            var card = pc.cards().stream().filter(c -> c.name().equals("NVIDIA")).findFirst().or(() -> pc.cards().stream().findFirst());
            return card.map(c -> word.endsWith("load") ? c.load() : c.memory());
        }
        var id = SAME.getOrDefault(word, word);
        return Optional.ofNullable(pc.meter(id)).or(() -> Optional.ofNullable(pc.meter(id + ".memory")));
    }
}
