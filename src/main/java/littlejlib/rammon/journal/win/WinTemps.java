package littlejlib.rammon.journal.win;

/** The two temperatures worth guarding, read in about a millisecond. Graphics built into the processor count as the processor. */
public final class WinTemps {

    /** {hottest graphics card, processor} in C; -1 where nothing reports it. */
    public static int[] read() {
        var amd = WinAdl.read();
        var gpu = Math.max(amd[0] >= 0 ? -1 : amd[1], WinNvml.temperatures().stream().mapToInt(t -> t).max().orElse(-1));
        return new int[] {gpu, amd[0] >= 0 ? amd[0] : WinThermal.zone(WinPdh.available(0, WinThermal.ZONE).getFirst())};
    }
}
