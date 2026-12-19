package littlejlib.rammon.fx;

import littlejlib.rammon.pc.*;

import java.util.List;

/// A column of the list: the group above it (empty for none), its title, what it means, and the figure it sorts by (null when it does not sort).
record Heading(String group, String title, String help, String sorts) {

    static final List<Heading> FOLDERS = List.of(new Heading("", "Size GB", "On the disk", null), new Heading("", "Of disk", "Share of the whole disk", null),
        new Heading("", "Files", "Files in it at any depth", null), new Heading("", "Grew GB", "Since the scan before this one", null));

    /// The columns for a meter, or for the whole PC when it is null. In focus there are no groups, so the titles say whose figure it is.
    static List<Heading> of(Pc pc, String meter) {
        return pc.columnsFor(meter).stream().map(pc::column).map(c -> meter == null ? new Heading(c.group(), c.title(), c.help(), c.id())
            : new Heading("", title(c, meter), c.help(), c.id())).toList();
    }

    static String title(Column c, String meter) {
        return switch (c.id()) {
            case Figures.CPU -> meter.equals(Figures.CPU) ? c.title() : "CPU %";
            case Figures.MINUTE -> meter.equals(Figures.CPU) ? c.title() : "CPU 1 min";
            case Figures.DISK -> "All MB/s";
            default -> c.id().contains(".") ? Cards.letters(c.group()) + (c.unit() == Unit.PERCENT ? " %" : " GB") : c.title();
        };
    }
}
