package littlejlib.rammon.journal;

/** key identifies the condition, so one condition is announced once. */
public record Alert(String key, Cause cause, String title, String detail, String advice) {}
