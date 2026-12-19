package littlejlib.rammon.pc;

/// Where a window gets the PC from. Reading takes about a second; closing lets go of the saved disk scan.
public interface PcSource extends AutoCloseable {

    Pc read();

    Folders folders();

    @Override void close();
}
