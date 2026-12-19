package littlejlib.rammon.card;

/// One pair on the card: how loaded it is, how much of its memory (or space) is used in percent and how much is free in GB, and how hot it is.
/// The two memory figures say different things, so together they say more. -1 means not known.
public record Row(String name, int load, int usedPercent, String free, Level memory, int celsius, Level heat) {}
