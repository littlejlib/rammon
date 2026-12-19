package littlejlib.rammon.pc;

import littlejlib.rammon.card.Level;

/// The PC itself, a graphics card, or the system disk: how busy it is, how full it is, how hot it is (-1 when it cannot be read).
public record Pair(String name, int celsius, Level heat, Meter load, Meter memory) {}
