package littlejlib.rammon.fx;

/// One line of the process list; pid 0 marks an app row.
record Row(String app, String label, long pid, long inRam, long committed) {}
