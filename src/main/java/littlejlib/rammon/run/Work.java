package littlejlib.rammon.run;

/// The processes being guarded.
public interface Work extends AutoCloseable {

    /// Stops every process from running; their memory, also on the graphics card, stays as it is.
    void pause();

    void resume();

    /// Lets programs the work left behind live on.
    @Override void close();
}
