package littlejlib.rammon.fx;

import littlejlib.rammon.pc.*;

import java.util.*;
import java.util.function.ToDoubleFunction;

/// One figure of the table and of the comparison: what it is called, where it belongs, what it means and how it is read from an app.
record Figure(String id, String group, String title, String help, Unit unit, ToDoubleFunction<AppRow> of) {

    static final String MEMORY = "MEMORY", GRAPHICS = "GRAPHICS MEMORY", ACTIVITY = "ACTIVITY NOW", NOT_IN_RAM = "notinram", SHARED = "shared";

    static List<Figure> of(Pc pc) {
        var ram = pc.at(Figures.RAM);
        var out = new ArrayList<>(List.of(
            column(pc, MEMORY, Figures.RAM, "RAM", "In the memory chips now, used by this app alone. Task Manager's Memory."),
            column(pc, MEMORY, Figures.COMMITTED, "Committed", "Memory Windows has promised the app, wherever it is."),
            new Figure(NOT_IN_RAM, MEMORY, "Not in RAM", "Committed minus RAM: compressed, in the page file, or never used.", Unit.MEMORY, AppRow::notInRam),
            new Figure(SHARED, MEMORY, "With shared", "RAM with what is shared with other programs, counted in every process that holds it.", Unit.MEMORY, AppRow::workingSet)));
        var cards = pc.cards().stream().map(c -> c.memory().id().substring(0, c.memory().id().indexOf('.'))).toList();
        for (var i = 0; i < cards.size(); i++) {
            var name = pc.cards().get(i).name();
            out.add(column(pc, GRAPHICS, Figures.memory(cards.get(i)), name + " own", name + ": memory held on the card itself."));
            out.add(column(pc, GRAPHICS, Figures.borrowed(cards.get(i)), name + " borrowed", name + ": ordinary RAM it borrowed for the app."));
        }
        out.add(column(pc, ACTIVITY, Figures.CPU, "Processor", "Share of the whole processor now."));
        for (var i = 0; i < cards.size(); i++) out.add(column(pc, ACTIVITY, Figures.load(cards.get(i)), pc.cards().get(i).name() + " load", "Load of that graphics card."));
        out.add(column(pc, ACTIVITY, Figures.DISK, "Disk", "Read and written now: files, pipes and network."));
        return out;
    }

    static Figure column(Pc pc, String group, String id, String title, String help) {
        var at = pc.at(id);
        return new Figure(id, group, title, help, pc.column(id).unit(), r -> r.values()[at]);
    }

    double value(AppRow r) { return of.applyAsDouble(r); }

    /// With its unit; a dash for nothing.
    String text(double v) {
        if (!unit.shows(v)) return "\u2013";
        return switch (unit) {
            case PERCENT -> String.format(Locale.ROOT, "%.1f %%", v);
            case RATE -> String.format(Locale.ROOT, "%.1f MB/s", v / (1 << 20));
            default -> v < 1L << 30 ? Math.round(v / (1 << 20)) + " MB" : String.format(Locale.ROOT, "%.2f GB", v / (1L << 30));
        };
    }
}
