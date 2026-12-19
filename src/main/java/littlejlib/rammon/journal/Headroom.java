package littlejlib.rammon.journal;

import littlejlib.rammon.MemoryStats;

import java.util.*;

/// Whether heavy work may start now, for the processor and for the graphics card, with the reasons in words.
/// Made for programs that plan work (coding agents, batch jobs): one answer instead of a table of sensors.
public record Headroom(Verdict cpuWork, Verdict gpuWork, List<String> reasons) {

    public enum Verdict { GO, CAREFUL, NO }

    public static final int WARM = 10, DISK_BAND = 5, RAM_CAREFUL = 80, RAM_NO = 90;

    public static Headroom of(MemoryStats ram, Sensors s) {
        var reasons = new ArrayList<String>();
        var t = s.thermal();
        var shared = worst(level(ram.percent(), RAM_CAREFUL, RAM_NO, "RAM is " + ram.percent() + "% full", reasons),
            level(t.diskC(), TooHot.DISK, TooHot.DISK + DISK_BAND, "a disk is at " + t.diskC() + " C", reasons));
        var cpu = level(t.processorC(), TooHot.CPU - WARM, TooHot.CPU, "the processor is at " + t.processorC() + " C", reasons);
        if (t.throttled()) cpu = because(Verdict.NO, "Windows is slowing the processor to cool it", reasons);
        if (s.heldBack()) cpu = worst(cpu, because(Verdict.CAREFUL, String.format(Locale.ROOT, "the processor is held back to %.1f of %.1f GHz although it has work", t.fastestMhz() / 1000.0, s.maxMhz() / 1000.0), reasons));
        var gpu = level(s.gpuTempC(), TooHot.GPU - WARM, TooHot.GPU, "the graphics card is at " + s.gpuTempC() + " C", reasons);
        if (t.gpuSlowedByHeat()) gpu = because(Verdict.NO, "the graphics card is slowing itself because of heat", reasons);
        if (t.processorC() < 0) cpu = worst(cpu, because(Verdict.CAREFUL, "no processor temperature can be read", reasons));
        if (s.gpuTempC() < 0 && t.cpuC() < 0) gpu = worst(gpu, because(Verdict.CAREFUL, "no graphics temperature can be read", reasons));
        // One heat pipe usually cools both, so a hot processor also limits work on the card.
        return new Headroom(worst(shared, cpu), worst(shared, worst(gpu, t.processorC() >= TooHot.CPU ? Verdict.NO : Verdict.GO)), reasons);
    }

    static Verdict level(int now, int careful, int no, String reason, List<String> reasons) {
        return now >= no ? because(Verdict.NO, reason, reasons) : now >= careful ? because(Verdict.CAREFUL, reason, reasons) : Verdict.GO;
    }

    static Verdict because(Verdict v, String reason, List<String> reasons) {
        reasons.add(reason);
        return v;
    }

    static Verdict worst(Verdict a, Verdict b) { return a.compareTo(b) >= 0 ? a : b; }
}
