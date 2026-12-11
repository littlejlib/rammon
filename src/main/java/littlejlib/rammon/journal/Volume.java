package littlejlib.rammon.journal;

/// One volume's capacity in bytes.
public record Volume(String root, long free, long total) {}
