package littlejlib.rammon.pc;

/// One figure that every process has. `id` is its name for programs, `group` and `title` its heading in the list.
public record Column(String id, String group, String title, Unit unit, String help) {}
