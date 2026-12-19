package littlejlib.rammon.card;

/// What a colour on the card means, the same everywhere. PLAIN is a figure that cannot be too much, such as how busy a processor is.
public enum Level {

    PLAIN, FINE, CAREFUL, TOO_MUCH;

    public static Level of(int now, int careful, int tooMuch) { return now >= tooMuch ? TOO_MUCH : now >= careful ? CAREFUL : FINE; }
}
