package littlejlib.rammon.journal;

/// One moment of the machine: the figures the journal keeps, the graphics cards in full, and how busy the disks are (-1 when unknown).
public record Vitals(Sensors sensors, GpuUse graphics, int diskLoad) {

    public Vitals(Sensors sensors, GpuUse graphics) { this(sensors, graphics, -1); }

    /// The volume Windows runs from.
    public static boolean system(Volume v) { return v.root().equalsIgnoreCase(System.getenv().getOrDefault("SystemDrive", "C:")); }
}
