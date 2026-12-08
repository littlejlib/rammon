package littlejlib.rammon;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DisplayTest {

    static final long GB = 1L << 30;

    static Display used(long available) { return Display.of(new MemoryStats(100 * GB, available, GB, GB, GB, GB)); }

    @Test void percentIsTheNumber() {
        assertEquals("66", used(34 * GB).number());
        assertEquals("7", used(93 * GB).number());
        assertFalse(used(34 * GB).full());
    }

    @Test void fullIsMarked() {
        assertEquals("99", used(0).number());
        assertTrue(used(0).full());
    }

    @Test void tooltipFitsTheShellField() {
        var big = 999L * GB;
        assertTrue(Display.of(new MemoryStats(big, 0, big, big, big, big)).tooltip().length() < 128);
    }
}
